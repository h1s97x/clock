package com.zenkit.clock.domain.time

data class CountdownState(
    val durationMillis: Long,
    val endAtMillis: Long? = null,
    val remainingWhenPausedMillis: Long? = null,
    val status: Status = Status.IDLE,
) {
    enum class Status { IDLE, RUNNING, PAUSED, FINISHED }
}

data class CountdownTimer(
    val id: Long,
    /** Optional name shown on the timer card and notification (preset name or custom label). */
    val label: String = "",
    val state: CountdownState,
)

object Countdown {
    /** Adds two non-negative intervals without wrapping past [Long.MAX_VALUE]. */
    private fun saturatedAdd(a: Long, b: Long): Long = when {
        b > 0 && a > Long.MAX_VALUE - b -> Long.MAX_VALUE
        b < 0 && a < Long.MIN_VALUE - b -> Long.MIN_VALUE
        else -> a + b
    }

    fun start(durationMillis: Long, nowMillis: Long): CountdownState =
        CountdownState(
            durationMillis = durationMillis.coerceAtLeast(0),
            endAtMillis = saturatedAdd(nowMillis, durationMillis.coerceAtLeast(0)),
            status = CountdownState.Status.RUNNING,
        )

    fun reset(durationMillis: Long): CountdownState =
        CountdownState(durationMillis = durationMillis.coerceAtLeast(0))

    fun remaining(state: CountdownState, nowMillis: Long): Long =
        when (state.status) {
            CountdownState.Status.IDLE -> state.durationMillis
            CountdownState.Status.RUNNING ->
                state.endAtMillis?.minus(nowMillis)?.coerceAtLeast(0) ?: state.durationMillis
            CountdownState.Status.PAUSED -> state.remainingWhenPausedMillis ?: state.durationMillis
            CountdownState.Status.FINISHED -> 0
        }

    fun tick(state: CountdownState, nowMillis: Long): CountdownState =
        if (state.status == CountdownState.Status.RUNNING && remaining(state, nowMillis) == 0L) {
            finish(state)
        } else {
            state
        }

    fun finish(state: CountdownState): CountdownState =
        state.copy(
            endAtMillis = null,
            remainingWhenPausedMillis = 0,
            status = CountdownState.Status.FINISHED,
        )

    fun pause(state: CountdownState, nowMillis: Long): CountdownState =
        if (state.status == CountdownState.Status.RUNNING) {
            state.copy(
                endAtMillis = null,
                remainingWhenPausedMillis = remaining(state, nowMillis),
                status = CountdownState.Status.PAUSED,
            )
        } else {
            state
        }

    fun resume(state: CountdownState, nowMillis: Long): CountdownState =
        if (state.status == CountdownState.Status.PAUSED) {
            val remaining = state.remainingWhenPausedMillis ?: state.durationMillis
            state.copy(
                endAtMillis = saturatedAdd(nowMillis, remaining),
                remainingWhenPausedMillis = null,
                status = CountdownState.Status.RUNNING,
            )
        } else {
            state
        }
}
