package com.zenkit.clock.alarm

import android.content.Context
import android.content.Intent
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.RingAlert
import com.zenkit.clock.domain.time.VibrateMode
import com.zenkit.clock.domain.time.WakeMissionType

/** Packs / unpacks a [RingAlert] into Intent extras (shared by the snooze broadcast and the ring activity). */
object RingAlertExtras {
    const val EXTRA_ALARM_ID = "extra_alert_alarm_id"
    const val EXTRA_HOUR = "extra_alert_hour"
    const val EXTRA_MINUTE = "extra_alert_minute"
    const val EXTRA_LABEL = "extra_alert_label"
    const val EXTRA_RINGTONE = "extra_alert_ringtone"
    const val EXTRA_VIBRATE = "extra_alert_vibrate"
    const val EXTRA_SNOOZE_ENABLED = "extra_alert_snooze_enabled"
    const val EXTRA_SNOOZE_INTERVAL = "extra_alert_snooze_interval"
    const val EXTRA_SNOOZE_REMAINING = "extra_alert_snooze_remaining"
    const val EXTRA_WAKE_MISSION = "extra_alert_wake_mission"
    const val EXTRA_CUSTOM_RINGTONE_ID = "extra_alert_custom_ringtone_id"

    fun write(intent: Intent, alert: RingAlert): Intent = intent.apply {
        putExtra(EXTRA_ALARM_ID, alert.alarmId)
        putExtra(EXTRA_HOUR, alert.hour)
        putExtra(EXTRA_MINUTE, alert.minute)
        putExtra(EXTRA_LABEL, alert.label)
        putExtra(EXTRA_RINGTONE, alert.ringtone.key)
        putExtra(EXTRA_VIBRATE, alert.vibrate.key)
        putExtra(EXTRA_SNOOZE_ENABLED, alert.snoozeEnabled)
        putExtra(EXTRA_SNOOZE_INTERVAL, alert.snoozeIntervalMinutes)
        putExtra(EXTRA_SNOOZE_REMAINING, alert.snoozeRemaining)
        putExtra(EXTRA_WAKE_MISSION, alert.wakeMission.key)
        putExtra(EXTRA_CUSTOM_RINGTONE_ID, alert.customRingtoneId ?: -1L)
    }

    fun read(intent: Intent?): RingAlert? {
        if (intent == null) return null
        if (!intent.hasExtra(EXTRA_ALARM_ID)) return null
        return RingAlert(
            alarmId = intent.getLongExtra(EXTRA_ALARM_ID, 0L),
            hour = intent.getIntExtra(EXTRA_HOUR, 0).coerceIn(0, 23),
            minute = intent.getIntExtra(EXTRA_MINUTE, 0).coerceIn(0, 59),
            label = intent.getStringExtra(EXTRA_LABEL).orEmpty(),
            ringtone = AlarmRingtone.fromKey(intent.getStringExtra(EXTRA_RINGTONE)),
            vibrate = VibrateMode.fromKey(intent.getStringExtra(EXTRA_VIBRATE)),
            snoozeEnabled = intent.getBooleanExtra(EXTRA_SNOOZE_ENABLED, false),
            snoozeIntervalMinutes = intent.getIntExtra(EXTRA_SNOOZE_INTERVAL, 5).coerceIn(1, 30),
            snoozeRemaining = intent.getIntExtra(EXTRA_SNOOZE_REMAINING, 0).coerceAtLeast(0),
            wakeMission = WakeMissionType.fromKey(intent.getStringExtra(EXTRA_WAKE_MISSION)),
            customRingtoneId = intent.getLongExtra(EXTRA_CUSTOM_RINGTONE_ID, -1L).takeIf { it >= 0L },
        )
    }

    fun toSnoozeIntent(context: Context, alert: RingAlert): Intent =
        write(
            Intent(context, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_FIRE_SNOOZE
                data = android.net.Uri.parse("zenkitclock://alarm/${alert.alarmId}/snooze")
            },
            alert,
        )
}
