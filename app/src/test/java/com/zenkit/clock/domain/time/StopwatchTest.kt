package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals

class StopwatchTest {
    @Test
    fun `elapsed uses monotonic source`() {
        val started = Stopwatch.start(StopwatchState(), elapsedRealtimeMillis = 1_000)

        assertEquals(1_500, Stopwatch.elapsedMillis(started, 2_500))
        assertEquals(9_000, Stopwatch.elapsedMillis(started, 10_000))
    }

    @Test
    fun `pause freezes elapsed time and resume continues`() {
        val started = Stopwatch.start(StopwatchState(), elapsedRealtimeMillis = 1_000)
        val paused = Stopwatch.pause(started, elapsedRealtimeMillis = 3_000)

        assertEquals(2_000, Stopwatch.elapsedMillis(paused, 99_999))

        val resumed = Stopwatch.resume(paused, elapsedRealtimeMillis = 50_000)
        assertEquals(2_500, Stopwatch.elapsedMillis(resumed, 50_500))
    }

    @Test
    fun `lap records cumulative elapsed time`() {
        val started = Stopwatch.start(StopwatchState(), elapsedRealtimeMillis = 0)
        val firstLap = Stopwatch.lap(started, elapsedRealtimeMillis = 1_200)
        val secondLap = Stopwatch.lap(firstLap, elapsedRealtimeMillis = 2_500)

        assertEquals(listOf(1_200L, 2_500L), secondLap.lapEndMillis)
    }
}
