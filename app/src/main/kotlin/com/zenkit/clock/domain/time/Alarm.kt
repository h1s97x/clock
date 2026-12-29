package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class AlarmRingtone(val key: String) {
    DEFAULT("default"),
    MORNING("morning"),
    BREEZE("breeze"),
    BELL("bell"),

    /** User-imported audio file (persisted document URI or app-private copy); falls back to a built-in tone when missing. */
    CUSTOM("custom"),

    /** A ringtone picked from the device's system alarm / ringtone / notification sounds. */
    SYSTEM("system"),
    ;

    companion object {
        fun fromKey(key: String?): AlarmRingtone =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

enum class VibrateMode(val key: String) {
    DEFAULT("default"),
    STRONG("strong"),
    OFF("off"),
    ;

    companion object {
        fun fromKey(key: String?): VibrateMode =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

data class Alarm(
    val id: Long = 0,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    /** Empty means a one-shot alarm that fires once at the next matching time. */
    val repeatDays: Set<DayOfWeek> = emptySet(),
    val enabled: Boolean = true,
    /** Statutory holiday aware: skip holidays, ring on adjusted makeup workdays. */
    val skipHolidays: Boolean = false,
    val ringtone: AlarmRingtone = AlarmRingtone.MORNING,
    val vibrate: VibrateMode = VibrateMode.DEFAULT,
    val snoozeEnabled: Boolean = true,
    val snoozeIntervalMinutes: Int = 5,
    val snoozeMaxCount: Int = 3,
)

object Alarms {
    val WORKDAYS: Set<DayOfWeek> = setOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
    )
    val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    const val MIN_SNOOZE_MINUTES = 1
    const val MAX_SNOOZE_MINUTES = 30
    const val MIN_SNOOZE_COUNT = 1
    const val MAX_SNOOZE_COUNT = 10

    fun normalize(alarm: Alarm): Alarm = alarm.copy(
        hour = alarm.hour.coerceIn(0, 23),
        minute = alarm.minute.coerceIn(0, 59),
        label = alarm.label.trim(),
        snoozeIntervalMinutes = alarm.snoozeIntervalMinutes.coerceIn(MIN_SNOOZE_MINUTES, MAX_SNOOZE_MINUTES),
        snoozeMaxCount = alarm.snoozeMaxCount.coerceIn(MIN_SNOOZE_COUNT, MAX_SNOOZE_COUNT),
    )

    /**
     * Whether the alarm rings on [date].
     * One-shot alarms always match (the next trigger is simply today or tomorrow).
     * With [Alarm.skipHolidays] enabled:
     *  - statutory holidays never ring;
     *  - adjusted makeup workdays ring for workday-style alarms (Mon–Fri, or any alarm that already includes that day).
     */
    fun ringsOnDate(
        alarm: Alarm,
        date: LocalDate,
        calendar: HolidayCalendar = HolidayCalendar.EMPTY,
    ): Boolean {
        if (alarm.repeatDays.isEmpty()) return true
        val weekdayMatch = date.dayOfWeek in alarm.repeatDays
        if (!alarm.skipHolidays) return weekdayMatch
        if (calendar.isHoliday(date)) return false
        if (calendar.isMakeupWorkday(date)) {
            return weekdayMatch || alarm.repeatDays == WORKDAYS
        }
        return weekdayMatch
    }

    /**
     * Next trigger strictly after [nowMillis], or null when the alarm is disabled.
     * Repeating alarms search the next matching day (up to a full yearly cycle to cover long holiday stretches).
     */
    fun nextTriggerMillis(
        alarm: Alarm,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calendar: HolidayCalendar = HolidayCalendar.EMPTY,
    ): Long? {
        if (!alarm.enabled) return null
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        for (dayOffset in 0L..366L) {
            val date = now.toLocalDate().plusDays(dayOffset)
            if (!ringsOnDate(alarm, date, calendar)) continue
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
