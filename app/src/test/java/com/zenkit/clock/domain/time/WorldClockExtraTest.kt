package com.zenkit.clock.domain.time

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorldClockExtraTest {
    private fun millis(text: String): Long = Instant.parse(text).toEpochMilli()

    @Test
    fun `date offset reflects day boundary between zones`() {
        // 2026-12-28 07:00 UTC: Shanghai is 15:00 on the 28th, New York is 02:00 on the 28th
        val early = millis("2026-12-28T07:00:00Z")
        assertEquals(0, WorldClock.dateOffsetDays(early, "Asia/Shanghai", "America/New_York"))

        // 2026-12-28 18:00 UTC: Shanghai is 02:00 on the 29th, New York is 13:00 on the 28th
        val late = millis("2026-12-28T18:00:00Z")
        assertEquals(1, WorldClock.dateOffsetDays(late, "America/New_York", "Asia/Shanghai"))
        assertEquals(-1, WorldClock.dateOffsetDays(late, "Asia/Shanghai", "America/New_York"))
    }

    @Test
    fun `daylight saving flag follows zone rules`() {
        val summer = millis("2026-07-01T12:00:00Z")
        val winter = millis("2026-01-15T12:00:00Z")
        assertTrue(WorldClock.isDaylightSavingAt(summer, "America/New_York"))
        assertFalse(WorldClock.isDaylightSavingAt(winter, "America/New_York"))
        assertFalse(WorldClock.isDaylightSavingAt(summer, "Asia/Shanghai"))
    }

    @Test
    fun `half hour offsets are reported in minutes`() {
        val instant = millis("2026-11-23T06:00:00Z")
        // Kolkata is UTC+05:30, Shanghai is UTC+08:00, so Kolkata is 150 minutes behind.
        assertEquals(-150, WorldClock.offsetMinutesBetween("Asia/Shanghai", "Asia/Kolkata", instant))
        assertEquals(0, WorldClock.offsetMinutesBetween("Asia/Shanghai", "Asia/Shanghai", instant))
    }
}
