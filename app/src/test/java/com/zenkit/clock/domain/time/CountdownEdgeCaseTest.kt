package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CountdownEdgeCaseTest {
    @Test
    fun `start clamps negative durations and zero duration finishes on first tick`() {
        val zero = Countdown.start(durationMillis = 0, nowMillis = 1_000)
        assertEquals(0, zero.durationMillis)
        assertEquals(1_000, zero.endAtMillis)
        assertEquals(CountdownState.Status.RUNNING, zero.status)
        assertEquals(0, Countdown.remaining(zero, 1_000))
        assertEquals(CountdownState.Status.FINISHED, Countdown.tick(zero, 1_000).status)

        val negative = Countdown.start(durationMillis = -5_000, nowMillis = 1_000)
        assertEquals(0, negative.durationMillis)
        assertEquals(1_000, negative.endAtMillis)
    }

    @Test
    fun `reset clamps negative durations and yields an idle state`() {
        val reset = Countdown.reset(-1)
        assertEquals(CountdownState(durationMillis = 0), reset)
        assertEquals(CountdownState.Status.IDLE, reset.status)
        assertEquals(9_000, Countdown.reset(9_000).durationMillis)
    }

    @Test
    fun `tick leaves non running states untouched`() {
        val idle = CountdownState(durationMillis = 5_000)
        assertEquals(idle, Countdown.tick(idle, 99_999))

        val paused = Countdown.pause(Countdown.start(5_000, 0), 1_000)
        assertEquals(paused, Countdown.tick(paused, 99_999))

        val finished = Countdown.finish(Countdown.start(5_000, 0))
        assertEquals(finished, Countdown.tick(finished, 99_999))

        val running = Countdown.start(5_000, 0)
        assertEquals(running, Countdown.tick(running, 4_999))
    }

    @Test
    fun `finish clears the deadline and keeps the duration`() {
        val finished = Countdown.finish(Countdown.start(5_000, nowMillis = 100))
        assertEquals(CountdownState.Status.FINISHED, finished.status)
        assertEquals(null, finished.endAtMillis)
        assertEquals(0, finished.remainingWhenPausedMillis)
        assertEquals(5_000, finished.durationMillis)
        assertEquals(0, Countdown.remaining(finished, 0))
    }

    @Test
    fun `pause and resume only act from the matching state`() {
        val idle = CountdownState(durationMillis = 5_000)
        assertEquals(idle, Countdown.pause(idle, 1_000))
        assertEquals(idle, Countdown.resume(idle, 1_000))

        val running = Countdown.start(5_000, 0)
        assertEquals(running, Countdown.resume(running, 1_000))

        val paused = Countdown.pause(running, 1_000)
        assertEquals(paused, Countdown.pause(paused, 2_000))

        val finished = Countdown.finish(running)
        assertEquals(finished, Countdown.pause(finished, 1_000))
        assertEquals(finished, Countdown.resume(finished, 1_000))
    }

    @Test
    fun `pausing after the deadline clamps remaining to zero and resume arms a zero timer`() {
        val running = Countdown.start(5_000, nowMillis = 0)
        val paused = Countdown.pause(running, nowMillis = 9_999)
        assertEquals(0, paused.remainingWhenPausedMillis)
        assertEquals(0, Countdown.remaining(paused, 9_999))

        val resumed = Countdown.resume(paused, nowMillis = 20_000)
        assertEquals(CountdownState.Status.RUNNING, resumed.status)
        assertEquals(20_000, resumed.endAtMillis)
        assertEquals(0, Countdown.remaining(resumed, 20_000))
        assertEquals(CountdownState.Status.FINISHED, Countdown.tick(resumed, 20_000).status)
    }

    @Test
    fun `remaining falls back to duration when a running or paused state has no saved values`() {
        val brokenRunning = CountdownState(durationMillis = 7_000, endAtMillis = null, status = CountdownState.Status.RUNNING)
        assertEquals(7_000, Countdown.remaining(brokenRunning, 1_000))

        val brokenPaused = CountdownState(
            durationMillis = 7_000,
            remainingWhenPausedMillis = null,
            status = CountdownState.Status.PAUSED,
        )
        assertEquals(7_000, Countdown.remaining(brokenPaused, 1_000))
        val resumed = Countdown.resume(brokenPaused, nowMillis = 500)
        assertEquals(7_500, resumed.endAtMillis)
        assertTrue(resumed.remainingWhenPausedMillis == null)
    }

    @Test
    fun `huge durations saturate instead of wrapping into an immediately finished timer`() {
        val started = Countdown.start(durationMillis = Long.MAX_VALUE, nowMillis = 1_000)
        assertEquals(Long.MAX_VALUE, started.endAtMillis)
        assertEquals(CountdownState.Status.RUNNING, started.status)
        assertEquals(Long.MAX_VALUE - 2_000, Countdown.remaining(started, 2_000))
        assertEquals(CountdownState.Status.RUNNING, Countdown.tick(started, 2_000).status)

        val nearMax = CountdownState(
            durationMillis = Long.MAX_VALUE,
            remainingWhenPausedMillis = Long.MAX_VALUE,
            status = CountdownState.Status.PAUSED,
        )
        val resumed = Countdown.resume(nearMax, nowMillis = 5_000)
        assertEquals(Long.MAX_VALUE, resumed.endAtMillis)
        assertEquals(CountdownState.Status.RUNNING, resumed.status)
        assertEquals(Long.MAX_VALUE, resumed.durationMillis)
    }
}
