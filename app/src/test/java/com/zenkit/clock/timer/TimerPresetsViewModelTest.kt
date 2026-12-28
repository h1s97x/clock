package com.zenkit.clock.timer

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.TimerPreset
import com.zenkit.clock.domain.time.TimerPresets
import com.zenkit.clock.testing.FakeTimeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TimerPresetsViewModelTest {
    private class FakeTimerScheduler : TimerScheduler {
        val scheduled = mutableListOf<Triple<Long, Long, String>>()
        val cancelled = mutableListOf<Long>()

        override fun schedule(timerId: Long, triggerAtMillis: Long, label: String) {
            scheduled += Triple(timerId, triggerAtMillis, label)
        }

        override fun cancel(timerId: Long) {
            cancelled += timerId
        }
    }

    private fun create(
        store: InMemoryKeyValueStore = InMemoryKeyValueStore(),
        timeSource: FakeTimeSource = FakeTimeSource(nowMillis = 10_000),
        scheduler: TimerScheduler = FakeTimerScheduler(),
    ) = TimerViewModel(ClockRepository(store), timeSource, scheduler)

    @Test
    fun `fresh view model exposes the four built-in presets`() {
        val viewModel = create()
        assertEquals(TimerPresets.DEFAULTS, viewModel.presets.value)
        assertEquals(listOf("刷牙", "蒸蛋", "面膜", "午睡"), viewModel.presets.value.map { it.name })
    }

    @Test
    fun `save preset rejects blank names and non-positive durations`() {
        val store = InMemoryKeyValueStore()
        val viewModel = create(store)
        assertNull(viewModel.savePreset("   ", 60_000L))
        assertNull(viewModel.savePreset("洗澡", 0))
        assertNull(viewModel.savePreset("洗澡", -10_000L))
        assertEquals(TimerPresets.DEFAULTS, viewModel.presets.value)
        assertEquals(TimerPresets.DEFAULTS, create(store).presets.value)
    }

    @Test
    fun `create preset assigns a fresh id trims the name and persists`() {
        val store = InMemoryKeyValueStore()
        val viewModel = create(store)
        val saved = assertNotNull(viewModel.savePreset("  泡茶  ", 3 * 60_000L))
        assertEquals(5L, saved.id)
        assertEquals("泡茶", saved.name)
        assertEquals(3 * 60_000L, saved.durationMillis)
        assertEquals(5, viewModel.presets.value.size)
        assertEquals(saved, viewModel.presets.value.last())

        val recreated = create(store)
        assertEquals(viewModel.presets.value, recreated.presets.value)
        val next = assertNotNull(recreated.savePreset("拉伸", 60_000L))
        assertTrue(next.id > saved.id, "New preset id must not collide with restored ids")
    }

    @Test
    fun `edit preset updates in place and keeps its id`() {
        val store = InMemoryKeyValueStore()
        val viewModel = create(store)
        val edited = assertNotNull(viewModel.savePreset("刷牙两分钟", 150_000L, id = 1L))
        assertEquals(TimerPreset(1L, "刷牙两分钟", 150_000L), edited)
        assertEquals(4, viewModel.presets.value.size)
        assertEquals(edited, viewModel.presets.value.first())
        assertEquals(edited, create(store).presets.value.first())

        // Editing an unknown preset is rejected and changes nothing.
        assertNull(viewModel.savePreset("幽灵", 60_000L, id = 99L))
        assertEquals(4, viewModel.presets.value.size)
    }

    @Test
    fun `delete preset removes it and an emptied list stays empty`() {
        val store = InMemoryKeyValueStore()
        val viewModel = create(store)
        viewModel.deletePreset(2L)
        assertEquals(listOf(1L, 3L, 4L), viewModel.presets.value.map { it.id })
        assertEquals(listOf(1L, 3L, 4L), create(store).presets.value.map { it.id })

        // Unknown id is a harmless no-op.
        viewModel.deletePreset(42L)
        assertEquals(3, viewModel.presets.value.size)

        (listOf(1L, 3L, 4L)).forEach { viewModel.deletePreset(it) }
        assertTrue(viewModel.presets.value.isEmpty())
        assertTrue(create(store).presets.value.isEmpty(), "Explicitly emptied presets must not fall back to defaults")
    }

    @Test
    fun `startPreset adds a running labeled timer and schedules it`() {
        val time = FakeTimeSource(nowMillis = 10_000)
        val scheduler = FakeTimerScheduler()
        val viewModel = create(timeSource = time, scheduler = scheduler)

        val id = assertNotNull(viewModel.startPreset(TimerPreset(3L, "面膜", 15 * 60_000L)))
        val timer = viewModel.timers.value.single()
        assertEquals(id, timer.id)
        assertEquals("面膜", timer.label)
        assertEquals(CountdownState.Status.RUNNING, timer.state.status)
        assertEquals(15 * 60_000L, timer.state.durationMillis)
        assertEquals(10_000L + 15 * 60_000L, timer.state.endAtMillis)
        assertEquals(Triple(id, 10_000L + 15 * 60_000L, "面膜"), scheduler.scheduled.last())
        assertTrue(scheduler.cancelled.isEmpty())
    }

    @Test
    fun `scheduler stays in sync through pause resume finish and remove`() {
        val time = FakeTimeSource(nowMillis = 1_000)
        val scheduler = FakeTimerScheduler()
        val viewModel = create(timeSource = time, scheduler = scheduler)

        val id = assertNotNull(viewModel.addTimer(60_000L, label = "  煮蛋  "))
        assertEquals("煮蛋", viewModel.timers.value.single().label)
        assertEquals(Triple(id, 61_000L, "煮蛋"), scheduler.scheduled.last())

        time.nowMillis = 21_000
        viewModel.pause(id)
        assertEquals(id, scheduler.cancelled.last())

        time.nowMillis = 50_000
        viewModel.resume(id)
        assertEquals(Triple(id, 90_000L, "煮蛋"), scheduler.scheduled.last())

        // Finishing via tick cancels the pending alarm.
        viewModel.tick(90_000L)
        assertEquals(CountdownState.Status.FINISHED, viewModel.timers.value.single().state.status)
        assertEquals(id, scheduler.cancelled.last())

        // Restarting re-arms it at the new end time.
        time.nowMillis = 100_000
        viewModel.restart(id)
        assertEquals(Triple(id, 160_000L, "煮蛋"), scheduler.scheduled.last())

        val cancelledBefore = scheduler.cancelled.size
        viewModel.remove(id)
        assertEquals(cancelledBefore + 1, scheduler.cancelled.size)
        assertEquals(id, scheduler.cancelled.last())
        assertTrue(viewModel.timers.value.isEmpty())
    }

    @Test
    fun `parallel timers each get their own schedule entry`() {
        val time = FakeTimeSource(nowMillis = 0)
        val scheduler = FakeTimerScheduler()
        val viewModel = create(timeSource = time, scheduler = scheduler)

        val first = assertNotNull(viewModel.addTimer(30_000L, label = "A"))
        val second = assertNotNull(viewModel.addTimer(45_000L, label = "B"))
        assertEquals(
            listOf(Triple(first, 30_000L, "A"), Triple(second, 45_000L, "B")),
            scheduler.scheduled.takeLast(2),
        )
        // Note: each add re-syncs all timers, so the latest schedule of each id is what matters.
        assertEquals(30_000L, scheduler.scheduled.last { it.first == first }.second)
        assertEquals(45_000L, scheduler.scheduled.last { it.first == second }.second)
    }
}
