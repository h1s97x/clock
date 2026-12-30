package com.zenkit.clock.timer

import android.app.Notification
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
    /** Legacy completion channel that carries its own system sound (fallback notification). */
    const val CHANNEL_TIMER = "zenkit_clock_timer"

    /** Silent channel for the foreground ringing notification: sound is played by TimerRingService. */
    const val CHANNEL_TIMER_RING = "zenkit_clock_timer_ring"

    fun ensureChannel(context: Context) = ensureChannels(context)

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_TIMER) == null) {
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
        if (manager.getNotificationChannel(CHANNEL_TIMER_RING) == null) {
            val ringChannel = NotificationChannel(
                CHANNEL_TIMER_RING,
                context.getString(R.string.timer_ring_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.timer_ring_channel_description)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(ringChannel)
        }
    }

    /** Fallback completion notification used when the ringing service could not start. */
    fun notifyFinished(context: Context, timer: CountdownTimer) {
        notifyFinished(context, timer.id, timer.label)
    }

    /** Fallback completion notification for a timer identified by [timerId] / [label]. */
    fun notifyFinished(context: Context, timerId: Long, label: String) {
        ensureChannels(context)
        if (!AlarmNotifier.canPostNotifications(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val name = label.ifBlank { context.getString(R.string.timer_default_name) }
        val contentIntent = contentIntent(context, timerId, "finished")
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
        manager.notify(FINISHED_TAG_PREFIX + timerId, FINISHED_NOTIFICATION_ID, notification)
    }

    /** Builds the ongoing foreground ringing notification with「再来一次 / 停止」actions. */
    fun buildRingNotification(context: Context, timerId: Long, label: String): Notification {
        ensureChannels(context)
        val name = label.ifBlank { context.getString(R.string.timer_default_name) }
        val contentIntent = contentIntent(context, timerId, "ring")
        val restartIntent = PendingIntent.getService(
            context,
            RING_RESTART_REQUEST_CODE,
            Intent(context, TimerRingService::class.java).apply {
                action = TimerRingService.ACTION_RESTART
                data = Uri.parse("zenkitclock://timer-ring/restart/$timerId")
                putExtra(TimerRingService.EXTRA_TIMER_ID, timerId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            context,
            RING_STOP_REQUEST_CODE,
            Intent(context, TimerRingService::class.java).apply {
                action = TimerRingService.ACTION_STOP
                data = Uri.parse("zenkitclock://timer-ring/stop/$timerId")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_TIMER_RING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.getString(R.string.timer_done_notification_title, name))
            .setContentText(context.getString(R.string.timer_done_notification_text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(contentIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, context.getString(R.string.timer_ring_restart), restartIntent)
            .addAction(0, context.getString(R.string.timer_ring_stop), stopIntent)
            .build()
    }

    fun cancelRing(context: Context, timerId: Long) {
        context.getSystemService(NotificationManager::class.java)?.cancel(RING_NOTIFICATION_ID)
        // The timer is finished, so its fallback notification (if any) is stale too.
        context.getSystemService(NotificationManager::class.java)?.cancel(FINISHED_TAG_PREFIX + timerId, FINISHED_NOTIFICATION_ID)
    }

    private fun contentIntent(context: Context, timerId: Long, kind: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            (timerId and 0x7FFFFFFF).toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                // Unique data keeps this PendingIntent from sharing identity with alarm / ring intents.
                data = Uri.parse("zenkitclock://$kind-timer/$timerId")
                putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_TIMER)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    const val RING_NOTIFICATION_ID = 0x0A20
    private const val FINISHED_NOTIFICATION_ID = 0x0A1F
    private const val FINISHED_TAG_PREFIX = "zenkit.clock.finished_timer."
    private const val RING_RESTART_REQUEST_CODE = 0x0A21
    private const val RING_STOP_REQUEST_CODE = 0x0A22
}
