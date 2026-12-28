package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.StopwatchState
import java.time.DayOfWeek

/**
 * Pure Kotlin serializer for the small persisted state snapshots.
 * Format: one record per line, fields joined by '|'. Unknown or malformed values degrade gracefully.
 */
object StateCodec {
    private const val FIELD_SEP = "|"
    private const val LIST_SEP = "\n"
    private const val VERSION = "1"

    fun encodeZoneIds(ids: List<String>): String = ids
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(LIST_SEP)

    fun decodeZoneIds(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LIST_SEP)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun encodeStopwatch(state: StopwatchState): String = listOf(
        VERSION,
        state.status.name,
        state.startedAtElapsedMillis?.toString() ?: "",
        state.accumulatedBeforeStartMillis.coerceAtLeast(0).toString(),
        state.lapEndMillis.joinToString(",") { it.coerceAtLeast(0).toString() },
    ).joinToString(FIELD_SEP)

    fun decodeStopwatch(raw: String?): StopwatchState {
        if (raw.isNullOrBlank()) return StopwatchState()
        return runCatching {
            val fields = raw.split(FIELD_SEP)
            if (fields.size < 5 || fields[0] != VERSION) return StopwatchState()
            val status = StopwatchState.Status.valueOf(fields[1])
            val startedAt = fields[2].toLongOrNull()
            val accumulated = fields[3].toLongOrNull()?.coerceAtLeast(0) ?: 0L
            val laps = if (fields[4].isBlank()) {
                emptyList()
            } else {
                fields[4].split(",").mapNotNull { part ->
                    part.toLongOrNull()?.takeIf { it >= 0L }
                }.sorted()
            }
            val state = StopwatchState(
                startedAtElapsedMillis = startedAt,
                accumulatedBeforeStartMillis = accumulated,
                lapEndMillis = laps,
                status = status,
            )
            when (status) {
                StopwatchState.Status.IDLE -> StopwatchState()
                StopwatchState.Status.RUNNING ->
                    if (startedAt == null) state.copy(status = StopwatchState.Status.PAUSED) else state
                StopwatchState.Status.PAUSED -> state.copy(startedAtElapsedMillis = null)
            }
        }.getOrDefault(StopwatchState())
    }

    fun encodeTimers(timers: List<CountdownTimer>): String = timers.joinToString(LIST_SEP) { timer ->
        listOf(
            VERSION,
            timer.id.toString(),
            timer.state.durationMillis.coerceAtLeast(0).toString(),
            timer.state.endAtMillis?.toString() ?: "",
            timer.state.remainingWhenPausedMillis?.toString() ?: "",
            timer.state.status.name,
        ).joinToString(FIELD_SEP)
    }

    fun decodeTimers(raw: String?): List<CountdownTimer> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LIST_SEP).mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            runCatching {
                val fields = line.split(FIELD_SEP)
                if (fields.size < 6 || fields[0] != VERSION) return@mapNotNull null
                val id = fields[1].toLongOrNull() ?: return@mapNotNull null
                val duration = fields[2].toLongOrNull()?.coerceAtLeast(0) ?: return@mapNotNull null
                val endAt = fields[3].toLongOrNull()
                val pausedRemaining = fields[4].toLongOrNull()?.coerceIn(0L, duration)
                val status = CountdownState.Status.valueOf(fields[5])
                val state = CountdownState(
                    durationMillis = duration,
                    endAtMillis = endAt,
                    remainingWhenPausedMillis = pausedRemaining,
                    status = status,
                )
                val normalized = when (status) {
                    CountdownState.Status.IDLE -> CountdownState(durationMillis = duration)
                    CountdownState.Status.RUNNING ->
                        if (endAt == null) {
                            CountdownState(
                                durationMillis = duration,
                                remainingWhenPausedMillis = duration,
                                status = CountdownState.Status.PAUSED,
                            )
                        } else {
                            state
                        }
                    CountdownState.Status.PAUSED -> CountdownState(
                        durationMillis = duration,
                        remainingWhenPausedMillis = pausedRemaining ?: duration,
                        status = CountdownState.Status.PAUSED,
                    )
                    CountdownState.Status.FINISHED -> CountdownState(
                        durationMillis = duration,
                        remainingWhenPausedMillis = 0L,
                        status = CountdownState.Status.FINISHED,
                    )
                }
                CountdownTimer(id = id, state = normalized)
            }.getOrNull()
        }.distinctBy { it.id }
    }

    fun encodeAlarms(alarms: List<Alarm>): String = alarms.joinToString(LIST_SEP) { alarm ->
        listOf(
            VERSION,
            alarm.id.toString(),
            alarm.hour.coerceIn(0, 23).toString(),
            alarm.minute.coerceIn(0, 59).toString(),
            escape(alarm.label),
            dayMask(alarm.repeatDays).toString(),
            if (alarm.enabled) "1" else "0",
        ).joinToString(FIELD_SEP)
    }

    fun decodeAlarms(raw: String?): List<Alarm> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LIST_SEP).mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            runCatching {
                val fields = line.split(FIELD_SEP)
                if (fields.size < 7 || fields[0] != VERSION) return@mapNotNull null
                val id = fields[1].toLongOrNull() ?: return@mapNotNull null
                val hour = fields[2].toIntOrNull()?.coerceIn(0, 23) ?: return@mapNotNull null
                val minute = fields[3].toIntOrNull()?.coerceIn(0, 59) ?: return@mapNotNull null
                val label = unescape(fields[4])
                val mask = fields[5].toIntOrNull() ?: 0
                val enabled = fields[6] == "1"
                Alarm(
                    id = id,
                    hour = hour,
                    minute = minute,
                    label = label,
                    repeatDays = daysFromMask(mask),
                    enabled = enabled,
                )
            }.getOrNull()
        }.distinctBy { it.id }
    }

    private fun dayMask(days: Set<DayOfWeek>): Int =
        days.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

    private fun daysFromMask(mask: Int): Set<DayOfWeek> =
        (1..7).filter { day -> mask and (1 shl (day - 1)) != 0 }
            .map { DayOfWeek.of(it) }
            .toSet()

    private fun escape(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '|' -> append("\\p")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun unescape(value: String): String = buildString(value.length) {
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            if (ch == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    '\\' -> append('\\')
                    'p' -> append('|')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    else -> append(value[index + 1])
                }
                index += 2
            } else {
                append(ch)
                index += 1
            }
        }
    }
}
