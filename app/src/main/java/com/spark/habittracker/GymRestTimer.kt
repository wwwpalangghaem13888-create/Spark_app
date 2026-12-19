package com.spark.habittracker

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

internal object GymRestTimerScheduler {
    const val ACTION_COMPLETE = "com.spark.habittracker.GYM_REST_COMPLETE"
    private const val PREFERENCES = "spark_gym_rest_timer"
    private const val CHANNEL_ID = "spark_gym_rest"
    private const val NOTIFICATION_ID = 0x47594D
    private const val REQUEST_CODE = 0x47594D

    fun restoredDeadline(context: Context, sessionId: Long): Long {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getLong("session_id", -1L) != sessionId) return 0L
        return preferences.getLong("deadline", 0L)
            .takeIf { shouldRestoreGymRestTimer(it, System.currentTimeMillis()) } ?: 0L
    }

    fun schedule(context: Context, sessionId: Long, deadline: Long) {
        if (sessionId <= 0L || deadline <= 0L) return
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit()
            .putLong("session_id", sessionId)
            .putLong("deadline", deadline)
            .apply()

        val pending = pendingIntent(context, sessionId)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val exactAllowed = shouldUseExactAlarm(
            Build.VERSION.SDK_INT,
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarm.canScheduleExactAlarms()
        )
        scheduleAlarmWithFallback(
            useExactAlarm = exactAllowed,
            scheduleExact = {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, pending)
            },
            scheduleInexact = {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, pending)
            }
        )
    }

    fun cancel(context: Context, sessionId: Long) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getLong("session_id", -1L) != sessionId) return
        val pending = pendingIntent(context, sessionId)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
        pending.cancel()
        preferences.edit().clear().apply()
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun reschedule(context: Context) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        val sessionId = preferences.getLong("session_id", -1L)
        val deadline = preferences.getLong("deadline", 0L)
        if (sessionId > 0L && deadline > 0L) {
            if (shouldRestoreGymRestTimer(deadline, System.currentTimeMillis())) {
                schedule(context, sessionId, deadline)
            } else {
                deliver(context, sessionId)
            }
        } else {
            preferences.edit().clear().apply()
        }
    }

    fun deliver(context: Context, sessionId: Long) {
        val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getLong("session_id", -1L) != sessionId) return
        val deadline = preferences.getLong("deadline", 0L)
        if (deadline > System.currentTimeMillis()) return

        ensureChannel(context)
        if (notificationsAllowed(context)) {
            val openIntent = PendingIntent.getActivity(
                context,
                REQUEST_CODE + 1,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.spark_logo)
                .setContentTitle(context.getString(R.string.gym_rest_notification_title))
                .setContentText(context.getString(R.string.gym_rest_notification_text))
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
        }
        preferences.edit().clear().apply()
    }

    private fun pendingIntent(context: Context, sessionId: Long): PendingIntent {
        val intent = Intent(context, GymRestTimerReceiver::class.java)
            .setAction(ACTION_COMPLETE)
            .putExtra("session_id", sessionId)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.gym_rest_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.gym_rest_channel_description)
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 220L, 120L, 220L)
                setSound(sound, attributes)
            }
        )
    }

    private fun notificationsAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            return manager.getNotificationChannel(CHANNEL_ID)?.importance
                ?.let { it != NotificationManager.IMPORTANCE_NONE } == true
        }
        return true
    }
}

class GymRestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != GymRestTimerScheduler.ACTION_COMPLETE) return
        val sessionId = intent.getLongExtra("session_id", -1L)
        if (sessionId > 0L) GymRestTimerScheduler.deliver(context, sessionId)
    }
}
