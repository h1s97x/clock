package com.zenkit.clock.widget

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ChinaHolidays
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ClockWidgetTextEdgeCaseTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun shanghai(text: String): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `next alarm line uses weekday for triggers beyond tomorrow`() {
        val now = shanghai("2026-12-29T08:00:00")
        val trigger = shanghai("2026-12-31T06:45:00")
        assertEquals("下一条闹钟：周四 06:45", ClockWidgetText.nextAlarmLine(trigger, now, zone))
    }

    @Test
    fun `next alarm line treats an identical date as today even before the time passes`() {
        val trigger = shanghai("2026-12-29T08:00:00")
        assertEquals("下一条闹钟：今天 08:00", ClockWidgetText.nextAlarmLine(trigger, trigger, zone))
        assertEquals(
            "下一条闹钟：今天 23:59",
            ClockWidgetText.nextAlarmLine(shanghai("2026-12-29T23:59:00"), shanghai("2026-12-29T00:00:00"), zone),
        )
        assertNull(
            ClockWidgetText.nextAlarmTrigger(emptyList(), shanghai("2026-12-29T00:00:00"), zone, ChinaHolidays.builtin),
        )
    }

    @Test
    fun `next alarm line rolls tomorrow across the year boundary`() {
        val now = shanghai("2026-12-31T23:30:00")
        val trigger = shanghai("2027-01-01T01:00:00")
        assertEquals("下一条闹钟：明天 01:00", ClockWidgetText.nextAlarmLine(trigger, now, zone))
    }

    @Test
    fun `next alarm line renders in the requested zone not the system zone`() {
        val newYork = ZoneId.of("America/New_York")
        val trigger = shanghai("2026-12-30T07:05:00")
        val now = shanghai("2026-12-29T08:00:00")
        assertEquals("下一条闹钟：明天 18:05", ClockWidgetText.nextAlarmLine(trigger, now, newYork))
        assertEquals("下一条闹钟：明天 07:05", ClockWidgetText.nextAlarmLine(trigger, now, zone))
    }

    @Test
    fun `next alarm trigger skips statutory holidays for workday alarms`() {
        val now = shanghai("2026-09-30T09:00:00")
        val holidayAware = Alarm(
            hour = 8,
            minute = 0,
            repeatDays = Alarms.WORKDAYS,
            skipHolidays = true,
        )
        val trigger = ClockWidgetText.nextAlarmTrigger(listOf(holidayAware), now, zone, ChinaHolidays.builtin)
        assertEquals(shanghai("2026-10-08T08:00:00"), trigger)

        val unaware = holidayAware.copy(skipHolidays = false)
        assertEquals(
            shanghai("2026-10-01T08:00:00"),
            ClockWidgetText.nextAlarmTrigger(listOf(unaware), now, zone, ChinaHolidays.builtin),
        )
    }

    @Test
    fun `next alarm trigger ignores disabled alarms and picks the earliest enabled one`() {
        val now = shanghai("2026-12-29T08:00:00")
        val disabledEarlier = Alarm(hour = 8, minute = 30, enabled = false)
        val oneShot = Alarm(hour = 9, minute = 0)
        val repeating = Alarm(hour = 23, minute = 0, repeatDays = setOf(DayOfWeek.MONDAY))

        val trigger = ClockWidgetText.nextAlarmTrigger(
            listOf(disabledEarlier, repeating, oneShot),
            now,
            zone,
            ChinaHolidays.builtin,
        )
        assertEquals(shanghai("2026-12-29T09:00:00"), trigger)
        assertNull(ClockWidgetText.nextAlarmTrigger(listOf(disabledEarlier), now, zone, ChinaHolidays.builtin))
    }

    @Test
    fun `date line formats year boundary dates`() {
        assertEquals("12月31日 周四", ClockWidgetText.dateLine(LocalDate.of(2026, 12, 31)))
        assertEquals("1月1日 周五", ClockWidgetText.dateLine(LocalDate.of(2027, 1, 1)))
    }
}
