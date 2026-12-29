package com.zenkit.clock.widget

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ChinaHolidays
import com.zenkit.clock.domain.time.HolidayCalendar
import com.zenkit.clock.domain.time.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Pure formatting helpers for the home screen clock widget, unit-testable on the JVM. */
object ClockWidgetText {
    /** e.g. 「12月29日 周二」. */
    fun dateLine(date: LocalDate): String =
        "${TimeFormat.formatShortDate(date)} ${TimeFormat.weekdayShort(date.dayOfWeek)}"

    /** e.g. 「下一条闹钟：今天 07:30」「下一条闹钟：明天 07:30」「暂无闹钟」. */
    fun nextAlarmLine(
        triggerAtMillis: Long?,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (triggerAtMillis == null) return "暂无闹钟"
        val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val triggerDate = Instant.ofEpochMilli(triggerAtMillis).atZone(zoneId).toLocalDate()
        val time = TimeFormat.formatHourMinute(triggerAtMillis, zoneId.id)
        val day = when (ChronoUnit.DAYS.between(nowDate, triggerDate)) {
            0L -> "今天"
            1L -> "明天"
            else -> TimeFormat.weekdayShort(triggerDate.dayOfWeek)
        }
        return "下一条闹钟：$day $time"
    }

    /** Earliest upcoming trigger among enabled alarms, or null when nothing is scheduled. */
    fun nextAlarmTrigger(
        alarms: List<Alarm>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calendar: HolidayCalendar = ChinaHolidays.calendar,
    ): Long? = alarms.asSequence()
        .filter { it.enabled }
        .mapNotNull { Alarms.nextTriggerMillis(it, nowMillis, zoneId, calendar) }
        .minOrNull()
}
