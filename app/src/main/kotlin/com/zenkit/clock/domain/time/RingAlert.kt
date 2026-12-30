package com.zenkit.clock.domain.time

/**
 * Snapshot used by the full-screen ringing experience and by snoozed re-rings.
 * It is self-contained so that a snooze broadcast can re-ring even if the alarm was edited in the meantime.
 */
data class RingAlert(
    val alarmId: Long,
    val hour: Int,
    val minute: Int,
    val label: String,
    val ringtone: AlarmRingtone,
    val vibrate: VibrateMode,
    val snoozeEnabled: Boolean,
    val snoozeIntervalMinutes: Int,
    /** How many snoozes are still allowed after the current ring. */
    val snoozeRemaining: Int,
    val wakeMission: WakeMissionType = WakeMissionType.NONE,
    /** Library custom ringtone chosen when [ringtone] == [AlarmRingtone.CUSTOM]. */
    val customRingtoneId: Long? = null,
) {
    fun canSnooze(): Boolean = snoozeEnabled && snoozeRemaining > 0

    fun afterSnooze(): RingAlert = copy(snoozeRemaining = (snoozeRemaining - 1).coerceAtLeast(0))

    fun snoozeTriggerAtMillis(nowMillis: Long): Long =
        nowMillis + snoozeIntervalMinutes.coerceIn(1, 30) * 60_000L

    companion object {
        /** Builds the ring snapshot from a stored alarm, resolving「跟随默认」to the settings default ringtone. */
        fun fromAlarm(alarm: Alarm, settings: ClockSettings): RingAlert = RingAlert(
            alarmId = alarm.id,
            hour = alarm.hour,
            minute = alarm.minute,
            label = alarm.label,
            ringtone = if (alarm.ringtone == AlarmRingtone.DEFAULT) settings.defaultRingtone else alarm.ringtone,
            vibrate = alarm.vibrate,
            snoozeEnabled = alarm.snoozeEnabled,
            snoozeIntervalMinutes = alarm.snoozeIntervalMinutes,
            snoozeRemaining = if (alarm.snoozeEnabled) alarm.snoozeMaxCount else 0,
            wakeMission = alarm.wakeMission,
            customRingtoneId = alarm.customRingtoneId,
        )
    }
}

/** Pure volume ramp used by 铃声渐响. */
object RingVolume {
    const val FADE_DURATION_MILLIS = 30_000L
    private const val FLOOR = 0.15f

    fun at(elapsedMillis: Long, fadeIn: Boolean, target: Float): Float =
        at(elapsedMillis, FADE_DURATION_MILLIS, fadeIn, target)

    /** Ramp variant with a configurable [fadeDurationMillis]; a non-positive duration behaves like fade disabled. */
    fun at(elapsedMillis: Long, fadeDurationMillis: Long, fadeIn: Boolean, target: Float): Float {
        val clampedTarget = target.coerceIn(0f, 1f)
        if (!fadeIn || fadeDurationMillis <= 0L) return clampedTarget
        val fraction = (elapsedMillis.coerceAtLeast(0).toFloat() / fadeDurationMillis).coerceIn(0f, 1f)
        return (clampedTarget * (FLOOR + (1f - FLOOR) * fraction)).coerceIn(0f, 1f)
    }
}
