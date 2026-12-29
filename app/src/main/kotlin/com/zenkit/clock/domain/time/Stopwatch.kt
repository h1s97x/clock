package com.zenkit.clock.domain.time

data class StopwatchState(
    val startedAtElapsedMillis: Long? = null,
    val accumulatedBeforeStartMillis: Long = 0,
    val lapEndMillis: List<Long> = emptyList(),
    val status: Status = Status.IDLE,
) {
    enum class Status { IDLE, RUNNING, PAUSED }
}

data class LapRecord(
    val index: Int,
    val lapMillis: Long,
    val totalMillis: Long,
)

object Stopwatch {
    fun start(state: StopwatchState, elapsedRealtimeMillis: Long): StopwatchState =
        if (state.status == StopwatchState.Status.RUNNING) {
            state
        } else {
            state.copy(
                startedAtElapsedMillis = elapsedRealtimeMillis,
                status = StopwatchState.Status.RUNNING,
            )
        }

    fun elapsedMillis(state: StopwatchState, elapsedRealtimeMillis: Long): Long =
        if (state.status == StopwatchState.Status.RUNNING) {
            val started = state.startedAtElapsedMillis ?: elapsedRealtimeMillis
            state.accumulatedBeforeStartMillis + (elapsedRealtimeMillis - started).coerceAtLeast(0)
        } else {
            state.accumulatedBeforeStartMillis
        }

    fun pause(state: StopwatchState, elapsedRealtimeMillis: Long): StopwatchState =
        if (state.status == StopwatchState.Status.RUNNING) {
            state.copy(
                accumulatedBeforeStartMillis = elapsedMillis(state, elapsedRealtimeMillis),
                startedAtElapsedMillis = null,
                status = StopwatchState.Status.PAUSED,
            )
        } else {
            state
        }

    fun resume(state: StopwatchState, elapsedRealtimeMillis: Long): StopwatchState =
        if (state.status == StopwatchState.Status.PAUSED) {
            state.copy(
                startedAtElapsedMillis = elapsedRealtimeMillis,
                status = StopwatchState.Status.RUNNING,
            )
        } else {
            state
        }

    fun lap(state: StopwatchState, elapsedRealtimeMillis: Long): StopwatchState =
        if (state.status == StopwatchState.Status.RUNNING) {
            state.copy(lapEndMillis = state.lapEndMillis + elapsedMillis(state, elapsedRealtimeMillis))
        } else {
            state
        }

    fun reset(): StopwatchState = StopwatchState()

    /**
     * Elapsed realtime resets to zero on reboot, so a persisted running stopwatch cannot know how
     * much time passed since its last save; pause it at the last known reading instead of letting
     * it continue from a bogus base. Non-running states are returned unchanged.
     */
    fun pausedAfterReboot(state: StopwatchState): StopwatchState {
        if (state.status != StopwatchState.Status.RUNNING) return state
        val recovered = maxOf(state.accumulatedBeforeStartMillis, state.lapEndMillis.maxOrNull() ?: 0L)
        return state.copy(
            accumulatedBeforeStartMillis = recovered,
            startedAtElapsedMillis = null,
            status = StopwatchState.Status.PAUSED,
        )
    }

    /** Converts cumulative lap timestamps into per-lap split records. */
    fun laps(state: StopwatchState): List<LapRecord> {
        var previousEnd = 0L
        return state.lapEndMillis.mapIndexed { index, end ->
            val lapMillis = (end - previousEnd).coerceAtLeast(0)
            previousEnd = end
            LapRecord(index = index + 1, lapMillis = lapMillis, totalMillis = end)
        }
    }
}
