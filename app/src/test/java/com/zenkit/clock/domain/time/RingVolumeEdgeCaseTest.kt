package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RingVolumeEdgeCaseTest {
    private val eps = 1e-4f

    @Test
    fun `fade in targets above one are clamped before ramping`() {
        assertEquals(0.15f, RingVolume.at(0, fadeIn = true, target = 2f), eps)
        assertEquals(0.15f + 0.85f * 0.5f, RingVolume.at(15_000, fadeIn = true, target = 2f), eps)
        assertEquals(1f, RingVolume.at(30_000, fadeIn = true, target = 2f), eps)
    }

    @Test
    fun `fade in with non positive target stays silent`() {
        assertEquals(0f, RingVolume.at(0, fadeIn = true, target = 0f), eps)
        assertEquals(0f, RingVolume.at(15_000, fadeIn = true, target = -1f), eps)
        assertEquals(0f, RingVolume.at(30_000, fadeIn = true, target = -1f), eps)
    }

    @Test
    fun `ramp rises monotonically and reaches the target at the fade duration`() {
        var previous = -1f
        for (elapsed in 0..31_000 step 1_000) {
            val volume = RingVolume.at(elapsed.toLong(), fadeIn = true, target = 0.8f)
            assertTrue(volume >= previous, "volume dropped at $elapsed: $volume < $previous")
            assertTrue(volume in 0.8f * 0.15f - eps..0.8f + eps)
            previous = volume
        }
        assertEquals(0.8f, RingVolume.at(RingVolume.FADE_DURATION_MILLIS - 1, fadeIn = true, target = 0.8f), 0.01f)
        assertEquals(0.8f, RingVolume.at(RingVolume.FADE_DURATION_MILLIS, fadeIn = true, target = 0.8f), eps)
    }

    @Test
    fun `without fade in the target is returned immediately including negative elapsed`() {
        assertEquals(0.42f, RingVolume.at(-10_000, fadeIn = false, target = 0.42f), eps)
        assertEquals(1f, RingVolume.at(0, fadeIn = false, target = 1f), eps)
        assertEquals(0f, RingVolume.at(0, fadeIn = false, target = 0f), eps)
    }
}
