package com.zenkit.clock.domain.time

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HolidaysTest {
    private fun d(text: String): LocalDate = LocalDate.parse(text)

    @Test
    fun `holiday data covers 2024 through 2027`() {
        assertEquals(2024, ChinaHolidays.years.first)
        assertEquals(2027, ChinaHolidays.years.last)
    }

    @Test
    fun `statutory holidays are recognised across all four years`() {
        val calendar = ChinaHolidays.calendar
        // 2024 国庆 / 春节
        assertTrue(calendar.isHoliday(d("2024-10-01")))
        assertTrue(calendar.isHoliday(d("2024-10-07")))
        assertTrue(calendar.isHoliday(d("2024-02-10")))
        // 2025 春节首日 / 国庆中秋
        assertTrue(calendar.isHoliday(d("2025-01-28")))
        assertTrue(calendar.isHoliday(d("2025-10-08")))
        // 2026 国庆整段 / 春节整段 / 中秋
        for (day in 1..7) {
            assertTrue(calendar.isHoliday(d("2026-10-0$day")), "2026-10-0$day should be a holiday")
        }
        assertTrue(calendar.isHoliday(d("2026-02-15")))
        assertTrue(calendar.isHoliday(d("2026-02-23")))
        assertTrue(calendar.isHoliday(d("2026-09-25")))
        // 2027 元旦 / 春节 / 端午 / 中秋
        assertTrue(calendar.isHoliday(d("2027-01-01")))
        assertTrue(calendar.isHoliday(d("2027-02-05")))
        assertTrue(calendar.isHoliday(d("2027-06-09")))
        assertTrue(calendar.isHoliday(d("2027-09-15")))
    }

    @Test
    fun `makeup workdays are recognised across all four years`() {
        val calendar = ChinaHolidays.calendar
        val makeupDays = listOf(
            "2024-02-04", "2024-02-18", "2024-04-07", "2024-04-28", "2024-05-11", "2024-09-14", "2024-09-29", "2024-10-12",
            "2025-01-26", "2025-02-08", "2025-04-27", "2025-09-28", "2025-10-11",
            "2026-01-04", "2026-02-14", "2026-02-28", "2026-05-09", "2026-09-20", "2026-10-10",
            "2027-01-31", "2027-02-14", "2027-05-08", "2027-09-26", "2027-10-09",
        )
        makeupDays.forEach { date ->
            val parsed = d(date)
            assertTrue(calendar.isMakeupWorkday(parsed), "$date should be a makeup workday")
            assertFalse(calendar.isHoliday(parsed), "$date must not be a holiday")
            assertTrue(calendar.isOfficialWorkday(parsed), "$date counts as a working day")
        }
    }

    @Test
    fun `ordinary weekdays and weekends are classified correctly`() {
        val calendar = ChinaHolidays.calendar
        // Monday, no holiday nearby
        assertTrue(calendar.isOfficialWorkday(d("2026-12-28")))
        assertFalse(calendar.isHoliday(d("2026-12-28")))
        assertFalse(calendar.isMakeupWorkday(d("2026-12-28")))
        // Regular Saturday / Sunday
        assertFalse(calendar.isOfficialWorkday(d("2026-12-26")))
        assertFalse(calendar.isOfficialWorkday(d("2026-12-27")))
        assertFalse(calendar.isHoliday(d("2026-12-26")))
        // Weekday inside the National Day break is not a working day
        assertFalse(calendar.isOfficialWorkday(d("2026-10-01")))
        assertFalse(calendar.isOfficialWorkday(d("2026-10-02")))
        // 2026-10-10 is a Saturday makeup workday
        assertTrue(calendar.isOfficialWorkday(d("2026-10-10")))
    }

    @Test
    fun `empty calendar falls back to plain weekday rules`() {
        val empty = HolidayCalendar.EMPTY
        assertFalse(empty.isHoliday(d("2026-10-01")))
        assertFalse(empty.isMakeupWorkday(d("2026-10-10")))
        assertTrue(empty.isOfficialWorkday(d("2026-10-01"))) // Thursday
        assertFalse(empty.isOfficialWorkday(d("2026-10-10"))) // Saturday
    }
}
