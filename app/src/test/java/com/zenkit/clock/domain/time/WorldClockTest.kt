package com.zenkit.clock.domain.time

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class WorldClockTest {
    @Test
    fun `new york dst changes offset`() {
        val before = Instant.parse("2025-03-09T06:59:59Z").toEpochMilli()
        val after = Instant.parse("2025-03-09T07:00:01Z").toEpochMilli()

        assertEquals(-300, WorldClock.offsetMinutesAt(before, "America/New_York"))
        assertEquals(-240, WorldClock.offsetMinutesAt(after, "America/New_York"))
    }

    @Test
    fun `sydney dst changes offset`() {
        val before = Instant.parse("2025-04-05T15:59:59Z").toEpochMilli()
        val after = Instant.parse("2025-04-05T16:00:01Z").toEpochMilli()

        assertEquals(660, WorldClock.offsetMinutesAt(before, "Australia/Sydney"))
        assertEquals(600, WorldClock.offsetMinutesAt(after, "Australia/Sydney"))
    }

    @Test
    fun `relative offset uses IANA zones`() {
        val instant = Instant.parse("2026-11-23T06:00:00Z").toEpochMilli()

        assertEquals(-960, WorldClock.offsetMinutesBetween("Asia/Shanghai", "America/Los_Angeles", instant))
    }
}
