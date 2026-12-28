package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimeFormatTest {
    @Test
    fun `stopwatch shows centiseconds and grows to hours`() {
        assertEquals("00:00.00", TimeFormat.formatStopwatch(0))
        assertEquals("00:01.20", TimeFormat.formatStopwatch(1_200))
        assertEquals("59:59.99", TimeFormat.formatStopwatch(3_599_990))
        assertEquals("1:00:00.00", TimeFormat.formatStopwatch(3_600_000))
        assertEquals("00:00.00", TimeFormat.formatStopwatch(-5_000))
    }

    @Test
    fun `countdown rounds remaining time up to whole seconds`() {
        assertEquals("00:00", TimeFormat.formatCountdown(0))
        assertEquals("00:01", TimeFormat.formatCountdown(1))
        assertEquals("00:01", TimeFormat.formatCountdown(1_000))
        assertEquals("00:02", TimeFormat.formatCountdown(1_001))
        assertEquals("00:10", TimeFormat.formatCountdown(9_500))
        assertEquals("59:59", TimeFormat.formatCountdown(3_599_000))
        assertEquals("1:00:00", TimeFormat.formatCountdown(3_600_000))
        assertEquals("10:00:00", TimeFormat.formatCountdown(36_000_000))
    }

    @Test
    fun `duration clock always includes hours`() {
        assertEquals("00:05:00", TimeFormat.formatDurationClock(300_000))
        assertEquals("01:30:05", TimeFormat.formatDurationClock(5_405_000))
    }

    @Test
    fun `splits duration into hms parts`() {
        assertEquals(DurationParts(1, 2, 3), TimeFormat.splitDuration(3_723_000))
        assertEquals(DurationParts(0, 1, 30), TimeFormat.splitDuration(90_000))
        assertEquals(DurationParts(2, 30, 0), TimeFormat.splitDurationMinutes(150))
    }

    @Test
    fun `chinese date and weekday formatting`() {
        val date = LocalDate.of(2026, 12, 28)
        val text = TimeFormat.formatChineseDate(date)
        assertTrue(text.startsWith("2026年12月28日"), text)
        assertTrue(text.contains("星期一"), text)
        assertEquals("12月28日", TimeFormat.formatShortDate(date))
        assertTrue(TimeFormat.weekdayShort(DayOfWeek.MONDAY).contains("一"))
        assertTrue(TimeFormat.weekdayFull(DayOfWeek.SUNDAY).contains("日"))
    }

    @Test
    fun `formats time in a given zone`() {
        val epoch = java.time.Instant.parse("2026-12-28T07:05:09Z").toEpochMilli()
        assertEquals("15:05", TimeFormat.formatHourMinute(epoch, "Asia/Shanghai"))
        assertEquals("15:05:09", TimeFormat.formatHourMinuteSecond(epoch, "Asia/Shanghai"))
        assertEquals("09", TimeFormat.formatSeconds(epoch, "Asia/Shanghai"))
        assertEquals("02:05", TimeFormat.formatHourMinute(epoch, "America/New_York"))
    }

    @Test
    fun `formats wall time and zero padding`() {
        assertEquals("07:05", TimeFormat.formatTime(7, 5))
        assertEquals("23:59", TimeFormat.formatTime(25, 70))
        assertEquals("03", TimeFormat.formatTwoDigits(3))
    }
}
