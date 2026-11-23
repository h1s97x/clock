package com.zenkit.clock.domain.time

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

data class LocalTimeSnapshot(
    val hour: Int,
    val minute: Int,
    val second: Int,
    val dayOfWeek: Int,
)

object WorldClock {
    private fun zonedDateTime(epochMillis: Long, zoneId: String): ZonedDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.of(zoneId))

    fun snapshotAt(epochMillis: Long, zoneId: String): LocalTimeSnapshot {
        val value = zonedDateTime(epochMillis, zoneId)
        return LocalTimeSnapshot(
            hour = value.hour,
            minute = value.minute,
            second = value.second,
            dayOfWeek = value.dayOfWeek.value,
        )
    }

    fun offsetMinutesAt(epochMillis: Long, zoneId: String): Int =
        zonedDateTime(epochMillis, zoneId).offset.totalSeconds / 60

    fun offsetMinutesBetween(baseZoneId: String, targetZoneId: String, epochMillis: Long): Int =
        offsetMinutesAt(epochMillis, targetZoneId) - offsetMinutesAt(epochMillis, baseZoneId)
}
