package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimeFormatEdgeCaseTest {
    @Test
    fun `distance to alarm rounds up and switches units at exact boundaries`() {
        assertEquals("不到 1 分钟", TimeFormat.formatDistanceToAlarm(0))
        assertEquals("不到 1 分钟", TimeFormat.formatDistanceToAlarm(-5_000))
        assertEquals("1 分钟", TimeFormat.formatDistanceToAlarm(1))
        assertEquals("1 分钟", TimeFormat.formatDistanceToAlarm(59_999))
        assertEquals("1 分钟", TimeFormat.formatDistanceToAlarm(60_000))
        assertEquals("2 分钟", TimeFormat.formatDistanceToAlarm(60_001))
        assertEquals("1 小时 0 分钟", TimeFormat.formatDistanceToAlarm(3_599_000))
        assertEquals("1 小时 0 分钟", TimeFormat.formatDistanceToAlarm(3_600_000))
        assertEquals("1 小时 1 分钟", TimeFormat.formatDistanceToAlarm(3_660_000))
        assertEquals("1 天 0 小时", TimeFormat.formatDistanceToAlarm(86_400_000))
        assertEquals("1 天 1 小时", TimeFormat.formatDistanceToAlarm(90_000_000))
        assertEquals("1 天 2 小时", TimeFormat.formatDistanceToAlarm(93_780_000))
    }

    @Test
    fun `stopwatch formatting handles minute hour carry and sub second truncation`() {
        assertEquals("00:00.00", TimeFormat.formatStopwatch(9))
        assertEquals("00:00.99", TimeFormat.formatStopwatch(999))
        assertEquals("00:09.99", TimeFormat.formatStopwatch(9_999))
        assertEquals("00:59.99", TimeFormat.formatStopwatch(59_999))
        assertEquals("01:00.00", TimeFormat.formatStopwatch(60_000))
        assertEquals("59:59.99", TimeFormat.formatStopwatch(3_599_999))
        assertEquals("1:00:00.00", TimeFormat.formatStopwatch(3_600_000))
        assertEquals("2:01:01.23", TimeFormat.formatStopwatch(7_261_234))
        assertEquals("00:00.00", TimeFormat.formatStopwatch(Long.MIN_VALUE))
    }

    @Test
    fun `countdown formatting rounds tiny remainders up and clamps negatives`() {
        assertEquals("00:00", TimeFormat.formatCountdown(-1))
        assertEquals("00:00", TimeFormat.formatCountdown(0))
        assertEquals("00:01", TimeFormat.formatCountdown(1))
        assertEquals("01:00", TimeFormat.formatCountdown(59_999))
        assertEquals("01:00", TimeFormat.formatCountdown(60_000))
        assertEquals("01:01", TimeFormat.formatCountdown(60_001))
        assertEquals("1:00:00", TimeFormat.formatCountdown(3_599_999))
        assertEquals("10:00:00", TimeFormat.formatCountdown(36_000_000))
    }

    @Test
    fun `duration clock truncates sub seconds and clamps negatives`() {
        assertEquals("00:00:00", TimeFormat.formatDurationClock(-1_000))
        assertEquals("00:00:00", TimeFormat.formatDurationClock(999))
        assertEquals("00:00:01", TimeFormat.formatDurationClock(1_000))
        assertEquals("10:00:00", TimeFormat.formatDurationClock(36_000_000))
        assertEquals("99:59:59", TimeFormat.formatDurationClock(359_999_000))
    }

    @Test
    fun `splitting durations handles negatives and hour carry`() {
        assertEquals(DurationParts(0, 0, 0), TimeFormat.splitDuration(-1))
        assertEquals(DurationParts(0, 0, 0), TimeFormat.splitDuration(999))
        assertEquals(DurationParts(1, 0, 0), TimeFormat.splitDuration(3_600_999))
        assertEquals(DurationParts(0, 0, 0), TimeFormat.splitDurationMinutes(-5))
        assertEquals(DurationParts(0, 59, 0), TimeFormat.splitDurationMinutes(59))
        assertEquals(DurationParts(1, 0, 0), TimeFormat.splitDurationMinutes(60))
        assertEquals(DurationParts(1, 1, 0), TimeFormat.splitDurationMinutes(61))
    }

    @Test
    fun `huge durations format without overflowing rounding or hour parts`() {
        assertEquals("2562047788015:12:56", TimeFormat.formatCountdown(Long.MAX_VALUE))
        assertEquals("106751991167 天 7 小时", TimeFormat.formatDistanceToAlarm(Long.MAX_VALUE))
        assertEquals(DurationParts(Int.MAX_VALUE, 0, 0), TimeFormat.splitDuration((Int.MAX_VALUE.toLong() + 5) * 3_600_000L))
    }

    @Test
    fun `wall time and zero padding clamp invalid input`() {
        assertEquals("00:00", TimeFormat.formatTime(-1, -1))
        assertEquals("00:00", TimeFormat.formatTime(0, 0))
        assertEquals("23:59", TimeFormat.formatTime(24, 60))
        assertEquals("00", TimeFormat.formatTwoDigits(0))
        assertEquals("100", TimeFormat.formatTwoDigits(100))
    }

    @Test
    fun `zone formatting follows daylight saving and half hour offsets`() {
        val epoch = Instant.parse("2026-12-28T07:05:09Z").toEpochMilli()
        assertEquals("12:35", TimeFormat.formatHourMinute(epoch, "Asia/Kolkata"))
        assertEquals("12:35:09", TimeFormat.formatHourMinuteSecond(epoch, "Asia/Kolkata"))
        assertEquals("00", TimeFormat.formatSeconds(Instant.parse("2026-12-28T07:05:00Z").toEpochMilli(), "Asia/Shanghai"))

        val newYorkSummer = Instant.parse("2026-03-08T12:00:00Z").toEpochMilli()
        val newYorkWinter = Instant.parse("2026-01-15T12:00:00Z").toEpochMilli()
        assertEquals("08:00", TimeFormat.formatHourMinute(newYorkSummer, "America/New_York"))
        assertEquals("07:00", TimeFormat.formatHourMinute(newYorkWinter, "America/New_York"))
    }

    @Test
    fun `weekday names are populated for every day of the week`() {
        DayOfWeek.entries.forEach { day ->
            assertTrue(TimeFormat.weekdayShort(day).isNotBlank(), "short $day")
            val full = TimeFormat.weekdayFull(day)
            assertTrue(full.contains("星期"), "full $day = $full")
        }
    }

    @Test
    fun `zone display title uses curated captions and falls back to catalog names`() {
        assertEquals("中国标准时间", TimeFormat.zoneDisplayTitle("Asia/Shanghai"))
        assertEquals("日本标准时间", TimeFormat.zoneDisplayTitle("Asia/Tokyo"))
        assertEquals("格林尼治标准时间", TimeFormat.zoneDisplayTitle("Europe/London"))
        assertEquals("中国标准时间", TimeFormat.zoneDisplayTitle("Asia/Chongqing"))
        assertEquals("Some City", TimeFormat.zoneDisplayTitle("America/Some_City"))
    }
}
