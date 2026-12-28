package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlarmTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(text: String): Long = Instant.parse(text).toEpochMilli()

    @Test
    fun `disabled alarm has no next trigger`() {
        val alarm = Alarm(hour = 7, minute = 30, enabled = false)
        assertNull(Alarms.nextTriggerMillis(alarm, millis("2026-12-28T00:00:00Z"), zone))
    }

    @Test
    fun `one-shot alarm later today fires today`() {
        val alarm = Alarm(hour = 7, minute = 30)
        // 2026-12-28 05:00 in Shanghai
        val now = millis("2026-12-27T21:00:00Z")
        val next = Alarms.nextTriggerMillis(alarm, now, zone)
        assertEquals(millis("2026-12-27T23:30:00Z"), next)
    }

    @Test
    fun `one-shot alarm already passed fires tomorrow`() {
        val alarm = Alarm(hour = 7, minute = 30)
        // 2026-12-28 09:00 in Shanghai
        val now = millis("2026-12-28T01:00:00Z")
        val next = Alarms.nextTriggerMillis(alarm, now, zone)
        assertEquals(millis("2026-12-28T23:30:00Z"), next)
    }

    @Test
    fun `one-shot alarm exactly at current time waits for next day`() {
        val alarm = Alarm(hour = 7, minute = 30)
        val now = millis("2026-12-27T23:30:00Z")
        val next = Alarms.nextTriggerMillis(alarm, now, zone)
        assertEquals(millis("2026-12-28T23:30:00Z"), next)
    }

    @Test
    fun `repeating alarm finds next matching weekday`() {
        // 2026-12-28 is a Monday
        val now = millis("2026-12-28T01:00:00Z") // Monday 09:00 Shanghai
        val alarm = Alarm(hour = 8, minute = 0, repeatDays = setOf(DayOfWeek.WEDNESDAY))
        val next = Alarms.nextTriggerMillis(alarm, now, zone)
        val nextZoned = Instant.ofEpochMilli(assertNotNull(next)).atZone(zone)
        assertEquals(DayOfWeek.WEDNESDAY, nextZoned.dayOfWeek)
        assertEquals(8, nextZoned.hour)
        assertEquals(0, nextZoned.minute)
        assertEquals(LocalDate.of(2026, 12, 30), nextZoned.toLocalDate())
    }

    @Test
    fun `repeating alarm earlier on the same weekday still fires today`() {
        val now = millis("2026-12-28T01:00:00Z") // Monday 09:00 Shanghai
        val alarm = Alarm(hour = 10, minute = 15, repeatDays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
        val next = Alarms.nextTriggerMillis(alarm, now, zone)
        val nextZoned = Instant.ofEpochMilli(assertNotNull(next)).atZone(zone)
        assertEquals(DayOfWeek.MONDAY, nextZoned.dayOfWeek)
        assertEquals(10, nextZoned.hour)
        assertEquals(15, nextZoned.minute)
    }

    @Test
    fun `after fired disables one-shot but keeps repeating enabled`() {
        val once = Alarm(hour = 7, minute = 0)
        assertFalse(Alarms.afterFired(once).enabled)

        val repeating = Alarm(hour = 7, minute = 0, repeatDays = setOf(DayOfWeek.MONDAY))
        assertTrue(Alarms.afterFired(repeating).enabled)
    }

    @Test
    fun `normalize clamps and trims fields`() {
        val alarm = Alarms.normalize(Alarm(hour = 30, minute = -5, label = "  起床  "))
        assertEquals(23, alarm.hour)
        assertEquals(0, alarm.minute)
        assertEquals("起床", alarm.label)
    }
}
