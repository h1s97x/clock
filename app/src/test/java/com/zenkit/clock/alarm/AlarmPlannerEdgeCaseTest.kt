package com.zenkit.clock.alarm

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.HolidayCalendar
import com.zenkit.clock.testing.FakeAlarmScheduler
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlarmPlannerEdgeCaseTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun shanghai(text: String): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `reminder requires strictly more than fifteen minutes of lead time`() {
        val alarm = Alarm(hour = 10, minute = 0)

        val exact = AlarmPlanner.plan(alarm, ClockSettings(), shanghai("2026-12-28T09:45:00"), zone)
        assertEquals(shanghai("2026-12-28T10:00:00"), exact.triggerAtMillis)
        assertNull(exact.upcomingAtMillis)

        val oneMilliEarlier = AlarmPlanner.plan(alarm, ClockSettings(), shanghai("2026-12-28T09:44:59.999"), zone)
        assertEquals(shanghai("2026-12-28T10:00:00"), oneMilliEarlier.triggerAtMillis)
        assertEquals(shanghai("2026-12-28T09:45:00"), oneMilliEarlier.upcomingAtMillis)
    }

    @Test
    fun `apply cancels stale reminders when the alarm is too close for one`() {
        val scheduler = FakeAlarmScheduler()
        val alarm = Alarm(id = 2, hour = 10, minute = 0)

        AlarmPlanner.apply(scheduler, alarm, ClockSettings(), shanghai("2026-12-28T09:45:00"), zone)

        assertEquals(listOf(alarm), scheduler.scheduled.map { it.first })
        assertEquals(shanghai("2026-12-28T10:00:00"), scheduler.scheduled.single().second)
        assertTrue(scheduler.upcomingScheduled.isEmpty())
        assertEquals(listOf(alarm), scheduler.upcomingCancelled)
    }

    @Test
    fun `alarm without any ringable day inside a year plans nothing and cancels both slots`() {
        val start = LocalDate.of(2026, 12, 1)
        val offDays = (0L until 500L).map { start.plusDays(it) }.toSet()
        val calendar = HolidayCalendar(offDays, emptySet())
        val alarm = Alarm(
            id = 7,
            hour = 8,
            minute = 0,
            repeatDays = DayOfWeek.entries.toSet(),
            skipHolidays = true,
        )
        val now = shanghai("2026-12-28T06:00:00")

        val plan = AlarmPlanner.plan(alarm, ClockSettings(), now, zone, calendar)
        assertNull(plan.triggerAtMillis)
        assertNull(plan.upcomingAtMillis)
        assertTrue(!plan.hasTrigger)

        val scheduler = FakeAlarmScheduler()
        AlarmPlanner.apply(scheduler, alarm, ClockSettings(), now, zone, calendar)
        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(scheduler.upcomingScheduled.isEmpty())
        assertEquals(listOf(alarm), scheduler.cancelled)
        assertEquals(listOf(alarm), scheduler.upcomingCancelled)
    }

    @Test
    fun `reschedule all with an empty list leaves the scheduler untouched`() {
        val scheduler = FakeAlarmScheduler()
        AlarmPlanner.rescheduleAll(scheduler, emptyList(), ClockSettings(), shanghai("2026-12-28T06:00:00"), zone)
        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(scheduler.cancelled.isEmpty())
        assertTrue(scheduler.upcomingScheduled.isEmpty())
        assertTrue(scheduler.upcomingCancelled.isEmpty())
    }

    @Test
    fun `reschedule all applies every alarm independently including unschedulable ones`() {
        val offDays = (0L until 500L).map { LocalDate.of(2026, 12, 1).plusDays(it) }.toSet()
        val calendar = HolidayCalendar(offDays, emptySet())
        val disabled = Alarm(id = 1, hour = 7, minute = 0, enabled = false)
        val neverRings = Alarm(
            id = 2,
            hour = 8,
            minute = 0,
            repeatDays = DayOfWeek.entries.toSet(),
            skipHolidays = true,
        )
        val normal = Alarm(id = 3, hour = 9, minute = 0)
        val now = shanghai("2026-12-28T06:00:00")

        val scheduler = FakeAlarmScheduler()
        AlarmPlanner.rescheduleAll(scheduler, listOf(disabled, neverRings, normal), ClockSettings(), now, zone, calendar)

        assertEquals(listOf(3L), scheduler.scheduled.map { it.first.id })
        assertEquals(shanghai("2026-12-28T09:00:00"), scheduler.scheduled.single().second)
        assertEquals(listOf(1L, 2L), scheduler.cancelled.map { it.id })
        assertEquals(listOf(1L, 2L), scheduler.upcomingCancelled.map { it.id })
        assertEquals(listOf(3L), scheduler.upcomingScheduled.map { it.first.id })
        assertNotNull(scheduler.upcomingScheduled.single().second)
    }
}
