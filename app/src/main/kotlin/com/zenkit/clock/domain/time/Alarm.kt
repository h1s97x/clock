package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

data class Alarm(
    val id: Long = 0,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    /** Empty means a one-shot alarm that fires once at the next matching time. */
    val repeatDays: Set<DayOfWeek> = emptySet(),
    val enabled: Boolean = true,
)

object Alarms {
    fun normalize(alarm: Alarm): Alarm = alarm.copy(
        hour = alarm.hour.coerceIn(0, 23),
        minute = alarm.minute.coerceIn(0, 59),
        label = alarm.label.trim(),
    )

    /**
     * Next trigger strictly after [nowMillis], or null when the alarm is disabled.
     * Repeating alarms search the next matching weekday, one-shot alarms search today/tomorrow.
     */
    fun nextTriggerMillis(
        alarm: Alarm,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        if (!alarm.enabled) return null
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        for (dayOffset in 0L..7L) {
            val date = now.toLocalDate().plusDays(dayOffset)
            if (alarm.repeatDays.isNotEmpty() && date.dayOfWeek !in alarm.repeatDays) continue
            val candidateMillis = date
                .atTime(alarm.hour.coerceIn(0, 23), alarm.minute.coerceIn(0, 59))
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
            if (candidateMillis > nowMillis) return candidateMillis
        }
        return null
    }

    /** One-shot alarms disable themselves after ringing; repeating alarms stay enabled. */
    fun afterFired(alarm: Alarm): Alarm =
        if (alarm.repeatDays.isEmpty()) alarm.copy(enabled = false) else alarm
}
