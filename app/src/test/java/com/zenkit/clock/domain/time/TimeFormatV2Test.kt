package com.zenkit.clock.domain.time

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class TimeFormatV2Test {
    @Test
    fun `distance to alarm rounds up to whole minutes`() {
        assertEquals("不到 1 分钟", TimeFormat.formatDistanceToAlarm(0))
        assertEquals("不到 1 分钟", TimeFormat.formatDistanceToAlarm(-5_000))
        assertEquals("1 分钟", TimeFormat.formatDistanceToAlarm(1))
        assertEquals("1 分钟", TimeFormat.formatDistanceToAlarm(30_000))
        assertEquals("1 分钟", TimeFormat.formatDistanceToAlarm(60_000))
        assertEquals("2 分钟", TimeFormat.formatDistanceToAlarm(60_001))
        assertEquals("12 分钟", TimeFormat.formatDistanceToAlarm(12 * 60_000L))
    }

    @Test
    fun `distance to alarm shows hours and days`() {
        assertEquals("3 小时 0 分钟", TimeFormat.formatDistanceToAlarm(3 * 3_600_000L))
        assertEquals("3 小时 20 分钟", TimeFormat.formatDistanceToAlarm(3 * 3_600_000L + 20 * 60_000L))
        assertEquals("23 小时 59 分钟", TimeFormat.formatDistanceToAlarm(24 * 3_600_000L - 60_000L))
        assertEquals("1 天 0 小时", TimeFormat.formatDistanceToAlarm(24 * 3_600_000L))
        assertEquals("1 天 2 小时", TimeFormat.formatDistanceToAlarm(26 * 3_600_000L))
        // 25h30m rounds up to 25h30m but only whole hours are shown for multi-day distances.
        assertEquals("1 天 1 小时", TimeFormat.formatDistanceToAlarm(25 * 3_600_000L + 30 * 60_000L))
    }

    @Test
    fun `zone display titles use familiar Chinese names`() {
        assertEquals("中国标准时间", TimeFormat.zoneDisplayTitle("Asia/Shanghai"))
        assertEquals("中国标准时间", TimeFormat.zoneDisplayTitle("Asia/Chongqing"))
        assertEquals("日本标准时间", TimeFormat.zoneDisplayTitle("Asia/Tokyo"))
        assertEquals("美国东部时间", TimeFormat.zoneDisplayTitle("America/New_York"))
        assertEquals("格林尼治标准时间", TimeFormat.zoneDisplayTitle("Europe/London"))
        assertEquals("澳大利亚东部时间", TimeFormat.zoneDisplayTitle("Australia/Sydney"))
        // Unknown zones fall back to the city segment of the id.
        assertEquals("Phobos", TimeFormat.zoneDisplayTitle("Mars/Phobos"))
        assertEquals("New York Extra", TimeFormat.zoneDisplayTitle("America/New_York_Extra"))
    }

    @Test
    fun `short date and weekday are localized`() {
        assertEquals("12月28日", TimeFormat.formatShortDate(LocalDate.of(2026, 12, 28)))
        assertEquals("周一", TimeFormat.weekdayShort(java.time.DayOfWeek.MONDAY))
        assertEquals("周日", TimeFormat.weekdayShort(java.time.DayOfWeek.SUNDAY))
    }
}
