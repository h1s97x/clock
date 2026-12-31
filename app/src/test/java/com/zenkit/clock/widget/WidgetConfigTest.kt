package com.zenkit.clock.widget

import com.zenkit.clock.domain.time.ThemeMode
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WidgetConfigTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millis(text: String): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `clock widget config round trips and falls back on missing or unknown fields`() {
        assertEquals(ClockWidgetConfig(), ClockWidgetConfigCodec.decode(null))
        assertEquals(ClockWidgetConfig(), ClockWidgetConfigCodec.decode("2|analog|dark|1"))
        assertEquals(WidgetClockStyle.DIGITAL, ClockWidgetConfigCodec.decode("1|huge|neon|0").style)
        assertEquals(WidgetTheme.SYSTEM, ClockWidgetConfigCodec.decode("1|huge|neon|0").theme)
        assertFalse(ClockWidgetConfigCodec.decode("1|huge|neon|0").showSeconds)

        val configs = listOf(
            ClockWidgetConfig(WidgetClockStyle.DIGITAL, WidgetTheme.SYSTEM, showSeconds = false),
            ClockWidgetConfig(WidgetClockStyle.DIGITAL, WidgetTheme.LIGHT, showSeconds = true),
            ClockWidgetConfig(WidgetClockStyle.ANALOG, WidgetTheme.DARK, showSeconds = false),
            ClockWidgetConfig(WidgetClockStyle.ANALOG, WidgetTheme.FOLLOW_APP, showSeconds = true),
        )
        configs.forEach { config ->
            assertEquals(config, ClockWidgetConfigCodec.decode(ClockWidgetConfigCodec.encode(config)))
        }
    }

    @Test
    fun `widget theme resolves system follow app light and dark choices`() {
        assertTrue(WidgetTheme.resolveDark(WidgetTheme.SYSTEM, systemDark = true, appTheme = ThemeMode.LIGHT))
        assertFalse(WidgetTheme.resolveDark(WidgetTheme.SYSTEM, systemDark = false, appTheme = ThemeMode.DARK))
        assertTrue(WidgetTheme.resolveDark(WidgetTheme.FOLLOW_APP, systemDark = false, appTheme = ThemeMode.DARK))
        assertFalse(WidgetTheme.resolveDark(WidgetTheme.FOLLOW_APP, systemDark = true, appTheme = ThemeMode.LIGHT))
        assertTrue(WidgetTheme.resolveDark(WidgetTheme.FOLLOW_APP, systemDark = true, appTheme = ThemeMode.SYSTEM))
        assertFalse(WidgetTheme.resolveDark(WidgetTheme.FOLLOW_APP, systemDark = false, appTheme = ThemeMode.SYSTEM))
        assertFalse(WidgetTheme.resolveDark(WidgetTheme.LIGHT, systemDark = true, appTheme = ThemeMode.DARK))
        assertTrue(WidgetTheme.resolveDark(WidgetTheme.DARK, systemDark = false, appTheme = ThemeMode.LIGHT))
    }

    @Test
    fun `analog clock hands follow hours minutes and seconds`() {
        val digits = ClockWidgetText.clockHands(millis("2026-12-29T00:00:00"), zone)
        assertEquals(0f, digits.hourDegrees, 0.001f)
        assertEquals(0f, digits.minuteDegrees, 0.001f)
        assertEquals(0f, digits.secondDegrees, 0.001f)

        val afternoon = ClockWidgetText.clockHands(millis("2026-12-29T15:30:15"), zone)
        assertEquals(105.125f, afternoon.hourDegrees, 0.001f)
        assertEquals(181.5f, afternoon.minuteDegrees, 0.001f)
        assertEquals(90f, afternoon.secondDegrees, 0.001f)
    }
}
