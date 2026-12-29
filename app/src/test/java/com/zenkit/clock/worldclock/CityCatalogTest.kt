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

    @Test
    fun `catalog covers the full system tzdb`() {
        assertEquals(ZoneId.getAvailableZoneIds().size, CityCatalog.cities.size)
        assertTrue(CityCatalog.cities.size > 500, "Expected the full tzdb catalog, got ${CityCatalog.cities.size}")
        assertTrue(CityCatalog.cities.any { it.zoneId == "Asia/Shanghai" && it.name == "北京" })
        assertTrue(CityCatalog.cities.any { it.zoneId == "Europe/London" && it.name == "伦敦" })
        assertTrue(CityCatalog.cities.any { it.zoneId == "Australia/Sydney" && it.name == "悉尼" })
    }

    @Test
    fun `groups are ordered A to Z with non letters last`() {
        val groups = CityCatalog.grouped("")
        assertTrue(groups.isNotEmpty())
        val letters = groups.map { it.letter }
        val expectedOrder = letters.sortedWith(compareBy<String> { it == "#" }.thenBy { it })
        assertEquals(expectedOrder, letters)
        assertEquals("#", letters.lastOrNull { it == "#" } ?: "#")
        // Every city lands in exactly one group and preserves its computed initial.
        groups.forEach { group ->
            assertTrue(group.cities.isNotEmpty())
            group.cities.forEach { city -> assertEquals(group.letter, city.group) }
        }
        assertEquals(CityCatalog.cities.size, groups.sumOf { it.cities.size })
    }

    @Test
    fun `search matches pinyin initial prefix and chinese city of mapped small zones`() {
        assertTrue(CityCatalog.search("东京").any { it.zoneId == "Asia/Tokyo" })
        assertTrue(CityCatalog.search("dongjing").any { it.zoneId == "Asia/Tokyo" })
        assertTrue(CityCatalog.search("karachi").any { it.zoneId == "Asia/Karachi" })
        assertTrue(CityCatalog.search("卡拉奇").any { it.zoneId == "Asia/Karachi" })
        assertTrue(CityCatalog.grouped("东京").single().letter == "D")
        assertFalse(CityCatalog.search("no-such-zone-xyz").isNotEmpty())
    }

    @Test
    fun `fallback entries use readable tail names and lowercase pinyin`() {
        val unmapped = CityCatalog.cities.filter { CityCatalog.find(it.zoneId) == null }
        assertTrue(unmapped.isNotEmpty())
        unmapped.forEach { city ->
            assertFalse(city.name.contains('_'))
            assertFalse(city.name.contains('/'))
            assertEquals(city.name.lowercase(), city.pinyin)
        }
    }
}
