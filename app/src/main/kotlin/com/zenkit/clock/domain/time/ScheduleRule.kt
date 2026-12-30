package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** How an alarm decides which calendar dates it rings on. */
enum class SchedulePattern(val key: String) {
    /** Legacy weekday mask in [Alarm.repeatDays]; an empty mask means a one-shot alarm. */
    WEEKLY("weekly"),

    /** 大小周: alternating two weekly masks anchored on a Monday. */
    ALTERNATING_WEEK("alternating_week"),

    /** 做 N 休 M 轮班: repeating cycle of [cycleLengthDays] days whose first [cycleWorkDays] days ring. */
    CYCLE("cycle"),
    ;

    companion object {
        fun fromKey(key: String?): SchedulePattern =
            entries.firstOrNull { it.key == key } ?: WEEKLY
    }
}

/**
 * Serializable schedule rule supporting Chinese shift patterns (大小周, 做二休二 / 三班倒 rolling
 * cycles) and single-day overrides. The default value keeps the legacy weekday behaviour.
 */
data class ScheduleRule(
    val pattern: SchedulePattern = SchedulePattern.WEEKLY,
    /** For ALT: Monday of the week treated as the first week. For CYCLE: first day of the cycle. */
    val anchorEpochDay: Long = DEFAULT_ANCHOR_EPOCH_DAY,
    val weekADays: Set<DayOfWeek> = Alarms.WORKDAYS,
    val weekBDays: Set<DayOfWeek> = Alarms.WORKDAYS + DayOfWeek.SATURDAY,
    val cycleLengthDays: Int = 4,
    val cycleWorkDays: Int = 2,
    /** Explicit single-day overrides: `true` forces a ring, `false` skips the day. */
    val overrides: Map<LocalDate, Boolean> = emptyMap(),
) {
    /** Monday of the week containing [anchorEpochDay] (alternating week pattern). */
    val anchorMondayEpochDay: Long
        get() = LocalDate.ofEpochDay(anchorEpochDay)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .toEpochDay()

    fun normalized(): ScheduleRule {
        val length = cycleLengthDays.coerceIn(MIN_CYCLE_DAYS, MAX_CYCLE_DAYS)
        val work = cycleWorkDays.coerceIn(1, length)
        val cleaned = overrides.entries
            .sortedBy { it.key }
            .takeLast(MAX_OVERRIDES)
            .associate { it.key to it.value }
        return copy(
            anchorEpochDay = if (pattern == SchedulePattern.ALTERNATING_WEEK) anchorMondayEpochDay else anchorEpochDay,
            weekADays = if (weekADays.isEmpty()) Alarms.WORKDAYS else weekADays,
            weekBDays = if (weekBDays.isEmpty()) Alarms.WORKDAYS + DayOfWeek.SATURDAY else weekBDays,
            cycleLengthDays = length,
            cycleWorkDays = work,
            overrides = cleaned,
        )
    }

    /** Whether the alternating-week or cycle rule selects [date] before holiday/override adjustments. */
    fun matchesDate(date: LocalDate): Boolean = when (pattern) {
        SchedulePattern.WEEKLY -> false
        SchedulePattern.ALTERNATING_WEEK -> date.dayOfWeek in daysForWeek(date)
        SchedulePattern.CYCLE -> cycleOffset(date) < cycleWorkDays.coerceIn(1, cycleLengthDays.coerceAtLeast(1))
    }

    /** Days selected in the alternating week containing [date]. */
    fun daysForWeek(date: LocalDate): Set<DayOfWeek> {
        val anchorMonday = anchorMondayEpochDay
        val dateMonday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toEpochDay()
        val weeks = Math.floorDiv(dateMonday - anchorMonday, 7L)
        return if (Math.floorMod(weeks, 2L) == 0L) weekADays else weekBDays
    }

    /** Zero-based day index inside the repeating cycle for [date]. */
    fun cycleOffset(date: LocalDate): Int {
        val length = cycleLengthDays.coerceIn(MIN_CYCLE_DAYS, MAX_CYCLE_DAYS)
        val offset = Math.floorMod(date.toEpochDay() - anchorEpochDay, length.toLong()).toInt()
        return offset
    }

    fun withOverride(date: LocalDate, ring: Boolean): ScheduleRule =
        copy(overrides = overrides + (date to ring)).normalized()

    fun withoutOverride(date: LocalDate): ScheduleRule =
        copy(overrides = overrides - date).normalized()

    /** Compact, separator-safe encoding stored inside alarm v3 records. */
    fun encode(): String = listOf(
        pattern.key,
        anchorEpochDay.toString(),
        dayMask(weekADays).toString(),
        dayMask(weekBDays).toString(),
        cycleLengthDays.coerceIn(MIN_CYCLE_DAYS, MAX_CYCLE_DAYS).toString(),
        cycleWorkDays.coerceIn(1, cycleLengthDays.coerceIn(MIN_CYCLE_DAYS, MAX_CYCLE_DAYS)).toString(),
        overrides.entries
            .sortedBy { it.key }
            .takeLast(MAX_OVERRIDES)
            .joinToString(",") { (date, ring) -> "${date.toEpochDay()}=${if (ring) 1 else 0}" },
    ).joinToString(";")

    companion object {
        const val MIN_CYCLE_DAYS = 2
        const val MAX_CYCLE_DAYS = 31
        const val MAX_OVERRIDES = 64

        /** 2024-01-01, a Monday. */
        val DEFAULT_ANCHOR_EPOCH_DAY: Long = LocalDate.of(2024, 1, 1).toEpochDay()

        fun decode(raw: String?): ScheduleRule {
            if (raw.isNullOrBlank()) return ScheduleRule()
            return runCatching {
                val parts = raw.split(";")
                if (parts.size < 6) return ScheduleRule()
                val pattern = SchedulePattern.fromKey(parts[0])
                val anchor = parts[1].toLongOrNull() ?: DEFAULT_ANCHOR_EPOCH_DAY
                val weekA = daysFromMask(parts[2].toIntOrNull() ?: 0)
                val weekB = daysFromMask(parts[3].toIntOrNull() ?: 0)
                val length = parts[4].toIntOrNull() ?: 4
                val work = parts[5].toIntOrNull() ?: 2
                val overrides = buildMap<LocalDate, Boolean> {
                    parts.getOrNull(6).orEmpty().split(",").forEach { entry ->
                        val pieces = entry.split("=")
                        if (pieces.size == 2) {
                            val epochDay = pieces[0].toLongOrNull()
                            if (epochDay != null && (pieces[1] == "0" || pieces[1] == "1")) {
                                put(LocalDate.ofEpochDay(epochDay), pieces[1] == "1")
                            }
                        }
                    }
                }
                ScheduleRule(
                    pattern = pattern,
                    anchorEpochDay = anchor,
                    weekADays = weekA,
                    weekBDays = weekB,
                    cycleLengthDays = length,
                    cycleWorkDays = work,
                    overrides = overrides,
                ).normalized()
            }.getOrDefault(ScheduleRule())
        }

        private fun dayMask(days: Set<DayOfWeek>): Int =
            days.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

        private fun daysFromMask(mask: Int): Set<DayOfWeek> =
            (1..7).filter { day -> mask and (1 shl (day - 1)) != 0 }
                .map { DayOfWeek.of(it) }
                .toSet()
    }
}
