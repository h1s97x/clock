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

    @Test
    fun `move city reorders the list and persists the new order`() {
        val store = InMemoryKeyValueStore()
        val viewModel = WorldClockViewModel(ClockRepository(store))
        assertTrue(viewModel.moveCity(3, 0))
        assertEquals(
            listOf("Australia/Sydney", "America/New_York", "Europe/London", "Asia/Tokyo"),
            viewModel.zoneIds.value,
        )

        val reloaded = WorldClockViewModel(ClockRepository(store))
        assertEquals(viewModel.zoneIds.value, reloaded.zoneIds.value)
    }

    @Test
    fun `move city ignores no-op and out of range indices`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        val original = viewModel.zoneIds.value
        assertFalse(viewModel.moveCity(0, 0))
        assertFalse(viewModel.moveCity(-1, 2))
        assertFalse(viewModel.moveCity(9, 0))
        assertEquals(original, viewModel.zoneIds.value)
    }

    @Test
    fun `base zone defaults to system and persists a chosen zone`() {
        val store = InMemoryKeyValueStore()
        val viewModel = WorldClockViewModel(ClockRepository(store))
        assertEquals(null, viewModel.baseZoneId.value)

        assertTrue(viewModel.setBaseZoneId("America/New_York"))
        assertEquals("America/New_York", viewModel.baseZoneId.value)

        val reloaded = WorldClockViewModel(ClockRepository(store))
        assertEquals("America/New_York", reloaded.baseZoneId.value)
    }

    @Test
    fun `base zone rejects unknown zones and keeps the current value`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        assertTrue(viewModel.setBaseZoneId("Asia/Tokyo"))
        assertFalse(viewModel.setBaseZoneId("Not/AZone"))
        assertEquals("Asia/Tokyo", viewModel.baseZoneId.value)
    }

    @Test
    fun `clearing base zone returns to following the system`() {
        val store = InMemoryKeyValueStore()
        val viewModel = WorldClockViewModel(ClockRepository(store))
        assertTrue(viewModel.setBaseZoneId("Europe/London"))
        assertTrue(viewModel.setBaseZoneId(""))
        assertEquals(null, viewModel.baseZoneId.value)
        assertEquals(null, WorldClockViewModel(ClockRepository(store)).baseZoneId.value)
        assertTrue(viewModel.setBaseZoneId("Asia/Tokyo"))
        assertTrue(viewModel.setBaseZoneId(null))
        assertEquals(null, viewModel.baseZoneId.value)
    }

    @Test
    fun `move city by delta shifts one slot and clamps at the ends`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        assertTrue(viewModel.moveCityBy("Asia/Tokyo", -1))
        assertEquals(
            listOf("America/New_York", "Asia/Tokyo", "Europe/London", "Australia/Sydney"),
            viewModel.zoneIds.value,
        )
        assertTrue(viewModel.moveCityBy("Asia/Tokyo", 1))
        assertEquals(ClockRepository.DEFAULT_WORLD_ZONE_IDS, viewModel.zoneIds.value)
        assertFalse(viewModel.moveCityBy("America/New_York", -1))
        assertFalse(viewModel.moveCityBy("Australia/Sydney", 5))
        assertFalse(viewModel.moveCityBy("Unknown/Zone", 1))
    }
}
