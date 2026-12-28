package com.zenkit.clock.worldclock

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorldClockViewModelTest {
    @Test
    fun `fresh view model exposes default zones`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        assertEquals(ClockRepository.DEFAULT_WORLD_ZONE_IDS, viewModel.zoneIds.value)
    }

    @Test
    fun `add city appends valid unique zone`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        viewModel.addCity("Asia/Tokyo") // already in defaults
        assertEquals(4, viewModel.zoneIds.value.size)

        viewModel.addCity("Asia/Shanghai")
        assertEquals("Asia/Shanghai", viewModel.zoneIds.value.last())

        viewModel.addCity("Asia/Shanghai")
        viewModel.addCity("Not/AZone")
        viewModel.addCity("")
        assertEquals(5, viewModel.zoneIds.value.size)
        assertEquals(1, viewModel.zoneIds.value.count { it == "Asia/Shanghai" })
    }

    @Test
    fun `remove city removes only existing zone`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        viewModel.removeCity("Asia/Tokyo")
        assertFalse("Asia/Tokyo" in viewModel.zoneIds.value)
        assertEquals(3, viewModel.zoneIds.value.size)

        viewModel.removeCity("Asia/Tokyo")
        viewModel.removeCity("Unknown/Zone")
        assertEquals(3, viewModel.zoneIds.value.size)
    }

    @Test
    fun `changes persist across view model recreation including empty list`() {
        val store = InMemoryKeyValueStore()
        val first = WorldClockViewModel(ClockRepository(store))
        first.addCity("Europe/Paris")
        first.removeCity("America/New_York")

        val second = WorldClockViewModel(ClockRepository(store))
        assertEquals(listOf("Europe/London", "Asia/Tokyo", "Australia/Sydney", "Europe/Paris"), second.zoneIds.value)

        second.zoneIds.value.forEach(second::removeCity)
        assertTrue(second.zoneIds.value.isEmpty())

        val third = WorldClockViewModel(ClockRepository(store))
        assertTrue(third.zoneIds.value.isEmpty(), "An explicitly emptied list must not fall back to defaults")
    }
}
