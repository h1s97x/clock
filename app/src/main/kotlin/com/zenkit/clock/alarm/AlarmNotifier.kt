package com.zenkit.clock.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.zenkit.clock.MainActivity
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.RingAlert
import com.zenkit.clock.domain.time.TimeFormat

object AlarmNotifier {
    /** Full-screen ring channel: silent, the ring sound and vibration are driven by RingActivity itself. */
    const val CHANNEL_RING = "zenkit_clock_ring"

    /** Heads-up channel for「即将响铃」notifications 15 minutes before an alarm. */
    const val CHANNEL_UPCOMING = "zenkit_clock_upcoming"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_RING) == null) {
            val ringChannel = NotificationChannel(
                CHANNEL_RING,
                context.getString(R.string.alarm_channel_ring_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.alarm_channel_ring_description)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(ringChannel)
        }
        if (manager.getNotificationChannel(CHANNEL_UPCOMING) == null) {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val upcomingChannel = NotificationChannel(
                CHANNEL_UPCOMING,
                context.getString(R.string.alarm_channel_upcoming_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.alarm_channel_upcoming_description)
                setSound(android.provider.Settings.System.DEFAULT_NOTIFICATION_URI, attributes)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(upcomingChannel)
        }
    }

    fun canPostNotifications(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Android 14+ can revoke full-screen intents; older releases grant it via the manifest permission. */
    fun canUseFullScreenIntent(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true

    /** Builds the high-priority ring notification; only attaches a full-screen intent when permitted. */
    fun buildRingNotification(context: Context, alert: RingAlert): Notification {
        ensureChannels(context)
        val ringIntent = RingActivity.intent(context, alert)
        val ringPendingIntent = PendingIntent.getActivity(
            context,
            RING_REQUEST_CODE,
            ringIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val contentText = if (alert.label.isBlank()) {
            context.getString(R.string.alarm_notification_text_default)
        } else {
            context.getString(R.string.alarm_notification_text, alert.label)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_RING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.getString(R.string.alarm_notification_title, TimeFormat.formatTime(alert.hour, alert.minute)))
            .setContentText(contentText)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(ringPendingIntent)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (canUseFullScreenIntent(context)) {
            builder.setFullScreenIntent(ringPendingIntent, true)
        }
        if (alert.canSnooze()) {
            val snoozeIntent = PendingIntent.getService(
                context,
                RING_SNOOZE_REQUEST_CODE,
                Intent(context, AlarmRingService::class.java).setAction(AlarmRingService.ACTION_SNOOZE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, context.getString(R.string.alarm_ring_snooze_action), snoozeIntent)
        }
        val dismissIntent = PendingIntent.getService(
            context,
            RING_DISMISS_REQUEST_CODE,
            Intent(context, AlarmRingService::class.java).setAction(AlarmRingService.ACTION_DISMISS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        builder.addAction(0, context.getString(R.string.alarm_ring_dismiss), dismissIntent)
        return builder.build()
    }

    /** Fallback ring notification used when the foreground service could not be started. */
    fun notifyRing(context: Context, alert: RingAlert) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(RING_NOTIFICATION_ID, buildRingNotification(context, alert))
    }

    fun cancelRing(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(RING_NOTIFICATION_ID)
    }

    fun notifyUpcoming(context: Context, alarm: Alarm) {
        ensureChannels(context)
        if (!canPostNotifications(context)) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val timeText = TimeFormat.formatTime(alarm.hour, alarm.minute)
        val minutes = (com.zenkit.clock.domain.time.ClockSettings.UPCOMING_NOTIFY_LEAD_MILLIS / 60_000L).toInt()
        val contentText = if (alarm.label.isBlank()) {
            context.getString(R.string.alarm_upcoming_text, minutes)
        } else {
            context.getString(R.string.alarm_upcoming_text_label, alarm.label, minutes)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            alarm.id.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                // Unique data keeps this PendingIntent from sharing identity with ring / timer intents.
                data = Uri.parse("zenkitclock://upcoming-alarm/${alarm.id}")
                putExtra(MainActivity.EXTRA_TAB, MainActivity.TAB_ALARM)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_UPCOMING)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.getString(R.string.alarm_upcoming_title, timeText))
            .setContentText(contentText)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        // Per-alarm tag keeps upcoming reminders collision-free with ring and timer notifications.
        manager.notify(upcomingTag(alarm.id), UPCOMING_NOTIFICATION_ID, notification)
    }

    fun cancelUpcoming(context: Context, alarmId: Long) {
        context.getSystemService(NotificationManager::class.java)
            ?.cancel(upcomingTag(alarmId), UPCOMING_NOTIFICATION_ID)
    }

    private const val RING_REQUEST_CODE = 0x0A1A
    private const val RING_SNOOZE_REQUEST_CODE = 0x0A1C
    private const val RING_DISMISS_REQUEST_CODE = 0x0A1D
    const val RING_NOTIFICATION_ID = 0x0A1B
    private const val UPCOMING_NOTIFICATION_ID = 0x0A1E

    private fun upcomingTag(alarmId: Long): String = "zenkit.clock.upcoming.$alarmId"
}
