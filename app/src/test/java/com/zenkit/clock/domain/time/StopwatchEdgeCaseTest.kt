package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class StopwatchEdgeCaseTest {
    @Test
    fun `start is idempotent while running`() {
        val started = Stopwatch.start(StopwatchState(), elapsedRealtimeMillis = 1_000)
        val again = Stopwatch.start(started, elapsedRealtimeMillis = 5_000)
        assertSame(started, again)
    }

    @Test
    fun `pause and resume are ignored in mismatched states`() {
        val idle = StopwatchState()
        assertSame(idle, Stopwatch.pause(idle, 1_000))
        assertSame(idle, Stopwatch.resume(idle, 1_000))

        val running = Stopwatch.start(idle, 1_000)
        assertSame(running, Stopwatch.resume(running, 2_000))

        val paused = Stopwatch.pause(running, 2_000)
        assertSame(paused, Stopwatch.pause(paused, 3_000))
    }

    @Test
    fun `elapsed time never goes negative when the clock is earlier than the start`() {
        val running = StopwatchState(
            startedAtElapsedMillis = 5_000,
            accumulatedBeforeStartMillis = 1_200,
            status = StopwatchState.Status.RUNNING,
        )
        assertEquals(1_200, Stopwatch.elapsedMillis(running, elapsedRealtimeMillis = 4_999))
        assertEquals(1_200, Stopwatch.elapsedMillis(running, elapsedRealtimeMillis = 0))
        assertEquals(1_500, Stopwatch.elapsedMillis(running, elapsedRealtimeMillis = 5_300))
    }

    @Test
    fun `running state without a start timestamp measures from the current elapsed time`() {
        val running = StopwatchState(
            startedAtElapsedMillis = null,
            accumulatedBeforeStartMillis = 800,
            status = StopwatchState.Status.RUNNING,
        )
        assertEquals(800, Stopwatch.elapsedMillis(running, elapsedRealtimeMillis = 10_000))
        val lap = Stopwatch.lap(running, elapsedRealtimeMillis = 10_500)
        assertEquals(listOf(800L), lap.lapEndMillis)
    }

    @Test
    fun `lap is ignored while idle or paused`() {
        val idle = StopwatchState()
        assertSame(idle, Stopwatch.lap(idle, 1_000))

        val paused = Stopwatch.pause(Stopwatch.start(idle, 100), 600)
        assertSame(paused, Stopwatch.lap(paused, 9_000))
    }

    @Test
    fun `lap splits treat out of order ends as zero length and keep every index`() {
        val state = StopwatchState(
            accumulatedBeforeStartMillis = 3_000,
            lapEndMillis = listOf(1_000, 2_500, 2_000),
            status = StopwatchState.Status.PAUSED,
        )
        val laps = Stopwatch.laps(state)
        assertEquals(3, laps.size)
        assertEquals(LapRecord(index = 1, lapMillis = 1_000, totalMillis = 1_000), laps[0])
        assertEquals(LapRecord(index = 2, lapMillis = 1_500, totalMillis = 2_500), laps[1])
        assertEquals(LapRecord(index = 3, lapMillis = 0, totalMillis = 2_000), laps[2])
        assertTrue(Stopwatch.laps(StopwatchState()).isEmpty())
    }

    @Test
    fun `reboot recovery pauses a running stopwatch at its last known reading`() {
        val running = StopwatchState(
            startedAtElapsedMillis = 12_000,
            accumulatedBeforeStartMillis = 2_000,
            lapEndMillis = listOf(4_000, 7_000),
            status = StopwatchState.Status.RUNNING,
        )
        val recovered = Stopwatch.pausedAfterReboot(running)
        assertEquals(StopwatchState.Status.PAUSED, recovered.status)
        assertNull(recovered.startedAtElapsedMillis)
        assertEquals(7_000L, recovered.accumulatedBeforeStartMillis)
        assertEquals(7_000L, Stopwatch.elapsedMillis(recovered, elapsedRealtimeMillis = 99))
    }

    @Test
    fun `reboot recovery leaves idle and paused states untouched`() {
        val idle = StopwatchState()
        assertSame(idle, Stopwatch.pausedAfterReboot(idle))
        val paused = StopwatchState(
            accumulatedBeforeStartMillis = 500,
            status = StopwatchState.Status.PAUSED,
        )
        assertSame(paused, Stopwatch.pausedAfterReboot(paused))
    }

    @Test
    fun `reset returns a fresh idle state`() {
        val running = StopwatchState(
            startedAtElapsedMillis = 100,
            accumulatedBeforeStartMillis = 500,
            lapEndMillis = listOf(400),
            status = StopwatchState.Status.RUNNING,
        )
        assertEquals(StopwatchState(), Stopwatch.reset())
        assertTrue(Stopwatch.reset() != running)
    }
}
