package com.zenkit.clock.worldclock

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WorldClockViewModelEdgeCaseTest {
    private val defaults = ClockRepository.DEFAULT_WORLD_ZONE_IDS

    @Test
    fun `move city clamps targets outside the list bounds`() {
        val store = InMemoryKeyValueStore()
        val viewModel = WorldClockViewModel(ClockRepository(store))
        assertTrue(viewModel.moveCity(0, 99))
        assertEquals(defaults.drop(1) + defaults.first(), viewModel.zoneIds.value)
        assertEquals(viewModel.zoneIds.value, ClockRepository(store).loadWorldZoneIds())
    }

    @Test
    fun `move city clamps negative targets to the front`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        assertTrue(viewModel.moveCity(defaults.lastIndex, -5))
        assertEquals(listOf(defaults.last()) + defaults.dropLast(1), viewModel.zoneIds.value)
    }

    @Test
    fun `move city rejects out of range source and no-op moves`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        val original = viewModel.zoneIds.value
        assertFalse(viewModel.moveCity(-1, 0))
        assertFalse(viewModel.moveCity(original.size, 0))
        assertFalse(viewModel.moveCity(2, 2))
        assertEquals(original, viewModel.zoneIds.value)
    }

    @Test
    fun `move city by delta handles unknown zones zero delta and large jumps`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        val original = viewModel.zoneIds.value
        assertFalse(viewModel.moveCityBy("Unknown/Zone", 1))
        assertFalse(viewModel.moveCityBy(original[1], 0))
        assertEquals(original, viewModel.zoneIds.value)

        assertTrue(viewModel.moveCityBy(original[2], -99))
        assertEquals(listOf(original[2], original[0], original[1], original[3]), viewModel.zoneIds.value)

        assertTrue(viewModel.moveCityBy(original[2], 99))
        assertEquals(listOf(original[0], original[1], original[3], original[2]), viewModel.zoneIds.value)
    }

    @Test
    fun `move city by extreme delta clamps instead of overflowing the index`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        val original = viewModel.zoneIds.value
        assertTrue(viewModel.moveCityBy(original[1], Int.MAX_VALUE))
        assertEquals(listOf(original[0], original[2], original[3], original[1]), viewModel.zoneIds.value)
        assertFalse(viewModel.moveCityBy(original[1], Int.MAX_VALUE))
        assertTrue(viewModel.moveCityBy(original[2], Int.MIN_VALUE))
        assertEquals(listOf(original[2], original[0], original[3], original[1]), viewModel.zoneIds.value)
    }

    @Test
    fun `base zone trims valid values rejects unknown ids and persists`() {
        val store = InMemoryKeyValueStore()
        val viewModel = WorldClockViewModel(ClockRepository(store))
        assertNull(viewModel.baseZoneId.value)

        assertTrue(viewModel.setBaseZoneId("  Asia/Tokyo  "))
        assertEquals("Asia/Tokyo", viewModel.baseZoneId.value)
        assertEquals("Asia/Tokyo", ClockRepository(store).loadWorldBaseZoneId())
        assertEquals("Asia/Tokyo", WorldClockViewModel(ClockRepository(store)).baseZoneId.value)

        assertFalse(viewModel.setBaseZoneId("Not/AZone"))
        assertFalse(viewModel.setBaseZoneId("/"))
        assertEquals("Asia/Tokyo", viewModel.baseZoneId.value)
    }

    @Test
    fun `blank or null base zone clears the override and follows the system again`() {
        val store = InMemoryKeyValueStore()
        val viewModel = WorldClockViewModel(ClockRepository(store))
        assertTrue(viewModel.setBaseZoneId("Europe/Paris"))
        assertEquals("Europe/Paris", viewModel.baseZoneId.value)

        assertTrue(viewModel.setBaseZoneId("   "))
        assertNull(viewModel.baseZoneId.value)
        assertNull(ClockRepository(store).loadWorldBaseZoneId())
        assertNull(WorldClockViewModel(ClockRepository(store)).baseZoneId.value)

        assertTrue(viewModel.setBaseZoneId("America/New_York"))
        assertTrue(viewModel.setBaseZoneId(null))
        assertNull(viewModel.baseZoneId.value)
        assertNull(ClockRepository(store).loadWorldBaseZoneId())
    }

    @Test
    fun `add city normalizes padded ids and rejects blank or invalid ones`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        val original = viewModel.zoneIds.value
        viewModel.addCity(" Asia/Shanghai ")
        viewModel.addCity("   ")
        viewModel.addCity("Etc/Not_A_Real_Zone")
        assertEquals(original + "Asia/Shanghai", viewModel.zoneIds.value)
    }

    @Test
    fun `clearing all cities and adding a new one persists the fresh list`() {
        val store = InMemoryKeyValueStore()
        val viewModel = WorldClockViewModel(ClockRepository(store))
        viewModel.zoneIds.value.forEach(viewModel::removeCity)
        assertTrue(viewModel.zoneIds.value.isEmpty())

        viewModel.addCity("Asia/Tokyo")
        assertEquals(listOf("Asia/Tokyo"), viewModel.zoneIds.value)
        assertEquals(listOf("Asia/Tokyo"), ClockRepository(store).loadWorldZoneIds())

        viewModel.removeCity("Asia/Tokyo")
        assertTrue(viewModel.zoneIds.value.isEmpty())
        assertTrue(ClockRepository(store).loadWorldZoneIds().isEmpty())
    }

    @Test
    fun `city management trims zone ids and ignores blank or duplicate inputs`() {
        val store = InMemoryKeyValueStore()
        val viewModel = WorldClockViewModel(ClockRepository(store))
        val initial = viewModel.zoneIds.value

        viewModel.addCity("   ")
        viewModel.addCity("  Europe/Berlin  ")
        assertEquals("Europe/Berlin", viewModel.zoneIds.value.last())
        assertEquals(initial + "Europe/Berlin", viewModel.zoneIds.value)

        viewModel.addCity(" Europe/Berlin ")
        assertEquals(initial.size + 1, viewModel.zoneIds.value.size)

        assertTrue(viewModel.moveCityBy(" Europe/Berlin ", -1))
        assertEquals("Europe/Berlin", viewModel.zoneIds.value[initial.lastIndex])
        assertFalse(viewModel.moveCityBy(" Europe/Berlin ", 0))

        viewModel.removeCity(" Europe/Berlin ")
        assertEquals(initial, viewModel.zoneIds.value)
        assertEquals(initial, ClockRepository(store).loadWorldZoneIds())
    }

    @Test
    fun `zone ids are canonicalized so equivalent spellings cannot be added twice`() {
        val viewModel = WorldClockViewModel(ClockRepository(InMemoryKeyValueStore()))
        val original = viewModel.zoneIds.value

        viewModel.addCity("GMT+8")
        viewModel.addCity(" GMT+08:00 ")
        assertEquals(original + "GMT+08:00", viewModel.zoneIds.value)

        assertTrue(viewModel.moveCityBy("GMT+8", -1))
        assertEquals("GMT+08:00", viewModel.zoneIds.value[original.lastIndex])

        viewModel.removeCity("GMT+8")
        assertEquals(original, viewModel.zoneIds.value)
    }
}
