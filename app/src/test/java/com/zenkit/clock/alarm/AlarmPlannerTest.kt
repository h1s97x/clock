package com.zenkit.clock.alarm

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ChinaHolidays
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.HolidayCalendar
import com.zenkit.clock.testing.FakeAlarmScheduler
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlarmPlannerTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun shanghai(text: String): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `enabled alarm plans next trigger and a 15 minute earlier reminder`() {
        val now = shanghai("2026-12-28T09:00:00")
        val alarm = Alarm(hour = 10, minute = 30)

        val plan = AlarmPlanner.plan(alarm, ClockSettings(), now, zone)

        assertTrue(plan.hasTrigger)
        assertEquals(shanghai("2026-12-28T10:30:00"), plan.triggerAtMillis)
        assertEquals(shanghai("2026-12-28T10:15:00"), plan.upcomingAtMillis)
    }

    @Test
    fun `reminder is skipped when the alarm is less than 15 minutes away or reminders are off`() {
        val alarm = Alarm(hour = 10, minute = 0)

        val soon = AlarmPlanner.plan(alarm, ClockSettings(), shanghai("2026-12-28T09:50:00"), zone)
        assertEquals(shanghai("2026-12-28T10:00:00"), soon.triggerAtMillis)
        assertNull(soon.upcomingAtMillis)

        val noReminder = AlarmPlanner.plan(
            alarm,
            ClockSettings(upcomingNotifyEnabled = false),
            shanghai("2026-12-28T08:00:00"),
            zone,
        )
        assertEquals(shanghai("2026-12-28T10:00:00"), noReminder.triggerAtMillis)
        assertNull(noReminder.upcomingAtMillis)
    }

    @Test
    fun `disabled alarm plans nothing and apply cancels both ring and reminder`() {
        val scheduler = FakeAlarmScheduler()
        val alarm = Alarm(id = 3, hour = 7, minute = 0, enabled = false)

        val plan = AlarmPlanner.plan(alarm, ClockSettings(), shanghai("2026-12-28T06:00:00"), zone)
        assertNull(plan.triggerAtMillis)
        assertNull(plan.upcomingAtMillis)

        AlarmPlanner.apply(scheduler, alarm, ClockSettings(), shanghai("2026-12-28T06:00:00"), zone)
        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(scheduler.upcomingScheduled.isEmpty())
        assertEquals(listOf(alarm), scheduler.cancelled)
        assertEquals(listOf(alarm), scheduler.upcomingCancelled)
    }

    @Test
    fun `one-shot alarm disables itself after ringing and is not rescheduled`() {
        val now = shanghai("2026-12-28T07:00:00")
        val alarm = Alarm(id = 1, hour = 7, minute = 0, ringtone = AlarmRingtone.BELL)
        val fired = Alarms.afterFired(alarm)
        assertFalse(fired.enabled)

        val scheduler = FakeAlarmScheduler()
        AlarmPlanner.apply(scheduler, fired, ClockSettings(), now, zone)

        assertTrue(scheduler.scheduled.isEmpty())
        assertTrue(scheduler.upcomingScheduled.isEmpty())
        assertEquals(listOf(fired), scheduler.cancelled)
        assertEquals(listOf(fired), scheduler.upcomingCancelled)
    }

    @Test
    fun `repeating alarm rolls forward to the next occurrence after firing`() {
        val now = shanghai("2026-12-28T07:00:00") // Monday 07:00, alarm just rang
        val alarm = Alarm(
            id = 2,
            hour = 7,
            minute = 0,
            repeatDays = Alarms.WORKDAYS,
            ringtone = AlarmRingtone.SYSTEM,
        )
        val fired = Alarms.afterFired(alarm)
        assertTrue(fired.enabled)

        val scheduler = FakeAlarmScheduler()
        AlarmPlanner.apply(scheduler, fired, ClockSettings(), now, zone)

        val next = shanghai("2026-12-29T07:00:00")
        assertEquals(fired to next, scheduler.scheduled.single())
        assertEquals(fired to (next - 15 * 60_000L), scheduler.upcomingScheduled.single())
        assertTrue(scheduler.upcomingCancelled.isEmpty())
    }

    @Test
    fun `workday alarm with holiday skipping plans around statutory holidays`() {
        val now = shanghai("2026-09-30T09:00:00")
        val alarm = Alarm(
            hour = 8,
            minute = 0,
            repeatDays = Alarms.WORKDAYS,
            skipHolidays = true,
        )

        val plan = AlarmPlanner.plan(
            alarm,
            ClockSettings(),
            now,
            zone,
            ChinaHolidays.builtin,
        )

        // National Day break 10-01..10-07: first ringing morning is 10-08 08:00.
        assertEquals(shanghai("2026-10-08T08:00:00"), plan.triggerAtMillis)
        assertEquals(shanghai("2026-10-08T07:45:00"), plan.upcomingAtMillis)
    }

    @Test
    fun `upcoming notification can be cancelled while keeping the ring alarm`() {
        val scheduler = FakeAlarmScheduler()
        val alarm = Alarm(id = 4, hour = 10, minute = 0)
        val now = shanghai("2026-12-28T09:00:00")

        AlarmPlanner.apply(
            scheduler,
            alarm,
            ClockSettings(upcomingNotifyEnabled = false),
            now,
            zone,
        )

        assertEquals(alarm to shanghai("2026-12-28T10:00:00"), scheduler.scheduled.single())
        assertTrue(scheduler.upcomingScheduled.isEmpty())
        assertEquals(listOf(alarm), scheduler.upcomingCancelled)
        assertTrue(scheduler.cancelled.isEmpty())
    }

    @Test
    fun `rescheduleAll arms enabled alarms and clears disabled ones`() {
        val scheduler = FakeAlarmScheduler()
        val now = shanghai("2026-12-28T09:00:00")
        val first = Alarm(id = 1, hour = 10, minute = 0)
        val second = Alarm(id = 2, hour = 18, minute = 0, repeatDays = Alarms.WORKDAYS)
        val disabled = Alarm(id = 3, hour = 6, minute = 0, enabled = false)

        AlarmPlanner.rescheduleAll(
            scheduler,
            listOf(first, second, disabled),
            ClockSettings(),
            now,
            zone,
            HolidayCalendar.EMPTY,
        )

        assertEquals(
            mapOf(
                first to shanghai("2026-12-28T10:00:00"),
                second to shanghai("2026-12-28T18:00:00"),
            ),
            scheduler.scheduled.toMap(),
        )
        assertEquals(2, scheduler.upcomingScheduled.size)
        assertNotNull(scheduler.upcomingScheduled.firstOrNull { it.first == first })
        assertEquals(listOf(disabled), scheduler.cancelled)
        assertEquals(listOf(disabled), scheduler.upcomingCancelled)
    }
}
