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

    /** Picks a random built-in or library ringtone each time the alarm starts ringing. */
    RANDOM("random"),
    ;

    companion object {
        fun fromKey(key: String?): AlarmRingtone =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

enum class VibrateMode(val key: String) {
    DEFAULT("default"),
    STRONG("strong"),
    RAPID("rapid"),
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
    /** Shift schedule rule; the default keeps the legacy [repeatDays] weekday mask. */
    val rule: ScheduleRule = ScheduleRule(),
    /** One-off skip: the epoch day of the next occurrence to ignore once (null when none). */
    val skipNextEpochDay: Long? = null,
    val ringtone: AlarmRingtone = AlarmRingtone.MORNING,
    val vibrate: VibrateMode = VibrateMode.DEFAULT,
    val snoozeEnabled: Boolean = true,
    val snoozeIntervalMinutes: Int = 5,
    val snoozeMaxCount: Int = 3,
    /** Offline anti-snooze mission that must be completed before dismissing the ring page. */
    val wakeMission: WakeMissionType = WakeMissionType.NONE,
    /** Library custom ringtone chosen for [ringtone] == [AlarmRingtone.CUSTOM]; null uses the active legacy slot. */
    val customRingtoneId: Long? = null,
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
        rule = alarm.rule.normalized(),
    )

    /** One-shot alarms are legacy weekly rules without repeat days; anything using a shift rule repeats. */
    fun isRepeating(alarm: Alarm): Boolean =
        alarm.rule.pattern != SchedulePattern.WEEKLY || alarm.repeatDays.isNotEmpty()

    /**
     * Whether the alarm rings on [date].
     * Order of precedence: the one-off skipped date, explicit rule override, then pattern match
     * with optional statutory-holiday awareness.
     * Legacy weekly rules keep their exact historical semantics (one-shot alarms ignore holidays;
     * only Mon–Fri workday alarms gain adjusted makeup workdays). Alternating-week and cycle
     * rules treat makeup workdays as ring days when holiday skipping is on.
     */
    fun ringsOnDate(
        alarm: Alarm,
        date: LocalDate,
        calendar: HolidayCalendar = HolidayCalendar.EMPTY,
    ): Boolean {
        if (alarm.skipNextEpochDay == date.toEpochDay()) return false
        alarm.rule.overrides[date]?.let { return it }
        return when (alarm.rule.pattern) {
            SchedulePattern.WEEKLY -> ringsOnWeeklyDate(alarm, date, calendar)
            SchedulePattern.ALTERNATING_WEEK, SchedulePattern.CYCLE -> {
                val matches = alarm.rule.matchesDate(date)
                if (!alarm.skipHolidays) {
                    matches
                } else if (calendar.isHoliday(date)) {
                    false
                } else if (calendar.isMakeupWorkday(date)) {
                    true
                } else {
                    matches
                }
            }
        }
    }

    private fun ringsOnWeeklyDate(
        alarm: Alarm,
        date: LocalDate,
        calendar: HolidayCalendar,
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

    private fun triggerAtMillis(alarm: Alarm, date: LocalDate, zoneId: ZoneId): Long =
        date.atTime(alarm.hour.coerceIn(0, 23), alarm.minute.coerceIn(0, 59))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()

    /**
     * Up to [limit] trigger instants strictly after [nowMillis], in chronological order.
     * One-shot alarms yield at most their single next occurrence.
     */
    fun upcomingTriggers(
        alarm: Alarm,
        nowMillis: Long,
        limit: Int = 3,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calendar: HolidayCalendar = HolidayCalendar.EMPTY,
    ): List<Long> {
        if (!alarm.enabled || limit <= 0) return emptyList()
        val maxResults = if (isRepeating(alarm)) limit else 1
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val results = ArrayList<Long>(maxResults)
        for (dayOffset in 0L..366L) {
            val date = now.toLocalDate().plusDays(dayOffset)
            if (!ringsOnDate(alarm, date, calendar)) continue
            val candidateMillis = triggerAtMillis(alarm, date, zoneId)
            if (candidateMillis > nowMillis) {
                results += candidateMillis
                if (results.size >= maxResults) break
            }
        }
        return results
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
    ): Long? = upcomingTriggers(alarm, nowMillis, 1, zoneId, calendar).firstOrNull()

    /** One-shot alarms disable themselves after ringing; repeating alarms stay enabled. */
    fun afterFired(alarm: Alarm): Alarm =
        if (isRepeating(alarm)) alarm.copy(skipNextEpochDay = null) else alarm.copy(enabled = false, skipNextEpochDay = null)
}
