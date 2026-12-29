package com.zenkit.clock.stopwatch

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.domain.time.Stopwatch
import com.zenkit.clock.domain.time.StopwatchState
import com.zenkit.clock.testing.FakeTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StopwatchViewModelTest {
    private fun create(
        store: InMemoryKeyValueStore = InMemoryKeyValueStore(),
        timeSource: FakeTimeSource = FakeTimeSource(),
    ) = StopwatchViewModel(ClockRepository(store), timeSource)

    @Test
    fun `start pause resume and lap flow updates elapsed time`() {
        val time = FakeTimeSource(elapsedRealtimeMillis = 1_000)
        val viewModel = create(timeSource = time)
        assertEquals(StopwatchState.Status.IDLE, viewModel.state.value.status)

        viewModel.toggleStartPause()
        assertEquals(StopwatchState.Status.RUNNING, viewModel.state.value.status)

        time.advanceElapsed(1_600)
        viewModel.lap()
        assertEquals(listOf(1_600L), viewModel.state.value.lapEndMillis)

        time.advanceElapsed(1_000)
        viewModel.toggleStartPause()
        val paused = viewModel.state.value
        assertEquals(StopwatchState.Status.PAUSED, paused.status)
        assertEquals(2_600L, paused.accumulatedBeforeStartMillis)
        assertNull(paused.startedAtElapsedMillis)

        // Time passing while paused must not change the reading.
        time.advanceElapsed(10_000)
        assertEquals(2_600L, Stopwatch.elapsedMillis(paused, time.elapsedRealtimeMillis()))

        viewModel.toggleStartPause()
        val resumed = viewModel.state.value
        assertEquals(StopwatchState.Status.RUNNING, resumed.status)
        assertEquals(time.elapsedRealtimeMillis(), resumed.startedAtElapsedMillis)
        time.advanceElapsed(400)
        assertEquals(3_000L, Stopwatch.elapsedMillis(resumed, time.elapsedRealtimeMillis()))
    }

    @Test
    fun `lap is ignored while not running`() {
        val viewModel = create()
        viewModel.lap()
        assertTrue(viewModel.state.value.lapEndMillis.isEmpty())
        assertEquals(StopwatchState.Status.IDLE, viewModel.state.value.status)
    }

    @Test
    fun `reset clears everything`() {
        val time = FakeTimeSource(elapsedRealtimeMillis = 100)
        val viewModel = create(timeSource = time)
        viewModel.toggleStartPause()
        time.advanceElapsed(500)
        viewModel.lap()
        viewModel.reset()
        assertEquals(StopwatchState(), viewModel.state.value)
    }

    @Test
    fun `state survives view model recreation`() {
        val store = InMemoryKeyValueStore()
        val time = FakeTimeSource(elapsedRealtimeMillis = 1_000)
        val first = create(store, time)
        first.toggleStartPause()
        time.advanceElapsed(2_000)
        first.lap()
        first.toggleStartPause() // pause at 2_000 ms total
        val pausedSnapshot = first.state.value

        val second = create(store, time)
        assertEquals(pausedSnapshot, second.state.value)

        // A lap was persisted and turns into split records after restore.
        val laps = Stopwatch.laps(second.state.value)
        assertEquals(1, laps.size)
        assertEquals(2_000L, laps.single().lapMillis)
        assertNotNull(second.state.value.accumulatedBeforeStartMillis)
    }

    @Test
    fun `running state restores as running against elapsed realtime`() {
        val store = InMemoryKeyValueStore()
        val time = FakeTimeSource(elapsedRealtimeMillis = 5_000)
        val first = create(store, time)
        first.toggleStartPause()
        time.advanceElapsed(1_250)

        val second = create(store, time)
        assertEquals(StopwatchState.Status.RUNNING, second.state.value.status)
        time.advanceElapsed(750)
        assertEquals(2_000L, Stopwatch.elapsedMillis(second.state.value, time.elapsedRealtimeMillis()))
    }

    @Test
    fun `running state from a previous boot restores as paused keeping the last known reading and laps`() {
        val store = InMemoryKeyValueStore()
        val beforeReboot = FakeTimeSource(elapsedRealtimeMillis = 1_000)
        val first = create(store, beforeReboot)
        first.toggleStartPause()
        beforeReboot.advanceElapsed(2_000)
        first.toggleStartPause() // pause at 2s
        first.toggleStartPause() // resume
        beforeReboot.advanceElapsed(1_500)
        first.lap() // lap at 3.5s
        beforeReboot.advanceElapsed(500) // 4s total, not checkpointed
        val running = first.state.value
        assertEquals(StopwatchState.Status.RUNNING, running.status)
        assertEquals(2_000L, running.accumulatedBeforeStartMillis)
        assertEquals(listOf(3_500L), running.lapEndMillis)

        // After a reboot elapsedRealtime starts again near zero (< persisted start timestamp).
        val afterReboot = FakeTimeSource(elapsedRealtimeMillis = 200)
        val restored = create(store, afterReboot)
        val state = restored.state.value
        assertEquals(StopwatchState.Status.PAUSED, state.status)
        assertNull(state.startedAtElapsedMillis)
        assertEquals(3_500L, state.accumulatedBeforeStartMillis)
        assertEquals(listOf(3_500L), state.lapEndMillis)
        assertEquals(3_500L, Stopwatch.elapsedMillis(state, afterReboot.elapsedRealtimeMillis()))
        // Normalized state is persisted so a later restore stays paused.
        assertEquals(state, create(store, afterReboot).state.value)

        afterReboot.advanceElapsed(30_000)
        assertEquals(3_500L, Stopwatch.elapsedMillis(restored.state.value, afterReboot.elapsedRealtimeMillis()))
        restored.toggleStartPause()
        assertEquals(StopwatchState.Status.RUNNING, restored.state.value.status)
        afterReboot.advanceElapsed(500)
        assertEquals(4_000L, Stopwatch.elapsedMillis(restored.state.value, afterReboot.elapsedRealtimeMillis()))
    }

    @Test
    fun `running state without a start timestamp or from the current boot is left untouched`() {
        val store = InMemoryKeyValueStore()
        val time = FakeTimeSource(elapsedRealtimeMillis = 1_000)
        val first = create(store, time)
        first.toggleStartPause()
        val snapshot = first.state.value
        assertEquals(snapshot, create(store, time).state.value)

        // Persisted running state with a start timestamp from the current boot stays running.
        assertEquals(snapshot, create(store, time).state.value)

        // A running record without a start timestamp degrades to paused at its accumulated reading
        // via the codec, so restoring it never ticks with a guessed start time.
        val timestampless = StopwatchState(
            startedAtElapsedMillis = null,
            accumulatedBeforeStartMillis = 700,
            status = StopwatchState.Status.RUNNING,
        )
        val otherStore = InMemoryKeyValueStore()
        ClockRepository(otherStore).saveStopwatch(timestampless)
        val restored = create(otherStore, time)
        assertEquals(StopwatchState.Status.PAUSED, restored.state.value.status)
        assertNull(restored.state.value.startedAtElapsedMillis)
        assertEquals(700L, restored.state.value.accumulatedBeforeStartMillis)
        assertEquals(700L, Stopwatch.elapsedMillis(restored.state.value, time.elapsedRealtimeMillis()))
        time.advanceElapsed(5_000)
        assertEquals(700L, Stopwatch.elapsedMillis(restored.state.value, time.elapsedRealtimeMillis()))
    }
}
