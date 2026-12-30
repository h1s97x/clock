package com.zenkit.clock.timer

import com.zenkit.clock.domain.time.Countdown
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TimerFiringTest {
    private fun running(id: Long, duration: Long, endAt: Long, label: String = "") = CountdownTimer(
        id = id,
        label = label,
        state = Countdown.start(duration, endAt - duration),
    )

    @Test
    fun `unknown timers and non running timers are ignored`() {
        val paused = CountdownTimer(id = 2, state = Countdown.pause(Countdown.start(5_000, 0), 1_000))
        val idle = CountdownTimer(id = 3, state = Countdown.reset(5_000))
        val finished = CountdownTimer(id = 4, state = Countdown.finish(Countdown.start(5_000, 0)))
        val timers = listOf(paused, idle, finished)

        assertEquals(TimerFireOutcome.Ignored, TimerFiring.handle(timers, 404, 10_000))
        assertEquals(TimerFireOutcome.Ignored, TimerFiring.handle(timers, 2, 10_000))
        assertEquals(TimerFireOutcome.Ignored, TimerFiring.handle(timers, 3, 10_000))
        assertEquals(TimerFireOutcome.Ignored, TimerFiring.handle(timers, 4, 10_000))
    }

    @Test
    fun `running timer without an end time is ignored`() {
        val broken = CountdownTimer(
            id = 1,
            state = CountdownState(durationMillis = 5_000, status = CountdownState.Status.RUNNING),
        )
        assertEquals(TimerFireOutcome.Ignored, TimerFiring.handle(listOf(broken), 1, 10_000))
    }

    @Test
    fun `elapsed timer finishes and only that timer changes`() {
        val elapsed = running(1, 5_000, endAt = 6_000, label = "蒸蛋")
        val other = running(2, 60_000, endAt = 61_000, label = "午睡")
        val outcome = assertIs<TimerFireOutcome.Finished>(TimerFiring.handle(listOf(elapsed, other), 1, 6_000))

        assertEquals(CountdownState.Status.FINISHED, outcome.timer.state.status)
        assertEquals(0L, Countdown.remaining(outcome.timer.state, 99_000))
        assertEquals("蒸蛋", outcome.timer.label)
        assertEquals(2, outcome.timers.size)
        assertEquals(outcome.timer, outcome.timers[0])
        assertEquals(other, outcome.timers[1])
    }

    @Test
    fun `within one second tolerance after the end time fires normally`() {
        val timer = running(1, 5_000, endAt = 10_000)
        val outcome = assertIs<TimerFireOutcome.Finished>(TimerFiring.handle(listOf(timer), 1, 9_000))
        assertEquals(CountdownState.Status.FINISHED, outcome.timer.state.status)
    }

    @Test
    fun `clock moving backwards re-arms instead of firing early`() {
        val timer = running(7, 60_000, endAt = 100_000, label = "泡面")
        val outcome = assertIs<TimerFireOutcome.ReArm>(TimerFiring.handle(listOf(timer), 7, 50_000))
        assertEquals(100_000L, outcome.triggerAtMillis)
        assertEquals(timer, outcome.timer)
    }

    @Test
    fun `future end time past tolerance re-arms with the original deadline`() {
        val timer = running(1, 60_000, endAt = 100_000)
        val outcome = assertIs<TimerFireOutcome.ReArm>(TimerFiring.handle(listOf(timer), 1, 98_998))
        assertEquals(100_000L, outcome.triggerAtMillis)
    }

    @Test
    fun `zero duration running timer finishes immediately`() {
        val timer = CountdownTimer(id = 5, state = Countdown.start(0, 1_000))
        val outcome = assertIs<TimerFireOutcome.Finished>(TimerFiring.handle(listOf(timer), 5, 1_000))
        assertEquals(CountdownState.Status.FINISHED, outcome.timer.state.status)
    }

    @Test
    fun `restart begins a fresh full round from now`() {
        val finished = CountdownTimer(
            id = 3,
            label = "面膜",
            state = Countdown.finish(Countdown.start(15 * 60_000, 1_000)),
        )
        val restarted = TimerFiring.restart(finished, nowMillis = 500_000)
        assertEquals(finished.id, restarted.id)
        assertEquals(finished.label, restarted.label)
        assertEquals(CountdownState.Status.RUNNING, restarted.state.status)
        assertEquals(15 * 60_000L, restarted.state.durationMillis)
        assertEquals(500_000L + 15 * 60_000L, restarted.state.endAtMillis)
        assertTrue(restarted.state.remainingWhenPausedMillis == null)
    }

    @Test
    fun `restart keeps the original duration for idle and running timers`() {
        val idle = CountdownTimer(id = 9, state = Countdown.reset(30_000))
        val restarted = TimerFiring.restart(idle, nowMillis = 7_000)
        assertEquals(CountdownState.Status.RUNNING, restarted.state.status)
        assertEquals(37_000L, restarted.state.endAtMillis)
        assertEquals(30_000L, restarted.state.durationMillis)
    }
}
