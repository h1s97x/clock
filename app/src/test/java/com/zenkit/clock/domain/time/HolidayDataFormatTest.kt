package com.zenkit.clock.domain.time

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HolidayDataFormatTest {
    @Test
    fun `parse accepts comments aliases and a leading BOM`() {
        val raw = "\uFEFF# 2028 节假日\n2028-01-01 休\n2028-01-02 休\n2028-01-29 班\n2028-01-30 off\n2028-02-01 work\n\n"
        val calendar = assertNotNull(HolidayDataFormat.parse(raw))

        assertTrue(calendar.isHoliday(LocalDate.parse("2028-01-01")))
        assertTrue(calendar.isHoliday(LocalDate.parse("2028-01-02")))
        assertTrue(calendar.isHoliday(LocalDate.parse("2028-01-30")))
        assertTrue(calendar.isMakeupWorkday(LocalDate.parse("2028-01-29")))
        assertTrue(calendar.isMakeupWorkday(LocalDate.parse("2028-02-01")))
        assertFalse(calendar.isHoliday(LocalDate.parse("2028-01-29")))
        assertEquals(3, calendar.offDayCount)
        assertEquals(2, calendar.makeupWorkdayCount)
        assertEquals(2028..2028, calendar.yearRange)
    }

    @Test
    fun `parse rejects empty malformed conflicting and oversized input`() {
        assertNull(HolidayDataFormat.parse(""))
        assertNull(HolidayDataFormat.parse("# only comments\n\n"))
        assertNull(HolidayDataFormat.parse("2028-01-01"))
        assertNull(HolidayDataFormat.parse("2028-13-01 休"))
        assertNull(HolidayDataFormat.parse("2028-01-01 假"))
        assertNull(HolidayDataFormat.parse("2028-01-01 休\n2028-01-01 班"))
        assertNull(HolidayDataFormat.parse("1999-01-01 休"))
        assertNull(HolidayDataFormat.parse("2101-01-01 休"))
        assertNull(HolidayDataFormat.parse("2028-01-01 休\n".repeat(5000)))

        val tooManyEntries = (0 until HolidayDataFormat.MAX_ENTRIES + 1)
            .joinToString("\n") { LocalDate.of(2028, 1, 1).plusDays(it.toLong()).toString() + " 休" }
        assertNull(HolidayDataFormat.parse(tooManyEntries))
    }

    @Test
    fun `display name strips paths and extensions with a Chinese fallback`() {
        assertEquals("2028年节假日", HolidayDataFormat.displayNameFrom("2028年节假日.txt"))
        assertEquals("holiday 2029", HolidayDataFormat.displayNameFrom("/Download/holiday 2029.txt"))
        assertEquals("无扩展名", HolidayDataFormat.displayNameFrom("无扩展名"))
        assertEquals("自定义节假日", HolidayDataFormat.displayNameFrom(null))
        assertEquals("自定义节假日", HolidayDataFormat.displayNameFrom("   "))
        assertEquals("自定义节假日", HolidayDataFormat.displayNameFrom(".txt"))
        assertEquals(40, HolidayDataFormat.displayNameFrom("a".repeat(60)).length)
    }
}
