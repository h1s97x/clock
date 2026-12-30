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
    fun `font scale resolves presets or falls back to the system scale and round trips in settings`() {
        assertEquals(FontScale.SYSTEM, FontScale.fromKey(null))
        assertEquals(FontScale.SYSTEM, FontScale.fromKey("huge"))
        FontScale.entries.forEach { mode -> assertEquals(mode, FontScale.fromKey(mode.key)) }
        assertEquals(1.25f, FontScale.resolve(FontScale.SYSTEM, 1.25f))
        assertEquals(1.0f, FontScale.resolve(FontScale.STANDARD, 1.25f))
        assertEquals(1.15f, FontScale.resolve(FontScale.LARGE, 0.85f))
        assertEquals(1.3f, FontScale.resolve(FontScale.XLARGE, 1.0f))

        val custom = ClockSettings(fontScale = FontScale.XLARGE)
        assertEquals(custom, StateCodec.decodeSettings(StateCodec.encodeSettings(custom)))

        val legacyTenFields = StateCodec.decodeSettings(
            StateCodec.encodeSettings(ClockSettings(themeMode = ThemeMode.DARK, pureBlack = true))
                .split("|")
                .dropLast(1)
                .joinToString("|"),
        )
        assertEquals(ThemeMode.DARK, legacyTenFields.themeMode)
        assertTrue(legacyTenFields.pureBlack)
        assertEquals(FontScale.SYSTEM, legacyTenFields.fontScale)

        val unknown = StateCodec.decodeSettings("1|5|button|morning|1|1|15|dark|0|0|giant")
        assertEquals(FontScale.SYSTEM, unknown.fontScale)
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
