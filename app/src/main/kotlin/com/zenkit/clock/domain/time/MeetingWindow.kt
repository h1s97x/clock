package com.zenkit.clock.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One hourly slot of the base-zone day, evaluated in the target zone (DST/cross-day aware). */
data class MeetingSlot(
    val baseHour: Int,
    val targetHour: Int,
    val targetDayOffset: Int,
    val baseWorking: Boolean,
    val targetWorking: Boolean,
) {
    val overlapping: Boolean get() = baseWorking && targetWorking
}

/** Pure work-hour overlap calculator for cross-time-zone meeting planning. */
object MeetingWindow {
    const val START_HOUR = 9
    const val END_HOUR = 18

    /** Base-zone slots of [date] with the target zone's local hour/day and working flags. */
    fun slots(
        baseZoneId: String,
        targetZoneId: String,
        date: LocalDate,
        startHour: Int = START_HOUR,
        endHour: Int = END_HOUR,
    ): List<MeetingSlot> {
        val base = ZoneId.of(baseZoneId)
        val target = ZoneId.of(targetZoneId)
        return (0..23).map { hour ->
            val local = date.atTime(hour, 0).atZone(base)
            val targetTime = local.toInstant().atZone(target)
            MeetingSlot(
                baseHour = hour,
                targetHour = targetTime.hour,
                targetDayOffset = targetTime.toLocalDate().toEpochDay().compareTo(date.toEpochDay()),
                baseWorking = inWindow(hour, startHour, endHour),
                targetWorking = inWindow(targetTime.hour, startHour, endHour),
            )
        }
    }

    /** Base-zone hours where both sides fall inside their local working windows. */
    fun overlappingHours(
        baseZoneId: String,
        targetZoneId: String,
        date: LocalDate,
        startHour: Int = START_HOUR,
        endHour: Int = END_HOUR,
    ): List<Int> = slots(baseZoneId, targetZoneId, date, startHour, endHour)
        .filter { it.overlapping }
        .map { it.baseHour }

    /** Collapses overlapping base hours into inclusive consecutive ranges (e.g. 9..12). */
    fun overlappingRanges(
        baseZoneId: String,
        targetZoneId: String,
        date: LocalDate,
        startHour: Int = START_HOUR,
        endHour: Int = END_HOUR,
    ): List<IntRange> {
        val result = ArrayList<IntRange>()
        var runStart: Int? = null
        var previous: Int? = null
        for (hour in overlappingHours(baseZoneId, targetZoneId, date, startHour, endHour)) {
            if (runStart == null) {
                runStart = hour
            } else if (previous != null && hour != previous + 1) {
                result += runStart..previous
                runStart = hour
            }
            previous = hour
        }
        if (runStart != null && previous != null) result += runStart..previous
        return result
    }

    /** Local hour of [targetZoneId] at a given instant, exposed for UI tooltips/tests. */
    fun hourAt(epochMillis: Long, zoneId: String): Int =
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.of(zoneId)).hour

    private fun inWindow(hour: Int, startHour: Int, endHour: Int): Boolean =
        if (startHour <= endHour) hour in startHour until endHour else hour >= startHour || hour < endHour
}
