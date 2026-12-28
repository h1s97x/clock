package com.zenkit.clock.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.TimeFormat
import java.time.ZoneId
import java.time.ZoneOffset

/** Chinese duration label for a duration in minutes, e.g. "1 小时 30 分钟". */
@Composable
fun durationMinutesText(totalMinutes: Int): String {
    val parts = TimeFormat.splitDurationMinutes(totalMinutes)
    return durationPartsText(parts.hours, parts.minutes, parts.seconds)
}

/** Chinese duration label for a countdown duration in milliseconds. */
@Composable
fun durationMillisText(durationMillis: Long): String {
    val parts = TimeFormat.splitDuration(durationMillis)
    return durationPartsText(parts.hours, parts.minutes, parts.seconds)
}

@Composable
private fun durationPartsText(hours: Int, minutes: Int, seconds: Int): String = when {
    hours > 0 && minutes > 0 -> stringResource(R.string.duration_hours_minutes, hours, minutes)
    hours > 0 -> stringResource(R.string.duration_hours, hours)
    minutes > 0 && seconds > 0 -> stringResource(R.string.duration_minutes_seconds, minutes, seconds)
    minutes > 0 -> stringResource(R.string.duration_minutes, minutes)
    else -> stringResource(R.string.duration_seconds, seconds.coerceAtLeast(1))
}

/** Relative offset description between a target zone and the local zone. */
@Composable
fun offsetMinutesText(offsetMinutes: Int): String {
    if (offsetMinutes == 0) return stringResource(R.string.world_same_as_local)
    val absolute = kotlin.math.abs(offsetMinutes)
    val amount = durationMinutesText(absolute)
    return if (offsetMinutes > 0) {
        stringResource(R.string.world_faster, amount)
    } else {
        stringResource(R.string.world_slower, amount)
    }
}

/** "UTC+08:00" style zone offset label. */
fun utcOffsetLabel(offset: ZoneOffset): String =
    if (offset.totalSeconds == 0) "UTC" else "UTC${offset.id}"

fun zoneOffsetLabel(zoneId: String): String =
    utcOffsetLabel(ZoneId.of(zoneId).rules.getOffset(java.time.Instant.now()))
