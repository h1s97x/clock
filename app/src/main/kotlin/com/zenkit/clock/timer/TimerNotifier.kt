package com.zenkit.clock.timer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.zenkit.clock.MainActivity
import com.zenkit.clock.R
import com.zenkit.clock.alarm.AlarmNotifier
import com.zenkit.clock.domain.time.CountdownTimer

object TimerNotifier {
    const val CHANNEL_TIMER = "zenkit_clock_timer"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_TIMER) != null) return
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channel = NotificationChannel(
            CHANNEL_TIMER,
            context.getString(R.string.timer_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.timer_channel_description)
            setSound(Settings.System.DEFAULT_ALARM_ALERT_URI, attributes)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 600L, 300L, 600L)
        }
        manager.createNotificationChannel(channel)
    }

    fun notifyFinished(context: Context, timer: CountdownTimer) {
        ensureChannel(context)
        if (!AlarmNotifier.canPostNotifications(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val name = timer.label.ifBlank { context.getString(R.string.timer_default_name) }
        val contentIntent = PendingIntent.getActivity(
            context,
            (timer.id and 0x7FFFFFFF).toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                // Unique data keeps this PendingIntent from sharing identity with alarm / ring intents.
                data = Uri.parse("zenkitclock://finished-timer/${timer.id}")
                putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_TIMER)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.getString(R.string.timer_done_notification_title, name))
            .setContentText(context.getString(R.string.timer_done_notification_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        // Per-timer tag keeps finished notifications collision-free with alarm / ring notifications.
        manager.notify(FINISHED_TAG_PREFIX + timer.id, FINISHED_NOTIFICATION_ID, notification)
    }

    private const val FINISHED_NOTIFICATION_ID = 0x0A1F
    private const val FINISHED_TAG_PREFIX = "zenkit.clock.finished_timer."
}
