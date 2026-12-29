package com.zenkit.clock.domain.time

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HolidayDataFormatEdgeCaseTest {
    private fun d(text: String): LocalDate = LocalDate.parse(text)

    @Test
    fun `parse accepts CRLF tabs BOM and case insensitive aliases`() {
        val raw = "\uFEFF2028-01-01\tOFF\r\n2028-01-02 Holiday\r\n2028-01-03\tMAKEUP\r\n2028-01-04 Work\r\n2028-01-05 休\r\n2028-01-06 班\r\n"
        val calendar = assertNotNull(HolidayDataFormat.parse(raw))
        assertTrue(calendar.isHoliday(d("2028-01-01")))
        assertTrue(calendar.isHoliday(d("2028-01-02")))
        assertTrue(calendar.isHoliday(d("2028-01-05")))
        assertTrue(calendar.isMakeupWorkday(d("2028-01-03")))
        assertTrue(calendar.isMakeupWorkday(d("2028-01-04")))
        assertTrue(calendar.isMakeupWorkday(d("2028-01-06")))
        assertEquals(3, calendar.offDayCount)
        assertEquals(3, calendar.makeupWorkdayCount)
    }

    @Test
    fun `parse accepts the year boundaries and rejects dates outside them`() {
        val earliest = assertNotNull(HolidayDataFormat.parse("2000-01-01 休"))
        assertEquals(2000..2000, earliest.yearRange)
        val latest = assertNotNull(HolidayDataFormat.parse("2100-12-31 班"))
        assertEquals(2100..2100, latest.yearRange)
        assertNull(HolidayDataFormat.parse("1999-12-31 休"))
        assertNull(HolidayDataFormat.parse("2101-01-01 休"))
    }

    @Test
    fun `parse rejects other date formats and one column lines`() {
        assertNull(HolidayDataFormat.parse("2028/01/01 休"))
        assertNull(HolidayDataFormat.parse("2028-1-1 休"))
        assertNull(HolidayDataFormat.parse("2028-01-01T00:00 休"))
        assertNull(HolidayDataFormat.parse("休 2028-01-01"))
        assertNull(HolidayDataFormat.parse("2028-01-01 休\nstill-broken"))
    }

    @Test
    fun `parse rejects lines with extra columns instead of dropping trailing tokens`() {
        assertNull(HolidayDataFormat.parse("2028-01-01 休 班"))
        assertNull(HolidayDataFormat.parse("2028-01-01 班 extra"))
        assertNull(HolidayDataFormat.parse("2028-01-01 休 # holiday"))
        assertNull(HolidayDataFormat.parse("2028-01-01 休\n2028-01-02 班 多余"))
        val calendar = assertNotNull(HolidayDataFormat.parse("2028-01-01 休\n2028-01-02 班\n"))
        assertEquals(1, calendar.offDayCount)
        assertEquals(1, calendar.makeupWorkdayCount)
    }

    @Test
    fun `duplicate lines collapse into a single entry`() {
        val calendar = assertNotNull(HolidayDataFormat.parse("2028-01-01 休\n2028-01-01 off\n2028-01-02 班\n2028-01-02 work\n"))
        assertEquals(1, calendar.offDayCount)
        assertEquals(1, calendar.makeupWorkdayCount)
        assertEquals(2028..2028, calendar.yearRange)
    }

    @Test
    fun `character limit is inclusive and one extra character is rejected`() {
        val firstLine = "2028-01-01 休\n"
        val exact = firstLine + "#" + "a".repeat(HolidayDataFormat.MAX_CHARS - firstLine.length - 1)
        assertEquals(HolidayDataFormat.MAX_CHARS, exact.length)
        assertNotNull(HolidayDataFormat.parse(exact))
        assertNull(HolidayDataFormat.parse(exact + "a"))
    }

    @Test
    fun `entry limit is inclusive`() {
        val limit = (0 until HolidayDataFormat.MAX_ENTRIES)
            .joinToString("\n") { LocalDate.of(2028, 1, 1).plusDays(it.toLong()).toString() + " 休" }
        val calendar = assertNotNull(HolidayDataFormat.parse(limit))
        assertEquals(HolidayDataFormat.MAX_ENTRIES, calendar.offDayCount)
    }

    @Test
    fun `display name handles windows paths multiple dots and trailing directories`() {
        assertEquals("节假日", HolidayDataFormat.displayNameFrom("C:\\Users\\a\\节假日.txt"))
        assertEquals("a.b", HolidayDataFormat.displayNameFrom("a.b.txt"))
        assertEquals("spaced", HolidayDataFormat.displayNameFrom("  spaced.txt  "))
        assertEquals("自定义节假日", HolidayDataFormat.displayNameFrom("dir/"))
        assertEquals("自定义节假日", HolidayDataFormat.displayNameFrom(""))
        assertEquals("..", HolidayDataFormat.displayNameFrom("..."))
    }

    @Test
    fun `calendar metadata summarises empty custom and default data`() {
        assertNull(HolidayCalendar.EMPTY.yearRange)
        assertEquals(0, HolidayCalendar.EMPTY.offDayCount)
        assertEquals(0, HolidayCalendar.EMPTY.makeupWorkdayCount)

        val emptyInfo = HolidayDataInfo.from(HolidayCalendar.EMPTY, null)
        assertFalse(emptyInfo.isCustom)
        assertNull(emptyInfo.customName)
        assertEquals(ChinaHolidays.years.first, emptyInfo.startYear)
        assertEquals(ChinaHolidays.years.last, emptyInfo.endYear)

        val custom = HolidayCalendar(setOf(d("2028-01-01")), setOf(d("2027-12-31")))
        val customInfo = HolidayDataInfo.from(custom, "2028年节假日")
        assertTrue(customInfo.isCustom)
        assertEquals("2028年节假日", customInfo.customName)
        assertEquals(1, customInfo.offDayCount)
        assertEquals(1, customInfo.makeupWorkdayCount)
        assertEquals(2027, customInfo.startYear)
        assertEquals(2028, customInfo.endYear)
    }

    @Test
    fun `custom calendar overrides builtin and can be restored`() {
        val custom = HolidayCalendar(setOf(d("2028-01-01")), emptySet())
        try {
            ChinaHolidays.setCustomCalendar(custom)
            assertTrue(ChinaHolidays.isHoliday(d("2028-01-01")))
            assertFalse(ChinaHolidays.isHoliday(d("2026-10-01")))
            assertTrue(ChinaHolidays.builtin.isHoliday(d("2026-10-01")))
            assertFalse(ChinaHolidays.builtin.isHoliday(d("2028-01-01")))
        } finally {
            ChinaHolidays.setCustomCalendar(null)
        }
        assertFalse(ChinaHolidays.isHoliday(d("2028-01-01")))
        assertTrue(ChinaHolidays.isHoliday(d("2026-10-01")))
    }
}
