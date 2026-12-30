package com.zenkit.clock.domain.time

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.data.StateCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThemeSettingsTest {
    @Test
    fun `new settings default to system theme without dynamic color or pure black`() {
        val defaults = ClockSettings()
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertFalse(defaults.dynamicColor)
        assertFalse(defaults.pureBlack)
    }

    @Test
    fun `settings round trip theme fields and legacy lines fall back to defaults`() {
        val custom = ClockSettings(
            themeMode = ThemeMode.DARK,
            dynamicColor = true,
            pureBlack = true,
        )
        assertEquals(custom, StateCodec.decodeSettings(StateCodec.encodeSettings(custom)))

        val legacy = StateCodec.decodeSettings("1|5|button|morning|1|1|15")
        assertEquals(ThemeMode.SYSTEM, legacy.themeMode)
        assertFalse(legacy.dynamicColor)
        assertFalse(legacy.pureBlack)

        val unknown = StateCodec.decodeSettings("1|5|button|morning|1|1|15|neon|1|1")
        assertEquals(ThemeMode.SYSTEM, unknown.themeMode)
        assertTrue(unknown.dynamicColor)
        assertTrue(unknown.pureBlack)
    }

    @Test
    fun `repository exposes settings changes including backup restore`() {
        val repository = ClockRepository(InMemoryKeyValueStore())
        val updated = ClockSettings(themeMode = ThemeMode.LIGHT, pureBlack = true)
        repository.saveSettings(updated)
        assertEquals(updated, repository.settings.value)

        val backup = repository.exportBackup()
        repository.saveSettings(ClockSettings())
        assertEquals(ThemeMode.SYSTEM, repository.settings.value.themeMode)
        assertTrue(repository.importBackup(backup))
        assertEquals(updated, repository.settings.value)
    }
}
