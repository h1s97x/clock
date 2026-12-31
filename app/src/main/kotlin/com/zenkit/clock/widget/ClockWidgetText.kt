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

/** Clock hand positions in degrees, clockwise from 12 o'clock. */
data class ClockHands(
    val hourDegrees: Float,
    val minuteDegrees: Float,
    val secondDegrees: Float,
)

/** Earliest upcoming alarm with its display label. */
data class NextAlarmInfo(
    val triggerAtMillis: Long,
    val label: String,
)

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
    ): Long? = nextAlarmInfo(alarms, nowMillis, zoneId, calendar)?.triggerAtMillis

    /** Earliest upcoming alarm (trigger and trimmed label), or null when nothing is scheduled. */
    fun nextAlarmInfo(
        alarms: List<Alarm>,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        calendar: HolidayCalendar = ChinaHolidays.calendar,
    ): NextAlarmInfo? = alarms.asSequence()
        .filter { it.enabled }
        .mapNotNull { alarm ->
            Alarms.nextTriggerMillis(alarm, nowMillis, zoneId, calendar)?.let { trigger ->
                NextAlarmInfo(trigger, alarm.label.trim())
            }
        }
        .minByOrNull { it.triggerAtMillis }

    /** Analog clock hand angles for the given instant. */
    fun clockHands(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): ClockHands {
        val time = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalTime()
        val hour = time.hour % 12
        val minute = time.minute
        val second = time.second
        return ClockHands(
            hourDegrees = hour * 30f + minute * 0.5f + second / 120f,
            minuteDegrees = minute * 6f + second * 0.1f,
            secondDegrees = second * 6f,
        )
    }

    /** Day label for the next alarm widget, e.g. 「明天 · 起床」 or 「今天」. */
    fun alarmDayLine(
        triggerAtMillis: Long,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        label: String = "",
    ): String {
        val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val triggerDate = Instant.ofEpochMilli(triggerAtMillis).atZone(zoneId).toLocalDate()
        val day = when (ChronoUnit.DAYS.between(nowDate, triggerDate)) {
            0L -> "今天"
            1L -> "明天"
            else -> TimeFormat.weekdayShort(triggerDate.dayOfWeek)
        }
        val trimmed = label.trim()
        return if (trimmed.isEmpty()) day else "$day · $trimmed"
    }

    /** Countdown line for the next alarm widget, e.g. 「还有 3 小时 20 分钟」. */
    fun countdownLine(triggerAtMillis: Long?, nowMillis: Long): String =
        if (triggerAtMillis == null) {
            "暂无已开启的闹钟"
        } else {
            "还有 ${TimeFormat.formatDistanceToAlarm(triggerAtMillis - nowMillis)}"
        }
}
