package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class DurationParts(
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
)

/**
 * Pure time formatting helpers shared by the clock, stopwatch and timer screens.
 * All patterns are localized for Simplified Chinese.
 */
object TimeFormat {
    private val HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    private val HOUR_MINUTE_SECOND = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
    private val CHINESE_DATE = DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.SIMPLIFIED_CHINESE)
    private val SHORT_DATE = DateTimeFormatter.ofPattern("M月d日", Locale.SIMPLIFIED_CHINESE)

    fun formatHourMinute(epochMillis: Long, zoneId: String): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.of(zoneId)).format(HOUR_MINUTE)

    fun formatHourMinuteSecond(epochMillis: Long, zoneId: String): String =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.of(zoneId)).format(HOUR_MINUTE_SECOND)

    fun formatChineseDate(date: LocalDate): String = date.format(CHINESE_DATE)

    fun formatShortDate(date: LocalDate): String = date.format(SHORT_DATE)

    fun formatSeconds(epochMillis: Long, zoneId: String): String =
        String.format(Locale.ROOT, "%02d", Instant.ofEpochMilli(epochMillis).atZone(ZoneId.of(zoneId)).second)

    fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun formatTwoDigits(value: Int): String = String.format(Locale.ROOT, "%02d", value)

    fun weekdayShort(dayOfWeek: DayOfWeek): String =
        dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.SIMPLIFIED_CHINESE)

    fun weekdayFull(dayOfWeek: DayOfWeek): String =
        dayOfWeek.getDisplayName(TextStyle.FULL, Locale.SIMPLIFIED_CHINESE)

    /** Stopwatch display: mm:ss.cc, or h:mm:ss.cc once an hour has passed. */
    fun formatStopwatch(millis: Long): String {
        val total = millis.coerceAtLeast(0)
        val centis = (total / 10) % 100
        val totalSeconds = total / 1000
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d.%02d", hours, minutes, seconds, centis)
        } else {
            String.format(Locale.ROOT, "%02d:%02d.%02d", minutes, seconds, centis)
        }
    }

    /** Countdown display, rounded up to whole seconds: mm:ss, or h:mm:ss from one hour. */
    fun formatCountdown(millis: Long): String {
        val total = millis.coerceAtLeast(0)
        // Avoid `total + 999` wrapping negative for values near Long.MAX_VALUE.
        val totalSeconds = if (total == 0L) 0L else (total - 1L) / 1000L + 1L
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return if (hours > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }

    /** Fixed HH:mm:ss clock used by the timer picker preview. */
    fun formatDurationClock(millis: Long): String {
        val totalSeconds = millis.coerceAtLeast(0) / 1000
        val seconds = totalSeconds % 60
        val minutes = (totalSeconds / 60) % 60
        val hours = totalSeconds / 3600
        return String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun splitDuration(millis: Long): DurationParts {
        val totalSeconds = millis.coerceAtLeast(0) / 1000
        return DurationParts(
            hours = (totalSeconds / 3600).coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            minutes = ((totalSeconds / 60) % 60).toInt(),
            seconds = (totalSeconds % 60).toInt(),
        )
    }

    fun splitDurationMinutes(totalMinutes: Int): DurationParts {
        val minutes = totalMinutes.coerceAtLeast(0)
        return DurationParts(hours = minutes / 60, minutes = minutes % 60, seconds = 0)
    }

    /**
     * Human readable distance until the next alarm, rounded up to whole minutes:
     * 「1 天 2 小时」「3 小时 20 分钟」「12 分钟」「不到 1 分钟」.
     */
    fun formatDistanceToAlarm(millis: Long): String {
        val totalMillis = millis.coerceAtLeast(0)
        // Round up without `totalMillis + 59_999` wrapping negative near Long.MAX_VALUE.
        val totalMinutes = if (totalMillis == 0L) 0L else (totalMillis - 1L) / 60_000L + 1L
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val minutes = totalMinutes % 60
        return when {
            days > 0 -> "$days 天 $hours 小时"
            hours > 0 -> "$hours 小时 $minutes 分钟"
            minutes > 0 -> "$minutes 分钟"
            else -> "不到 1 分钟"
        }
    }

    /** Short zone caption for the world clock header, e.g. 「中国标准时间」. */
    fun zoneDisplayTitle(zoneId: String): String = when (zoneId) {
        "Asia/Shanghai", "Asia/Chongqing" -> "中国标准时间"
        "Asia/Hong_Kong" -> "香港时间"
        "Asia/Macau" -> "澳门时间"
        "Asia/Taipei" -> "台北时间"
        "Asia/Tokyo" -> "日本标准时间"
        "Asia/Seoul" -> "韩国标准时间"
        "Asia/Singapore" -> "新加坡时间"
        "Asia/Bangkok" -> "中南半岛时间"
        "Asia/Kolkata" -> "印度标准时间"
        "Asia/Dubai" -> "海湾标准时间"
        "Europe/London" -> "格林尼治标准时间"
        "Europe/Paris" -> "中欧时间"
        "Europe/Berlin" -> "中欧时间"
        "Europe/Moscow" -> "莫斯科时间"
        "America/New_York" -> "美国东部时间"
        "America/Chicago" -> "美国中部时间"
        "America/Denver" -> "美国山地时间"
        "America/Los_Angeles" -> "美国太平洋时间"
        "America/Sao_Paulo" -> "巴西利亚时间"
        "Australia/Sydney" -> "澳大利亚东部时间"
        "Pacific/Auckland" -> "新西兰时间"
        else -> com.zenkit.clock.worldclock.CityCatalog.displayName(zoneId)
    }
}
