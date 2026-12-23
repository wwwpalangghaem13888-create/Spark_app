package com.spark.habittracker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Keeps a user-started Pomodoro countdown visible while Spark is backgrounded.
 * AlarmManager remains responsible for the actual end-of-session delivery.
 */
class FocusTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var countdownJob: Job? = null
    private val notificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val sessionId = intent?.getLongExtra(EXTRA_SESSION_ID, -1L) ?: -1L
        val endAt = intent?.getLongExtra(EXTRA_END_AT, -1L) ?: -1L
        if (sessionId <= 0L || endAt <= 0L) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        val initial = buildNotification(endAt)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                initial,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, initial)
        }

        countdownJob?.cancel()
        countdownJob = serviceScope.launch {
            while (isActive) {
                val remaining = (endAt - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L
                notificationManager.notify(NOTIFICATION_ID, buildNotification(endAt))
                if (remaining <= 0L) {
                    stopSelf(startId)
                    break
                }
                delay(1_000L)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        countdownJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.focus_timer_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.focus_timer_channel_description)
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
        }
    }

    private fun buildNotification(endAt: Long): Notification {
        val seconds = ((endAt - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L)
        val time = String.format(Locale.ROOT, "%02d:%02d", seconds / 60L, seconds % 60L)
        val open = PendingIntent.getActivity(
            this,
            0x535046,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.spark_logo)
            .setContentTitle(getString(R.string.focus_timer_notification_title))
            .setContentText(getString(R.string.focus_timer_notification_remaining, time))
            .setContentIntent(open)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "spark_focus_timer"
        private const val NOTIFICATION_ID = 0x535046
        private const val ACTION_START = "com.spark.habittracker.FOCUS_TIMER_START"
        private const val EXTRA_SESSION_ID = "focus_session_id"
        private const val EXTRA_END_AT = "focus_end_at"

        fun start(context: Context, sessionId: Long, endAt: Long) {
            val intent = Intent(context, FocusTimerService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_SESSION_ID, sessionId)
                .putExtra(EXTRA_END_AT, endAt)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FocusTimerService::class.java))
        }
    }
}
