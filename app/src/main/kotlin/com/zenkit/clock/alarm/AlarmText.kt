package com.zenkit.clock.alarm

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.SchedulePattern
import com.zenkit.clock.domain.time.TimeFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val WORKDAYS = setOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
)
private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

@Composable
fun nextAlarmTriggerText(triggerAtMillis: Long, nowMillis: Long): String {
    val zone = ZoneId.systemDefault()
    val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val triggerDate = Instant.ofEpochMilli(triggerAtMillis).atZone(zone).toLocalDate()
    val time = TimeFormat.formatHourMinute(triggerAtMillis, zone.id)
    return when (ChronoUnit.DAYS.between(nowDate, triggerDate)) {
        0L -> stringResource(R.string.alarm_next_today, time)
        1L -> stringResource(R.string.alarm_next_tomorrow, time)
        else -> stringResource(R.string.alarm_next_weekday, TimeFormat.weekdayShort(triggerDate.dayOfWeek), time)
    }
}

@Composable
fun repeatDaysSummary(days: Set<DayOfWeek>): String = when {
    days.isEmpty() -> stringResource(R.string.alarm_repeat_once)
    days.size == 7 -> stringResource(R.string.alarm_repeat_everyday)
    days == WORKDAYS -> stringResource(R.string.alarm_repeat_workdays)
    days == WEEKEND -> stringResource(R.string.alarm_repeat_weekend)
    else -> days.sortedBy { it.value }
        .joinToString(stringResource(R.string.list_separator)) { TimeFormat.weekdayShort(it) }
}

@Composable
fun alarmScheduleSummary(alarm: Alarm): String = when (alarm.rule.pattern) {
    SchedulePattern.WEEKLY -> repeatDaysSummary(alarm.repeatDays)
    SchedulePattern.ALTERNATING_WEEK -> stringResource(R.string.alarm_repeat_alternating_week)
    SchedulePattern.CYCLE -> stringResource(
        R.string.alarm_shift_cycle_option,
        alarm.rule.cycleWorkDays,
        (alarm.rule.cycleLengthDays - alarm.rule.cycleWorkDays).coerceAtLeast(0),
    )
}
