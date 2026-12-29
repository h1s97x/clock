package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AlarmEdgeCaseTest {
    private val shanghai = ZoneId.of("Asia/Shanghai")
    private val newYork = ZoneId.of("America/New_York")

    private fun millis(text: String): Long = Instant.parse(text).toEpochMilli()

    @Test
    fun `normalize clamps snooze settings to their supported ranges`() {
        val low = Alarms.normalize(Alarm(hour = -1, minute = 60, snoozeIntervalMinutes = 0, snoozeMaxCount = 0))
        assertEquals(0, low.hour)
        assertEquals(59, low.minute)
        assertEquals(Alarms.MIN_SNOOZE_MINUTES, low.snoozeIntervalMinutes)
        assertEquals(Alarms.MIN_SNOOZE_COUNT, low.snoozeMaxCount)

        val high = Alarms.normalize(Alarm(hour = 99, minute = 99, snoozeIntervalMinutes = 99, snoozeMaxCount = 99))
        assertEquals(23, high.hour)
        assertEquals(59, high.minute)
        assertEquals(Alarms.MAX_SNOOZE_MINUTES, high.snoozeIntervalMinutes)
        assertEquals(Alarms.MAX_SNOOZE_COUNT, high.snoozeMaxCount)
    }

    @Test
    fun `next trigger clamps out of range hour and minute`() {
        val alarm = Alarm(hour = 25, minute = 70)
        val now = millis("2026-12-28T14:00:00Z") // 22:00 Shanghai
        // Clamped to 23:59 Shanghai on the same day (15:59Z).
        assertEquals(millis("2026-12-28T15:59:00Z"), Alarms.nextTriggerMillis(alarm, now, shanghai))
    }

    @Test
    fun `trigger strictly one millisecond after the scheduled time rolls to the next day`() {
        val alarm = Alarm(hour = 7, minute = 30)
        val now = millis("2026-12-27T23:30:00.001Z") // 07:30:00.001 Shanghai
        assertEquals(millis("2026-12-28T23:30:00Z"), Alarms.nextTriggerMillis(alarm, now, shanghai))

        val justBefore = millis("2026-12-27T23:29:59.999Z")
        assertEquals(millis("2026-12-27T23:30:00Z"), Alarms.nextTriggerMillis(alarm, justBefore, shanghai))
    }

    @Test
    fun `repeating alarm picks the daylight saving offset of the target day`() {
        // US daylight saving starts on Sunday 2026-03-08 at 02:00 local.
        val alarm = Alarm(hour = 7, minute = 0, repeatDays = setOf(DayOfWeek.SUNDAY))
        val beforeSwitch = millis("2026-03-07T14:00:00Z") // 09:00 EST on Saturday
        // Sunday 07:00 is EDT (-4) = 11:00Z, not 12:00Z.
        assertEquals(millis("2026-03-08T11:00:00Z"), Alarms.nextTriggerMillis(alarm, beforeSwitch, newYork))

        // Winter Sunday 2026-01-11 07:00 is EST (-5) = 12:00Z.
        val winter = millis("2026-01-10T15:00:00Z") // 10:00 EST on Saturday
        assertEquals(millis("2026-01-11T12:00:00Z"), Alarms.nextTriggerMillis(alarm, winter, newYork))
    }

    @Test
    fun `holiday aware alarm returns null when every day in the search window is a holiday`() {
        val start = LocalDate.of(2026, 12, 28)
        val offDays = (0L..400L).map { start.plusDays(it) }.toSet()
        val calendar = HolidayCalendar(offDays, emptySet())
        val alarm = Alarm(
            hour = 8,
            minute = 0,
            repeatDays = DayOfWeek.entries.toSet(),
            skipHolidays = true,
        )
        val now = millis("2026-12-27T22:00:00Z") // 06:00 Shanghai on 2026-12-28
        assertNull(Alarms.nextTriggerMillis(alarm, now, shanghai, calendar))
    }

    @Test
    fun `alarm enum keys round trip and unknown keys fall back`() {
        AlarmRingtone.entries.forEach { assertEquals(it, AlarmRingtone.fromKey(it.key)) }
        assertEquals(AlarmRingtone.DEFAULT, AlarmRingtone.fromKey(null))
        assertEquals(AlarmRingtone.DEFAULT, AlarmRingtone.fromKey(""))
        assertEquals(AlarmRingtone.DEFAULT, AlarmRingtone.fromKey("BELL"))

        VibrateMode.entries.forEach { assertEquals(it, VibrateMode.fromKey(it.key)) }
        assertEquals(VibrateMode.DEFAULT, VibrateMode.fromKey("loud"))
        assertEquals(VibrateMode.DEFAULT, VibrateMode.fromKey(null))

        DismissMode.entries.forEach { assertEquals(it, DismissMode.fromKey(it.key)) }
        assertEquals(DismissMode.BUTTON, DismissMode.fromKey("swipe"))
        assertEquals(DismissMode.BUTTON, DismissMode.fromKey(null))
    }

    @Test
    fun `workday and weekend day sets are disjoint and complete`() {
        assertEquals(5, Alarms.WORKDAYS.size)
        assertEquals(2, Alarms.WEEKEND.size)
        assertEquals(emptySet(), Alarms.WORKDAYS intersect Alarms.WEEKEND)
        assertEquals(DayOfWeek.entries.toSet(), Alarms.WORKDAYS + Alarms.WEEKEND)
    }

    @Test
    fun `one-shot alarm with holiday skipping still rings on a holiday`() {
        val calendar = HolidayCalendar(setOf(LocalDate.of(2026, 10, 1)), emptySet())
        val oneShot = Alarm(hour = 8, minute = 0, repeatDays = emptySet(), skipHolidays = true)
        assertEquals(true, Alarms.ringsOnDate(oneShot, LocalDate.of(2026, 10, 1), calendar))
    }
}
