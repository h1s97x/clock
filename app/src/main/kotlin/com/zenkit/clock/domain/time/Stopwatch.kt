package com.zenkit.clock.domain.time

data class StopwatchState(
    val startedAtElapsedMillis: Long? = null,
    val accumulatedBeforeStartMillis: Long = 0,
    val lapEndMillis: List<Long> = emptyList(),
    val status: Status = Status.IDLE,
) {
    enum class Status { IDLE, RUNNING, PAUSED }
}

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
}
