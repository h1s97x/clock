package com.zenkit.clock.domain.time

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MeetingWindowTest {
    private fun date(text: String): LocalDate = LocalDate.parse(text)

    @Test
    fun `shanghai and london winter overlap only at 17 local`() {
        val day = date("2026-12-31")
        assertEquals(listOf(17), MeetingWindow.overlappingHours("Asia/Shanghai", "Europe/London", day))
        assertEquals(listOf(17..17), MeetingWindow.overlappingRanges("Asia/Shanghai", "Europe/London", day))
        val slots = MeetingWindow.slots("Asia/Shanghai", "Europe/London", day)
        assertEquals(24, slots.size)
        assertTrue(slots[17].overlapping)
        assertEquals(9, slots[17].targetHour)
        assertFalse(slots[16].targetWorking)
        assertFalse(slots[18].baseWorking)
        // Past midnight in Shanghai maps to the previous London evening.
        assertEquals(-1, slots[2].targetDayOffset)
        assertEquals(18, slots[2].targetHour)
    }

    @Test
    fun `new york and london overlap shrinks after US DST starts in march`() {
        assertEquals(
            listOf(9, 10, 11, 12),
            MeetingWindow.overlappingHours("America/New_York", "Europe/London", date("2026-01-13")),
        )
        assertEquals(
            listOf(9, 10, 11, 12, 13),
            MeetingWindow.overlappingHours("America/New_York", "Europe/London", date("2026-03-10")),
        )
    }

    @Test
    fun `utc and tokyo have no mutual work hour while los angeles to tokyo crosses days`() {
        val day = date("2026-06-15")
        assertEquals(emptyList(), MeetingWindow.overlappingHours("UTC", "Asia/Tokyo", day))
        assertEquals(emptyList(), MeetingWindow.overlappingRanges("UTC", "Asia/Tokyo", day))
        assertEquals(
            listOf(17),
            MeetingWindow.overlappingHours("America/Los_Angeles", "Asia/Tokyo", day),
        )
        assertEquals(9, MeetingWindow.hourAt(0L, "Asia/Tokyo"))
    }

    @Test
    fun `custom windows support overnight ranges and collapse separated runs`() {
        val day = date("2026-12-31")
        assertTrue(MeetingWindow.slots("UTC", "UTC", day, startHour = 22, endHour = 6)[23].baseWorking)
        assertTrue(MeetingWindow.slots("UTC", "UTC", day, startHour = 22, endHour = 6)[2].baseWorking)
        assertFalse(MeetingWindow.slots("UTC", "UTC", day, startHour = 22, endHour = 6)[12].baseWorking)
        val ranges = MeetingWindow.overlappingRanges("Asia/Shanghai", "Europe/London", day)
        assertEquals(1, ranges.size)
        assertEquals(17, ranges.single().first)
        assertEquals(17, ranges.single().last)
    }
}
