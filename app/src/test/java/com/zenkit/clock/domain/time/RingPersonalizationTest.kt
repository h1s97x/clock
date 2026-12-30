package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RingPersonalizationTest {
    @Test
    fun `custom fade duration scales the ramp and zero duration is instant`() {
        assertEquals(1f, RingVolume.at(0L, 0L, true, 1f))
        assertEquals(1f, RingVolume.at(1_000L, 0L, true, 1f))
        assertEquals(1f, RingVolume.at(1_000L, 5_000L, false, 1f))
        val quarter = RingVolume.at(1_250L, 5_000L, true, 1f)
        assertTrue(quarter > 0.15f && quarter < 1f)
        assertEquals(0.3625f, quarter, 0.001f)
        assertEquals(1f, RingVolume.at(5_000L, 5_000L, true, 1f))
        assertEquals(1f, RingVolume.at(9_999L, 5_000L, true, 1f))
        assertEquals(0f, RingVolume.at(0L, 5_000L, true, 0f))
    }

    @Test
    fun `new random ringtone and rapid vibration keys round trip`() {
        assertEquals(AlarmRingtone.RANDOM, AlarmRingtone.fromKey("random"))
        assertEquals(VibrateMode.RAPID, VibrateMode.fromKey("rapid"))
        assertEquals(4, ClockSettings.FADE_IN_OPTIONS.size)
        assertEquals(listOf(0, 5, 15, 30), ClockSettings.FADE_IN_OPTIONS)
        assertEquals(15, ClockSettings().fadeInSeconds)
        assertTrue(ClockSettings().fadeInEnabled)
        assertFalse(AlarmRingtone.RANDOM.key.isEmpty())
    }
}
