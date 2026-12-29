package com.zenkit.clock.worldclock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CityCatalogEdgeCaseTest {
    @Test
    fun `group letter prefers pinyin and falls back to name or hash`() {
        assertEquals("B", CityOption("x", "北京", "beijing").group)
        assertEquals("N", CityOption("x", "纽约", "niuyue").group)
        assertEquals("B", CityOption("x", "  beijing  ", "   ").group)
        assertEquals("#", CityOption("x", "北京", "").group)
        assertEquals("#", CityOption("x", "1号区", "").group)
        assertEquals("#", CityOption("x", "  ", "  ").group)
        assertEquals("#", CityOption("x", "", "").group)
        assertEquals("G", CityOption("x", "GMT+8", "gmt+8").group)
    }

    @Test
    fun `search trims and ignores case for pinyin names and zone ids`() {
        val byPinyin = CityCatalog.search("  niuyue ")
        assertEquals("America/New_York", byPinyin.first().zoneId)
        assertTrue(CityCatalog.search("NEW_YORK").any { it.zoneId == "America/New_York" })
        assertTrue(CityCatalog.search("NiUyUe").any { it.zoneId == "America/New_York" })
        assertTrue(CityCatalog.search("纽约").any { it.zoneId == "America/New_York" })
        assertTrue(CityCatalog.search("杨").isEmpty())
    }

    @Test
    fun `search excludes already selected zones`() {
        val excluded = setOf("America/New_York")
        assertTrue(CityCatalog.search("niuyue", excludeZoneIds = excluded).none { it.zoneId == "America/New_York" })
        assertTrue(CityCatalog.grouped("", excludeZoneIds = excluded).flatMap { it.cities }.none { it.zoneId == "America/New_York" })
    }

    @Test
    fun `grouped keeps alphabet order with hash last and drops empty sections`() {
        val groups = CityCatalog.grouped("")
        assertTrue(groups.isNotEmpty())
        val letters = groups.map { it.letter }
        assertEquals(letters.sortedWith(compareBy<String> { it == "#" }.thenBy { it }), letters)
        groups.forEach { group -> assertTrue(group.cities.isNotEmpty(), "empty group ${group.letter}") }
        assertTrue(groups.flatMap { it.cities }.any { it.zoneId == "Asia/Shanghai" })
    }

    @Test
    fun `grouped and search return empty when nothing matches or everything is excluded`() {
        assertTrue(CityCatalog.grouped("zzzzzzzz").isEmpty())
        assertTrue(CityCatalog.search("zzzzzzzz").isEmpty())
        val allZones = CityCatalog.cities.map { it.zoneId }.toSet()
        assertTrue(CityCatalog.grouped("", excludeZoneIds = allZones).isEmpty())
        assertTrue(CityCatalog.search("", excludeZoneIds = allZones).isEmpty())
    }

    @Test
    fun `display name maps curated cities and derives readable names for the rest`() {
        assertEquals("北京", CityCatalog.displayName("Asia/Shanghai"))
        assertEquals("东京", CityCatalog.displayName("Asia/Tokyo"))
        assertEquals("UTC", CityCatalog.displayName("UTC"))
        assertEquals("GMT+8", CityCatalog.displayName("Etc/GMT+8"))
        assertEquals("Some City", CityCatalog.displayName("Europe/Some_City"))
        assertEquals("Rio Gallegos", CityCatalog.displayName("America/Argentina/Rio_Gallegos"))
        assertEquals("Unknown", CityCatalog.displayName("Unknown"))
    }

    @Test
    fun `find returns curated entries and null for unmapped zones`() {
        val tokyo = assertNotNull(CityCatalog.find("Asia/Tokyo"))
        assertEquals("东京", tokyo.name)
        assertEquals("dongjing", tokyo.pinyin)
        assertEquals("D", tokyo.group)
        assertNull(CityCatalog.find("Not/AZone"))
        assertNull(CityCatalog.find(""))
        assertNotNull(CityCatalog.find("Asia/Shanghai"))
    }

    @Test
    fun `multi word fallback zones can be found by their pinyin initials`() {
        val multiWord = CityCatalog.cities.firstOrNull { CityCatalog.find(it.zoneId) == null && it.pinyin.contains(' ') }
        assertNotNull(multiWord, "Expected at least one unmapped multi-word zone id in the system tzdb")
        val initials = multiWord.pinyin.split(' ').filter { it.isNotEmpty() }.joinToString("") { it.take(1) }
        assertTrue(initials.length >= 2)
        assertTrue(CityCatalog.search(initials).any { it.zoneId == multiWord.zoneId })
        assertTrue(CityCatalog.search(multiWord.pinyin.uppercase()).any { it.zoneId == multiWord.zoneId })
    }

    @Test
    fun `every catalog entry has a usable name and group letter`() {
        assertTrue(CityCatalog.cities.isNotEmpty())
        CityCatalog.cities.forEach { city ->
            assertTrue(city.zoneId.isNotBlank())
            assertTrue(city.name.isNotBlank(), "blank name for ${city.zoneId}")
            assertTrue(city.group.length == 1, "bad group for ${city.zoneId}: ${city.group}")
        }
    }
}
