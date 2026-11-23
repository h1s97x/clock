package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals

class CountdownTest {
    @Test
    fun `deadline remains correct after device sleep`() {
        val state = Countdown.start(durationMillis = 10_000, nowMillis = 1_000)

        assertEquals(10_000, Countdown.remaining(state, 1_000))
        assertEquals(2_000, Countdown.remaining(state, 9_000))
        assertEquals(0, Countdown.remaining(state, 30_000))
    }

    @Test
    fun `tick marks finished state`() {
        val state = Countdown.start(5_000, nowMillis = 100)

        val finished = Countdown.tick(state, nowMillis = 5_100)

        assertEquals(CountdownState.Status.FINISHED, finished.status)
        assertEquals(0, Countdown.remaining(finished, 9_999))
    }

    @Test
    fun `pause and resume preserve remaining time`() {
        val started = Countdown.start(10_000, nowMillis = 0)

        val paused = Countdown.pause(started, nowMillis = 3_000)
        assertEquals(7_000, Countdown.remaining(paused, 99_999))

        val resumed = Countdown.resume(paused, nowMillis = 50_000)
        assertEquals(7_000, Countdown.remaining(resumed, 50_000))
        assertEquals(2_000, Countdown.remaining(resumed, 55_000))
    }
}
