package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HolidayAlarmTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val calendar = ChinaHolidays.calendar

    private fun at(text: String): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun expected(text: String): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `workday alarm with holiday skip does not ring on statutory holidays`() {
        val alarm = Alarm(hour = 8, minute = 0, repeatDays = Alarms.WORKDAYS, skipHolidays = true)
        // 2026-10-01 (Thu) .. 2026-10-07 (Wed) are National Day holidays.
        (1..7).forEach { day ->
            val date = java.time.LocalDate.parse("2026-10-0$day")
            assertFalse(Alarms.ringsOnDate(alarm, date, calendar), "2026-10-0$day must be skipped")
        }
        // Ordinary Thursday still rings.
        assertTrue(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-10-08"), calendar))
        // Makeup working weekend rings even though it is Saturday / Sunday.
        assertTrue(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-10-10"), calendar))
        assertTrue(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-09-20"), calendar))
        // Ordinary weekend does not ring for a workday alarm.
        assertFalse(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-10-11"), calendar))
        assertFalse(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-12-26"), calendar))
    }

    @Test
    fun `workday alarm with holiday skip jumps over the National Day break to the next working morning`() {
        val alarm = Alarm(hour = 8, minute = 0, repeatDays = Alarms.WORKDAYS, skipHolidays = true)
        // Now: Wednesday 2026-09-30 09:00, just after the 08:00 alarm would have rung.
        val now = at("2026-09-30T09:00:00")
        assertEquals(expected("2026-10-08T08:00:00"), Alarms.nextTriggerMillis(alarm, now, zone, calendar))
    }

    @Test
    fun `workday alarm with holiday skip rings on the next makeup Saturday during a holiday stretch`() {
        // Before Spring Festival 2026: 2026-02-14 (Sat) is a makeup workday, 02-15..02-23 are off.
        val alarm = Alarm(hour = 7, minute = 30, repeatDays = Alarms.WORKDAYS, skipHolidays = true)
        assertTrue(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-02-14"), calendar))
        // From Friday 2026-02-13 08:00 the next ring is Saturday 2026-02-14 07:30.
        val now = at("2026-02-13T08:00:00")
        assertEquals(expected("2026-02-14T07:30:00"), Alarms.nextTriggerMillis(alarm, now, zone, calendar))
        // After the makeup Saturday it jumps past the whole holiday to Monday 2026-02-23? No: 02-23 is still off,
        // so the next working day is Tuesday 2026-02-24 07:30 (02-24 is not a holiday; 02-28 is a makeup Saturday).
        val afterMakeup = at("2026-02-14T09:00:00")
        assertEquals(expected("2026-02-24T07:30:00"), Alarms.nextTriggerMillis(alarm, afterMakeup, zone, calendar))
    }

    @Test
    fun `workday alarm without holiday skip ignores the holiday data`() {
        val alarm = Alarm(hour = 8, minute = 0, repeatDays = Alarms.WORKDAYS, skipHolidays = false)
        assertTrue(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-10-01"), calendar))
        // Sunday makeup day is not a regular workday for a non-holiday-aware alarm.
        assertFalse(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-10-10"), calendar))
        val now = at("2026-09-30T09:00:00")
        assertEquals(expected("2026-10-01T08:00:00"), Alarms.nextTriggerMillis(alarm, now, zone, calendar))
    }

    @Test
    fun `everyday alarm with holiday skip skips holidays but still rings on weekends and makeup days`() {
        val alarm = Alarm(hour = 9, minute = 0, repeatDays = DayOfWeek.entries.toSet(), skipHolidays = true)
        assertFalse(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-10-03"), calendar)) // Sat in holiday
        assertTrue(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-10-10"), calendar)) // makeup Saturday
        assertTrue(Alarms.ringsOnDate(alarm, java.time.LocalDate.parse("2026-10-11"), calendar)) // regular Sunday
        val now = at("2026-10-07T10:00:00")
        assertEquals(expected("2026-10-08T09:00:00"), Alarms.nextTriggerMillis(alarm, now, zone, calendar))
    }

    @Test
    fun `custom weekday schedule with holiday skip follows its own days plus makeup days`() {
        val weekendOnly = Alarm(hour = 10, minute = 0, repeatDays = setOf(DayOfWeek.SATURDAY), skipHolidays = true)
        // Saturday 2026-10-03 is inside the holiday -> skipped.
        assertFalse(Alarms.ringsOnDate(weekendOnly, java.time.LocalDate.parse("2026-10-03"), calendar))
        // Saturday 2026-10-10 is a makeup workday but still a selected weekday -> rings.
        assertTrue(Alarms.ringsOnDate(weekendOnly, java.time.LocalDate.parse("2026-10-10"), calendar))
        // Saturday 2026-10-17 is ordinary -> rings.
        assertTrue(Alarms.ringsOnDate(weekendOnly, java.time.LocalDate.parse("2026-10-17"), calendar))

        val sundayOnly = Alarm(hour = 10, minute = 0, repeatDays = setOf(DayOfWeek.SUNDAY), skipHolidays = true)
        // Sunday 2026-09-20 is a makeup workday; it is not a selected weekday, yet workday-style makeup rule
        // only extends Mon–Fri alarms, so a Sunday-only alarm behaves by its weekday match.
        assertTrue(Alarms.ringsOnDate(sundayOnly, java.time.LocalDate.parse("2026-09-20"), calendar))
    }

    @Test
    fun `one-shot alarm ignores holiday data`() {
        val oneShot = Alarm(hour = 8, minute = 0, repeatDays = emptySet(), skipHolidays = true)
        assertTrue(Alarms.ringsOnDate(oneShot, java.time.LocalDate.parse("2026-10-01"), calendar))
        val now = at("2026-09-30T09:00:00")
        assertEquals(expected("2026-10-01T08:00:00"), Alarms.nextTriggerMillis(oneShot, now, zone, calendar))
        // And later the same day it rolls to tomorrow regardless of the date being a holiday.
        val sameDayEarly = at("2026-10-01T07:00:00")
        assertEquals(expected("2026-10-01T08:00:00"), Alarms.nextTriggerMillis(oneShot, sameDayEarly, zone, calendar))
    }

    @Test
    fun `disabled alarm never triggers even on a holiday-aware schedule`() {
        val alarm = Alarm(hour = 8, minute = 0, repeatDays = Alarms.WORKDAYS, skipHolidays = true, enabled = false)
        assertEquals(null, Alarms.nextTriggerMillis(alarm, at("2026-12-28T01:00:00"), zone, calendar))
    }

    @Test
    fun `trigger timestamps agree with instant arithmetic in Shanghai`() {
        val alarm = Alarm(hour = 6, minute = 45, repeatDays = Alarms.WORKDAYS, skipHolidays = true)
        val now = Instant.parse("2026-12-28T01:00:00Z").toEpochMilli() // Monday 09:00 Shanghai
        // Next day (Tuesday 2026-12-29 06:45 Shanghai) = 2026-12-28T22:45:00Z
        assertEquals(
            Instant.parse("2026-12-28T22:45:00Z").toEpochMilli(),
            Alarms.nextTriggerMillis(alarm, now, zone, calendar),
        )
    }
}
