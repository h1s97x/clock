package com.zenkit.clock.data

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ClockRepositoryEdgeCaseTest {
    @Test
    fun `world zone ids are trimmed de-duplicated and filtered on load`() {
        val store = InMemoryKeyValueStore()
        store.putString(
            ClockRepository.KEY_WORLD_ZONES,
            "  Asia/Tokyo  \n\nAsia/Tokyo\nNot/AZone\n  Europe/Paris \r\nGMT+8\nGMT+08:00\n",
        )
        val repository = ClockRepository(store)
        assertEquals(listOf("Asia/Tokyo", "Europe/Paris", "GMT+08:00"), repository.loadWorldZoneIds())

        repository.saveWorldZoneIds(listOf(" Asia/Tokyo ", "", "Europe/Paris", "Asia/Tokyo"))
        assertEquals("Asia/Tokyo\nEurope/Paris", store.getString(ClockRepository.KEY_WORLD_ZONES))
    }

    @Test
    fun `world base zone trims whitespace rejects unknown ids and supports clearing`() {
        val store = InMemoryKeyValueStore()
        val repository = ClockRepository(store)
        assertNull(repository.loadWorldBaseZoneId())

        store.putString(ClockRepository.KEY_WORLD_BASE_ZONE, "  Asia/Tokyo \n")
        assertEquals("Asia/Tokyo", repository.loadWorldBaseZoneId())

        store.putString(ClockRepository.KEY_WORLD_BASE_ZONE, "Not/AZone")
        assertNull(repository.loadWorldBaseZoneId())

        store.putString(ClockRepository.KEY_WORLD_BASE_ZONE, "   ")
        assertNull(repository.loadWorldBaseZoneId())

        repository.saveWorldBaseZoneId("  Europe/Berlin ")
        assertEquals("Europe/Berlin", repository.loadWorldBaseZoneId())

        repository.saveWorldBaseZoneId(null)
        assertEquals("", store.getString(ClockRepository.KEY_WORLD_BASE_ZONE))
        assertNull(repository.loadWorldBaseZoneId())
    }

    @Test
    fun `ringtone references are trimmed and blank values collapse to null`() {
        val store = InMemoryKeyValueStore()
        val repository = ClockRepository(store)

        store.putString(ClockRepository.KEY_CUSTOM_RINGTONE_NAME, "  清晨  ")
        store.putString(ClockRepository.KEY_CUSTOM_RINGTONE_URI, "  content://audio/1  ")
        store.putString(ClockRepository.KEY_SYSTEM_RINGTONE_URI, "   ")
        store.putString(ClockRepository.KEY_SYSTEM_RINGTONE_NAME, "   ")
        assertEquals("清晨", repository.loadCustomRingtoneName())
        assertEquals("content://audio/1", repository.loadCustomRingtoneUri())
        assertNull(repository.loadSystemRingtoneUri())
        assertNull(repository.loadSystemRingtoneName())

        repository.saveSystemRingtone("  content://system/2  ", "  来电  ")
        assertEquals("content://system/2", repository.loadSystemRingtoneUri())
        assertEquals("来电", repository.loadSystemRingtoneName())

        repository.saveSystemRingtone(null, null)
        assertNull(repository.loadSystemRingtoneUri())
        assertNull(repository.loadSystemRingtoneName())

        repository.saveCustomRingtoneName("   ")
        repository.saveCustomRingtoneUri("  ")
        assertNull(repository.loadCustomRingtoneName())
        assertNull(repository.loadCustomRingtoneUri())
    }

    @Test
    fun `custom holiday data ignores blank text and trims names until cleared`() {
        val store = InMemoryKeyValueStore()
        val repository = ClockRepository(store)

        repository.saveCustomHolidayData("2026-01-01 休", "  我的假期  ")
        assertEquals("2026-01-01 休", repository.loadCustomHolidayText())
        assertEquals("我的假期", repository.loadCustomHolidayName())

        store.putString(ClockRepository.KEY_CUSTOM_HOLIDAY_TEXT, "   \n ")
        store.putString(ClockRepository.KEY_CUSTOM_HOLIDAY_NAME, "   ")
        assertNull(repository.loadCustomHolidayText())
        assertNull(repository.loadCustomHolidayName())

        repository.saveCustomHolidayData("2026-01-01 休", "我的假期")
        repository.clearCustomHolidayData()
        assertNull(repository.loadCustomHolidayText())
        assertNull(repository.loadCustomHolidayName())
    }

    @Test
    fun `loading custom holiday calendar parses valid data and clears malformed records`() {
        val store = InMemoryKeyValueStore()
        val repository = ClockRepository(store)
        assertNull(repository.loadCustomHolidayCalendar())

        repository.saveCustomHolidayData("2027-01-01 休\n2027-01-02 班", "  2027  ")
        val calendar = repository.loadCustomHolidayCalendar()
        assertNotNull(calendar)
        assertTrue(calendar.isHoliday(LocalDate.of(2027, 1, 1)))
        assertTrue(calendar.isMakeupWorkday(LocalDate.of(2027, 1, 2)))
        assertEquals("2027", repository.loadCustomHolidayName())

        store.putString(ClockRepository.KEY_CUSTOM_HOLIDAY_TEXT, "not a holiday file")
        store.putString(ClockRepository.KEY_CUSTOM_HOLIDAY_NAME, "坏文件")
        assertNull(repository.loadCustomHolidayCalendar())
        assertNull(repository.loadCustomHolidayText())
        assertNull(repository.loadCustomHolidayName())
        assertEquals("", store.getString(ClockRepository.KEY_CUSTOM_HOLIDAY_TEXT))
    }
}
