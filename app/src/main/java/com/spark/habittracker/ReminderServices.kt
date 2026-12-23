package com.spark.habittracker

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.media.AudioAttributes
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

internal fun nextHabitReminder(habit: HabitEntity, afterMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): Long? {
    if (!habit.isEnabled || habit.reminderTime.isBlank()) return null
    val time = runCatching { LocalTime.parse(habit.reminderTime) }.getOrNull() ?: return null
    val after = Instant.ofEpochMilli(afterMillis).atZone(zoneId)
    val scheduled = habit.scheduledDays.split(",").map { it.trim() }.toSet()
    for (offset in 0L..7L) {
        val date = after.toLocalDate().plusDays(offset)
        if (date.dayOfWeek.name !in scheduled) continue
        val candidate = date.atTime(time).atZone(zoneId)
        if (candidate.isAfter(after)) return candidate.toInstant().toEpochMilli()
    }
    return null
}

internal fun reminderDeliveryDelayMillis(expectedTriggerAt: Long?, deliveredAt: Long): Long? =
    expectedTriggerAt?.let { deliveredAt - it }

internal fun reminderTestTriggerAt(nowMillis: Long, delayMillis: Long): Long =
    nowMillis + delayMillis.coerceAtLeast(1L)

internal data class ReminderDiagnosticSnapshot(
    val scheduledAt: Long,
    val scheduledTriggerAt: Long,
    val precision: String?,
    val deliveredAt: Long,
    val deliveryExpectedTriggerAt: Long?,
    val deliveryDelayMillis: Long?,
    val notificationPosted: Boolean?
)

internal object ReminderDiagnosticsStore {
    private const val PREFERENCES = "spark_reminder_diagnostics"

    fun recordScheduled(
        context: Context,
        reminderId: Long,
        triggerAt: Long,
        precision: ReminderSchedulePrecision,
        scheduledAt: Long = System.currentTimeMillis()
    ) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .putLong("trigger_$reminderId", triggerAt)
            .putLong("scheduled_at_$reminderId", scheduledAt)
            .putLong("last_scheduled_at", scheduledAt)
            .putLong("last_scheduled_trigger_at", triggerAt)
            .putString("last_schedule_precision", precision.name)
            .apply()
    }

    fun recordDelivery(
        context: Context,
        reminderId: Long,
        deliveredAt: Long,
        notificationPosted: Boolean
    ) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val expectedTriggerAt = preferences.getLong("trigger_$reminderId", -1L)
            .takeIf { it >= 0L }
        val delay = reminderDeliveryDelayMillis(expectedTriggerAt, deliveredAt)
        preferences.edit()
            .putLong("last_delivered_at", deliveredAt)
            .putBoolean("last_notification_posted", notificationPosted)
            .also { editor ->
                if (expectedTriggerAt != null) editor.putLong("last_delivery_expected_trigger_at", expectedTriggerAt)
                else editor.remove("last_delivery_expected_trigger_at")
                if (delay != null) editor.putLong("last_delivery_delay_ms", delay)
                else editor.remove("last_delivery_delay_ms")
            }
            .apply()
    }

    fun snapshot(context: Context): ReminderDiagnosticSnapshot {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        return ReminderDiagnosticSnapshot(
            scheduledAt = preferences.getLong("last_scheduled_at", 0L),
            scheduledTriggerAt = preferences.getLong("last_scheduled_trigger_at", 0L),
            precision = preferences.getString("last_schedule_precision", null),
            deliveredAt = preferences.getLong("last_delivered_at", 0L),
            deliveryExpectedTriggerAt = if (preferences.contains("last_delivery_expected_trigger_at")) {
                preferences.getLong("last_delivery_expected_trigger_at", 0L)
            } else null,
            deliveryDelayMillis = if (preferences.contains("last_delivery_delay_ms")) {
                preferences.getLong("last_delivery_delay_ms", 0L)
            } else null,
            notificationPosted = if (preferences.contains("last_notification_posted")) {
                preferences.getBoolean("last_notification_posted", false)
            } else null
        )
    }
}

internal fun shouldUseExactAlarm(apiLevel: Int, canScheduleExactAlarms: Boolean): Boolean =
    apiLevel < 31 || canScheduleExactAlarms

internal const val ACTION_EXACT_ALARM_PERMISSION_STATE_CHANGED =
    "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

internal fun shouldRescheduleRemindersForAction(action: String?): Boolean = action in setOf(
    Intent.ACTION_BOOT_COMPLETED,
    Intent.ACTION_MY_PACKAGE_REPLACED,
    Intent.ACTION_TIME_CHANGED,
    Intent.ACTION_TIMEZONE_CHANGED,
    Intent.ACTION_DATE_CHANGED,
    ACTION_EXACT_ALARM_PERMISSION_STATE_CHANGED
)

internal fun notificationChannelAllowsDisplay(apiLevel: Int, channelImportance: Int?): Boolean =
    apiLevel < Build.VERSION_CODES.O ||
        (channelImportance != null && channelImportance != NotificationManager.IMPORTANCE_NONE)

enum class ReminderDeliveryMode { NOTIFICATION, ALERT }

internal fun parseReminderDeliveryMode(value: String?): ReminderDeliveryMode =
    if (value == ReminderDeliveryMode.ALERT.name) ReminderDeliveryMode.ALERT else ReminderDeliveryMode.NOTIFICATION

enum class ReminderSchedulePrecision {
    EXACT,
    INEXACT_FALLBACK
}

internal fun scheduleAlarmWithFallback(
    useExactAlarm: Boolean,
    scheduleExact: () -> Unit,
    scheduleInexact: () -> Unit
): ReminderSchedulePrecision {
    if (useExactAlarm) {
        try {
            scheduleExact()
            return ReminderSchedulePrecision.EXACT
        } catch (_: SecurityException) {
            // Exact-alarm access can be revoked after the permission check.
        }
    }
    scheduleInexact()
    return ReminderSchedulePrecision.INEXACT_FALLBACK
}

object ReminderScheduler {
    const val ACTION_FIRE = "com.spark.habittracker.REMINDER_FIRE"
    const val ACTION_SNOOZE = "com.spark.habittracker.REMINDER_SNOOZE"
    const val ACTION_TEST_FIRE = "com.spark.habittracker.REMINDER_TEST_FIRE"
    private const val TEST_REMINDER_DIAGNOSTIC_ID = Long.MAX_VALUE - 0x53504B
    internal const val CHANNEL_ID = "spark_reminders"
    internal const val ALERT_CHANNEL_ID = "spark_alerts"
    private const val DELIVERY_PREFERENCES = "spark_reminder_preferences"
    private const val DELIVERY_MODE_KEY = "delivery_mode"
    private const val TEST_NOTIFICATION_ID = 0x53504B

    fun deliveryMode(context: Context): ReminderDeliveryMode = parseReminderDeliveryMode(
        context.getSharedPreferences(DELIVERY_PREFERENCES, Context.MODE_PRIVATE).getString(DELIVERY_MODE_KEY, null)
    )

    fun setDeliveryMode(context: Context, mode: ReminderDeliveryMode) {
        context.getSharedPreferences(DELIVERY_PREFERENCES, Context.MODE_PRIVATE).edit()
            .putString(DELIVERY_MODE_KEY, mode.name).apply()
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarm.canScheduleExactAlarms()
    }

    fun isReminderChannelEnabled(
        context: Context,
        mode: ReminderDeliveryMode = deliveryMode(context)
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = if (mode == ReminderDeliveryMode.ALERT) ALERT_CHANNEL_ID else CHANNEL_ID
        val importance = manager.getNotificationChannel(channelId)?.importance
        return notificationChannelAllowsDisplay(Build.VERSION.SDK_INT, importance)
    }

    fun schedule(context: Context, reminder: ReminderEntity): ReminderSchedulePrecision {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_FIRE)
            .putExtra("reminder_id", reminder.id)
            .putExtra("owner_type", reminder.ownerType)
            .putExtra("owner_id", reminder.ownerId)
        val pending = PendingIntent.getBroadcast(
            context, reminder.id.toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = reminder.snoozedUntil ?: reminder.triggerAt
        val precision = scheduleAlarmWithFallback(
            useExactAlarm = shouldUseExactAlarm(Build.VERSION.SDK_INT, canScheduleExactAlarms(context)),
            scheduleExact = {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            },
            scheduleInexact = {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
            }
        )
        ReminderDiagnosticsStore.recordScheduled(context, reminder.id, triggerAt, precision)
        return precision
    }

    fun cancel(context: Context, reminderId: Long) {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE)
        val pending = PendingIntent.getBroadcast(
            context, reminderId.toInt(), intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
        pending.cancel()
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.reminder_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.reminder_channel_description)
                }
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    ALERT_CHANNEL_ID,
                    context.getString(R.string.reminder_alert_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.reminder_alert_channel_description)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 350L, 180L, 350L)
                    setSound(
                        android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI,
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                    )
                }
            )
        }
    }

    internal fun show(context: Context, reminderId: Long, ownerType: String): Boolean {
        ensureChannel(context)
        if (!notificationsAllowed(context)) return false
        val openIntent = PendingIntent.getActivity(
            context, 900000 + reminderId.toInt(), Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozeIntent = PendingIntent.getBroadcast(
            context, reminderId.toInt(),
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_SNOOZE).putExtra("reminder_id", reminderId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val mode = deliveryMode(context)
        val channelId = if (mode == ReminderDeliveryMode.ALERT) ALERT_CHANNEL_ID else CHANNEL_ID
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.spark_logo)
            .setCategory(if (mode == ReminderDeliveryMode.ALERT) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (mode == ReminderDeliveryMode.ALERT) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setDefaults(if (mode == ReminderDeliveryMode.ALERT) NotificationCompat.DEFAULT_ALL else NotificationCompat.DEFAULT_SOUND)
            .setContentTitle(context.getString(R.string.reminder_notification_title))
            .setContentText(
                if (ownerType == "TASK") context.getString(R.string.reminder_task_text)
                else context.getString(R.string.reminder_habit_text)
            )
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.reminder_snooze_action), snoozeIntent)
            .build()
        return runCatching {
            NotificationManagerCompat.from(context).notify(reminderId.toInt(), notification)
            true
        }.getOrDefault(false)
    }

    fun scheduleTestNotification(
        context: Context,
        delayMillis: Long = 60_000L,
        mode: ReminderDeliveryMode = deliveryMode(context)
    ): ReminderSchedulePrecision {
        val triggerAt = reminderTestTriggerAt(System.currentTimeMillis(), delayMillis)
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_TEST_FIRE)
            .putExtra("delivery_mode", mode.name)
        val pending = PendingIntent.getBroadcast(
            context, TEST_REMINDER_ID_REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val precision = scheduleAlarmWithFallback(
            useExactAlarm = shouldUseExactAlarm(Build.VERSION.SDK_INT, canScheduleExactAlarms(context)),
            scheduleExact = { alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending) },
            scheduleInexact = { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending) }
        )
        ReminderDiagnosticsStore.recordScheduled(context, TEST_REMINDER_DIAGNOSTIC_ID, triggerAt, precision)
        return precision
    }

    private const val TEST_REMINDER_ID_REQUEST_CODE = 0x53504C

    fun showTestNotification(
        context: Context,
        mode: ReminderDeliveryMode = deliveryMode(context)
    ): Boolean {
        ensureChannel(context)
        if (!notificationsAllowed(context)) return false
        val openIntent = PendingIntent.getActivity(
            context, TEST_NOTIFICATION_ID, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val channelId = if (mode == ReminderDeliveryMode.ALERT) ALERT_CHANNEL_ID else CHANNEL_ID
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.spark_logo)
            .setCategory(if (mode == ReminderDeliveryMode.ALERT) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (mode == ReminderDeliveryMode.ALERT) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setDefaults(if (mode == ReminderDeliveryMode.ALERT) NotificationCompat.DEFAULT_ALL else NotificationCompat.DEFAULT_SOUND)
            .setContentTitle(context.getString(R.string.notification_test_title))
            .setContentText(context.getString(R.string.notification_test_text))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        return runCatching {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    private fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            isReminderChannelEnabled(context)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ReminderScheduler.ACTION_TEST_FIRE) {
            val deliveredAt = System.currentTimeMillis()
            val mode = parseReminderDeliveryMode(intent.getStringExtra("delivery_mode"))
            val posted = ReminderScheduler.showTestNotification(context, mode)
            ReminderDiagnosticsStore.recordDelivery(
                context,
                Long.MAX_VALUE - 0x53504B,
                deliveredAt,
                posted
            )
            return
        }
        if (intent.action != ReminderScheduler.ACTION_FIRE && intent.action != ReminderScheduler.ACTION_SNOOZE) return
        val reminderId = intent.getLongExtra("reminder_id", -1L)
        if (reminderId <= 0L) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val db = SparkDatabaseFactory.create(context)
                try {
                    val dao = db.productivityDao()
                    if (intent.action == ReminderScheduler.ACTION_SNOOZE) {
                        val until = System.currentTimeMillis() + 10 * 60 * 1000L
                        dao.snoozeReminder(reminderId, until)
                        dao.getEnabledReminders().firstOrNull { it.id == reminderId }?.let { ReminderScheduler.schedule(context, it) }
                    } else {
                        val reminder = dao.getEnabledReminders().firstOrNull { it.id == reminderId }
                        if (reminder != null) {
                            val notificationPosted = ReminderScheduler.show(context, reminder.id, reminder.ownerType)
                            ReminderDiagnosticsStore.recordDelivery(context, reminder.id, System.currentTimeMillis(), notificationPosted)
                            if (reminder.ownerType == "HABIT") {
                                val habit = db.habitDao().findHabit(reminder.ownerId)
                                val next = habit?.let { nextHabitReminder(it, System.currentTimeMillis() + 1000) }
                                if (next != null) {
                                    dao.updateReminderTrigger(reminder.id, next)
                                    ReminderScheduler.schedule(context, reminder.copy(triggerAt = next, snoozedUntil = null))
                                } else {
                                    dao.setReminderEnabled(reminder.id, false)
                                }
                            } else if (reminder.ownerType == "FOCUS") {
                                val session = dao.findActiveFocusSessionById(reminder.ownerId)
                                if (session != null && session.mode != "STOPWATCH" && session.pausedAt == null) {
                                    val now = System.currentTimeMillis()
                                    val elapsed = focusElapsedSeconds(session, now)
                                    val remaining = (session.plannedDurationSeconds - elapsed).coerceAtLeast(0)
                                    if (remaining == 0L) {
                                        dao.finishFocusSession(session.id, elapsed.coerceAtMost(session.plannedDurationSeconds), true, now)
                                        dao.setReminderEnabled(reminder.id, false)
                                        FocusTimerService.stop(context)
                                    } else {
                                        val nextTrigger = now + remaining * 1000L
                                        dao.updateReminderTrigger(reminder.id, nextTrigger)
                                        ReminderScheduler.schedule(context, reminder.copy(triggerAt = nextTrigger, snoozedUntil = null))
                                    }
                                } else {
                                    dao.setReminderEnabled(reminder.id, false)
                                }
                            } else {
                                dao.setReminderEnabled(reminder.id, false)
                            }
                        }
                    }
                } finally {
                    db.close()
                }
            } finally {
                pending.finish()
            }
        }
    }
}

class SparkBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!shouldRescheduleRemindersForAction(intent.action)) return
        GymRestTimerScheduler.reschedule(context)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val db = SparkDatabaseFactory.create(context)
                try {
                    val now = System.currentTimeMillis()
                    db.productivityDao().getEnabledReminders().forEach { reminder ->
                        val isSnoozed = reminder.snoozedUntil?.let { it > now } == true
                        if (reminder.ownerType == "HABIT" && !isSnoozed) {
                            val habit = db.habitDao().findHabit(reminder.ownerId)
                            val nextTrigger = habit?.let { nextHabitReminder(it, now) }
                            if (nextTrigger != null) {
                                db.productivityDao().updateReminderTrigger(reminder.id, nextTrigger)
                                ReminderScheduler.schedule(context, reminder.copy(triggerAt = nextTrigger, snoozedUntil = null))
                            } else {
                                db.productivityDao().setReminderEnabled(reminder.id, false)
                                ReminderScheduler.cancel(context, reminder.id)
                            }
                        } else {
                            ReminderScheduler.schedule(context, reminder)
                        }
                    }
                } finally {
                    db.close()
                }
            } finally {
                pending.finish()
            }
        }
    }
}

internal fun Context.requestReminderAccessIfPossible() {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is MainActivity) {
            current.requestReminderAccess()
            return
        }
        current = current.baseContext
    }
    (current as? MainActivity)?.requestReminderAccess()
}
