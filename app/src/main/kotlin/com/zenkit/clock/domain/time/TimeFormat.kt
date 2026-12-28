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
        val totalSeconds = if (total == 0L) 0L else (total + 999L) / 1000L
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
            hours = (totalSeconds / 3600).toInt(),
            minutes = ((totalSeconds / 60) % 60).toInt(),
            seconds = (totalSeconds % 60).toInt(),
        )
    }

    fun splitDurationMinutes(totalMinutes: Int): DurationParts {
        val minutes = totalMinutes.coerceAtLeast(0)
        return DurationParts(hours = minutes / 60, minutes = minutes % 60, seconds = 0)
    }
}
