package com.zenkit.clock.widget

import com.zenkit.clock.domain.time.Alarm
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClockWidgetTextTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millis(dateTime: String): Long =
        LocalDateTime.parse(dateTime).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `date line combines short date and Chinese weekday`() {
        assertEquals("12月29日 周二", ClockWidgetText.dateLine(LocalDate.of(2026, 12, 29)))
        assertEquals("1月3日 周日", ClockWidgetText.dateLine(LocalDate.of(2027, 1, 3)))
    }

    @Test
    fun `next alarm line describes today tomorrow weekday and no alarm`() {
        val now = millis("2026-12-29T08:00")
        assertEquals("暂无闹钟", ClockWidgetText.nextAlarmLine(null, now, zone))
        assertEquals("下一条闹钟：今天 09:30", ClockWidgetText.nextAlarmLine(millis("2026-12-29T09:30"), now, zone))
        assertEquals("下一条闹钟：明天 07:05", ClockWidgetText.nextAlarmLine(millis("2026-12-30T07:05"), now, zone))
        assertEquals("下一条闹钟：周六 06:45", ClockWidgetText.nextAlarmLine(millis("2027-01-02T06:45"), now, zone))
    }

    @Test
    fun `next alarm trigger ignores disabled alarms and picks the earliest enabled one`() {
        val now = millis("2026-12-29T07:30")
        val alarms = listOf(
            Alarm(id = 1, hour = 7, minute = 0, enabled = false),
            Alarm(id = 2, hour = 8, minute = 0, enabled = true),
            Alarm(id = 3, hour = 9, minute = 0, enabled = true),
        )
        assertEquals(millis("2026-12-29T08:00"), ClockWidgetText.nextAlarmTrigger(alarms, now, zone))
        assertNull(ClockWidgetText.nextAlarmTrigger(alarms.filter { !it.enabled }, now, zone))
    }

    @Test
    fun `next alarm trigger moves past an alarm that just fired and respects repeating days`() {
        val now = millis("2026-12-29T08:00")
        val workday = Alarm(
            id = 1,
            hour = 8,
            minute = 0,
            enabled = true,
            repeatDays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
        )
        assertEquals(
            millis("2026-12-30T08:00"),
            ClockWidgetText.nextAlarmTrigger(listOf(workday), now, zone),
        )
    }
}
