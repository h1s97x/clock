package com.zenkit.clock.timer

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.domain.time.Countdown
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.TimerPreset
import com.zenkit.clock.testing.FakeTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimerViewModelTest {
    private fun create(
        store: InMemoryKeyValueStore = InMemoryKeyValueStore(),
        timeSource: FakeTimeSource = FakeTimeSource(),
    ) = TimerViewModel(ClockRepository(store), timeSource)

    @Test
    fun `add timer ignores non positive duration and starts new timers`() {
        val time = FakeTimeSource(nowMillis = 10_000)
        val viewModel = create(timeSource = time)

        assertNull(viewModel.addTimer(0))
        assertNull(viewModel.addTimer(-5))
        assertTrue(viewModel.timers.value.isEmpty())

        val id = assertNotNull(viewModel.addTimer(60_000))
        val timer = viewModel.timers.value.single()
        assertEquals(id, timer.id)
        assertEquals(CountdownState.Status.RUNNING, timer.state.status)
        assertEquals(70_000L, timer.state.endAtMillis)
        assertEquals(60_000L, timer.state.durationMillis)
        assertEquals(60_000L, viewModel.remainingOf(timer, 10_000))
        assertEquals(25_000L, viewModel.remainingOf(timer, 45_000))
    }

    @Test
    fun `add timer without starting stays idle`() {
        val viewModel = create()
        val id = assertNotNull(viewModel.addTimer(90_000, startNow = false))
        val timer = viewModel.timers.value.single()
        assertEquals(id, timer.id)
        assertEquals(CountdownState.Status.IDLE, timer.state.status)
        assertEquals(90_000L, timer.state.durationMillis)
    }

    @Test
    fun `tick finishes elapsed timer and persists the finished state`() {
        val store = InMemoryKeyValueStore()
        val time = FakeTimeSource(nowMillis = 1_000)
        val viewModel = create(store, time)
        val id = assertNotNull(viewModel.addTimer(5_000))

        viewModel.tick(3_000)
        assertEquals(CountdownState.Status.RUNNING, viewModel.timers.value.single().state.status)

        time.nowMillis = 6_000
        viewModel.tick(6_000)
        val finished = viewModel.timers.value.single()
        assertEquals(CountdownState.Status.FINISHED, finished.state.status)
        assertEquals(0L, viewModel.remainingOf(finished, 6_000))

        val restored = create(store, time).timers.value.single()
        assertEquals(id, restored.id)
        assertEquals(CountdownState.Status.FINISHED, restored.state.status)
    }

    @Test
    fun `pause resume reset and restart work on existing timer`() {
        val time = FakeTimeSource(nowMillis = 1_000)
        val viewModel = create(timeSource = time)
        val id = assertNotNull(viewModel.addTimer(60_000))

        time.nowMillis = 21_000 // 20s elapsed
        viewModel.pause(id)
        assertEquals(CountdownState.Status.PAUSED, viewModel.timers.value.single().state.status)
        assertEquals(40_000L, viewModel.remainingOf(viewModel.timers.value.single(), 21_000))

        time.nowMillis = 50_000 // paused time does not count
        viewModel.resume(id)
        assertEquals(90_000L, viewModel.timers.value.single().state.endAtMillis)

        viewModel.reset(id)
        val reset = viewModel.timers.value.single()
        assertEquals(CountdownState.Status.IDLE, reset.state.status)
        assertEquals(60_000L, viewModel.remainingOf(reset, 50_000))

        time.nowMillis = 100_000
        viewModel.start(id)
        assertEquals(160_000L, viewModel.timers.value.single().state.endAtMillis)
        assertEquals(CountdownState.Status.RUNNING, viewModel.timers.value.single().state.status)

        time.nowMillis = 110_000
        viewModel.restart(id)
        assertEquals(170_000L, viewModel.timers.value.single().state.endAtMillis)
    }

    @Test
    fun `multiple timers are independent and ids survive recreation`() {
        val store = InMemoryKeyValueStore()
        val time = FakeTimeSource(nowMillis = 1_000)
        val first = create(store, time)
        val idOne = assertNotNull(first.addTimer(30_000))
        val idTwo = assertNotNull(first.addTimer(45_000))
        assertEquals(setOf(idOne, idTwo), first.timers.value.map { it.id }.toSet())

        first.pause(idOne)
        val recreated = create(store, time)
        assertEquals(2, recreated.timers.value.size)
        assertEquals(CountdownState.Status.PAUSED, recreated.timers.value.first { it.id == idOne }.state.status)
        assertEquals(CountdownState.Status.RUNNING, recreated.timers.value.first { it.id == idTwo }.state.status)

        val idThree = assertNotNull(recreated.addTimer(10_000))
        assertTrue(idThree > maxOf(idOne, idTwo), "New timer id must not collide with restored ids")
    }

    @Test
    fun `remove deletes timer and persists`() {
        val store = InMemoryKeyValueStore()
        val viewModel = create(store)
        val id = assertNotNull(viewModel.addTimer(10_000))
        viewModel.remove(id)
        assertTrue(viewModel.timers.value.isEmpty())
        assertTrue(create(store).timers.value.isEmpty())

        // Removing an unknown id is a harmless no-op.
        viewModel.remove(999)
        assertTrue(viewModel.timers.value.isEmpty())
    }

    @Test
    fun `reload picks up a timer finished in the background and keeps ids increasing`() {
        val store = InMemoryKeyValueStore()
        val time = FakeTimeSource(nowMillis = 1_000)
        val viewModel = create(store, time)
        val id = assertNotNull(viewModel.addTimer(5_000))
        // Simulate TimerReceiver marking the expired timer as finished in storage.
        val stored = ClockRepository(store).loadTimers().map { it.copy(state = it.state.copy(status = CountdownState.Status.FINISHED)) }
        ClockRepository(store).saveTimers(stored)

        viewModel.reloadFromRepository()

        assertEquals(CountdownState.Status.FINISHED, viewModel.timers.value.single().state.status)
        val next = assertNotNull(viewModel.addTimer(10_000))
        assertEquals(id + 1L, next)
    }

    @Test
    fun `tick reports newly finished timer ids once and reload stays silent`() {
        val store = InMemoryKeyValueStore()
        val time = FakeTimeSource(nowMillis = 1_000)
        val viewModel = create(store, time)
        val shortId = assertNotNull(viewModel.addTimer(5_000))
        val longId = assertNotNull(viewModel.addTimer(20_000))

        assertTrue(viewModel.tick(3_000).isEmpty())
        assertEquals(listOf(shortId), viewModel.tick(6_000))
        // Already finished timers are not reported again on later ticks.
        assertEquals(emptyList(), viewModel.tick(7_000))

        // Background finish persisted by the receiver then reloaded: no in-app alert id.
        time.nowMillis = 30_000
        val stored = ClockRepository(store).loadTimers()
            .map { it.copy(state = it.state.copy(status = CountdownState.Status.FINISHED)) }
        ClockRepository(store).saveTimers(stored)
        viewModel.reloadFromRepository()

        assertEquals(emptyList(), viewModel.tick(31_000))
        assertEquals(setOf(shortId, longId), viewModel.timers.value.map { it.id }.toSet())
    }

    @Test
    fun `stored max long ids do not overflow new timer or preset ids`() {
        val store = InMemoryKeyValueStore()
        val repository = ClockRepository(store)
        repository.saveTimers(
            listOf(
                CountdownTimer(id = 1L, state = Countdown.reset(10_000)),
                CountdownTimer(id = Long.MAX_VALUE, state = Countdown.reset(20_000)),
            ),
        )
        repository.savePresets(
            listOf(
                TimerPreset(id = 1L, name = "一", durationMillis = 10_000),
                TimerPreset(id = Long.MAX_VALUE, name = "最大", durationMillis = 20_000),
            ),
        )
        val viewModel = create(store)

        val timerId = assertNotNull(viewModel.addTimer(30_000))
        val preset = assertNotNull(viewModel.savePreset("新预设", 40_000))

        assertEquals(2L, timerId)
        assertEquals(2L, preset.id)
        assertTrue(viewModel.timers.value.any { it.id == Long.MAX_VALUE })
        assertTrue(viewModel.presets.value.any { it.id == Long.MAX_VALUE })
    }
}
