package com.zenkit.clock.worldclock

import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CityCatalogTest {
    @Test
    fun `all preset cities resolve to valid IANA zones`() {
        assertTrue(CityCatalog.cities.size >= 20)
        CityCatalog.cities.forEach { city ->
            val zone = runCatching { ZoneId.of(city.zoneId) }.getOrNull()
            assertNotNull(zone, "Invalid zone: ${city.zoneId}")
            assertTrue(city.name.isNotBlank())
            assertEquals(city.zoneId, zone.id)
        }
        val ids = CityCatalog.cities.map { it.zoneId }
        assertEquals(ids.size, ids.distinct().size, "Duplicate zone ids in catalog")
    }

    @Test
    fun `search matches chinese name zone id and pinyin`() {
        assertTrue(CityCatalog.search("纽约").any { it.zoneId == "America/New_York" })
        assertTrue(CityCatalog.search("new_york").any { it.zoneId == "America/New_York" })
        assertTrue(CityCatalog.search("niuyue").any { it.zoneId == "America/New_York" })
        assertTrue(CityCatalog.search("  ").size == CityCatalog.cities.size)
    }

    @Test
    fun `search excludes already added zones`() {
        val added = setOf("Asia/Tokyo", "Europe/London")
        val results = CityCatalog.search("", added)
        assertFalse(results.any { it.zoneId in added })
        assertEquals(CityCatalog.cities.size - added.size, results.size)
    }

    @Test
    fun `display name falls back to zone id tail`() {
        assertEquals("纽约", CityCatalog.displayName("America/New_York"))
        assertEquals("Some City", CityCatalog.displayName("Europe/Some_City"))
    }
}
