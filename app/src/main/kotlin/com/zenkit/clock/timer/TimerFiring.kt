package com.zenkit.clock.timer

import com.zenkit.clock.domain.time.Countdown
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer

/** Result of evaluating a scheduled timer fire broadcast at [nowMillis]. */
sealed interface TimerFireOutcome {
    /** Unknown timer, or it is no longer running (e.g. already finished in-app or paused). */
    data object Ignored : TimerFireOutcome

    /** The wall clock moved backwards; re-arm for the real end time instead of firing early. */
    data class ReArm(val timer: CountdownTimer, val triggerAtMillis: Long) : TimerFireOutcome

    /** The timer elapsed; [timer] is the finished snapshot and [timers] the updated full list. */
    data class Finished(val timer: CountdownTimer, val timers: List<CountdownTimer>) : TimerFireOutcome
}

/**
 * Pure scheduling decisions shared by [TimerReceiver] and [TimerRingService] so completion,
 * clock-change re-arm and「再来一次」restart can be unit tested without Android.
 */
object TimerFiring {
    const val CLOCK_BACKWARD_TOLERANCE_MILLIS = 1_000L

    fun handle(timers: List<CountdownTimer>, timerId: Long, nowMillis: Long): TimerFireOutcome {
        val timer = timers.firstOrNull { it.id == timerId } ?: return TimerFireOutcome.Ignored
        val state = timer.state
        if (state.status != CountdownState.Status.RUNNING) return TimerFireOutcome.Ignored
        val endAt = state.endAtMillis ?: return TimerFireOutcome.Ignored
        if (endAt > nowMillis + CLOCK_BACKWARD_TOLERANCE_MILLIS) {
            return TimerFireOutcome.ReArm(timer, endAt)
        }
        val finished = timer.copy(state = Countdown.finish(state))
        val updated = timers.map { if (it.id == timerId) finished else it }
        return TimerFireOutcome.Finished(finished, updated)
    }

    /** Restarts a timer for another full round from [nowMillis]. */
    fun restart(timer: CountdownTimer, nowMillis: Long): CountdownTimer =
        timer.copy(state = Countdown.start(timer.state.durationMillis, nowMillis))
}
