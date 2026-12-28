package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.StopwatchState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClockRepositoryTest {
    @Test
    fun `fresh repository returns default world clocks`() {
        val repository = ClockRepository(InMemoryKeyValueStore())
        assertEquals(ClockRepository.DEFAULT_WORLD_ZONE_IDS, repository.loadWorldZoneIds())
        assertEquals(StopwatchState(), repository.loadStopwatch())
        assertTrue(repository.loadTimers().isEmpty())
        assertTrue(repository.loadAlarms().isEmpty())
    }

    @Test
    fun `saved empty world list is not replaced by defaults`() {
        val repository = ClockRepository(InMemoryKeyValueStore())
        repository.saveWorldZoneIds(emptyList())
        assertTrue(repository.loadWorldZoneIds().isEmpty())
    }

    @Test
    fun `invalid zone ids are filtered on load`() {
        val store = InMemoryKeyValueStore()
        store.putString(ClockRepository.KEY_WORLD_ZONES, "Asia/Tokyo\nMars/Phobos\nEurope/Paris")
        val repository = ClockRepository(store)
        assertEquals(listOf("Asia/Tokyo", "Europe/Paris"), repository.loadWorldZoneIds())
    }

    @Test
    fun `all snapshots persist through the store`() {
        val store = InMemoryKeyValueStore()
        val repository = ClockRepository(store)

        repository.saveWorldZoneIds(listOf("Asia/Tokyo"))
        repository.saveStopwatch(
            StopwatchState(
                accumulatedBeforeStartMillis = 1_500,
                lapEndMillis = listOf(1_500),
                status = StopwatchState.Status.PAUSED,
            ),
        )
        repository.saveTimers(
            listOf(CountdownTimer(7, state = CountdownState(5_000, endAtMillis = 99_000, status = CountdownState.Status.RUNNING))),
        )
        repository.saveAlarms(listOf(Alarm(id = 3, hour = 6, minute = 15, label = "晨跑", enabled = true)))

        val recreated = ClockRepository(store)
        assertEquals(listOf("Asia/Tokyo"), recreated.loadWorldZoneIds())
        assertEquals(StopwatchState.Status.PAUSED, recreated.loadStopwatch().status)
        assertEquals(1, recreated.loadTimers().size)
        assertEquals("晨跑", recreated.loadAlarms().single().label)
    }
}
