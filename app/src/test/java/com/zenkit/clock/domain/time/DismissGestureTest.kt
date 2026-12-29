package com.zenkit.clock.domain.time

import com.zenkit.clock.data.StateCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DismissGestureTest {
    @Test
    fun `dismiss mode keys round trip and unknown keys fall back to button`() {
        DismissMode.entries.forEach { mode ->
            assertEquals(mode, DismissMode.fromKey(mode.key))
        }
        assertEquals(DismissMode.BUTTON, DismissMode.fromKey("unknown"))
        assertEquals(DismissMode.SHAKE, DismissMode.fromKey("shake"))
        assertEquals(DismissMode.FLIP, DismissMode.fromKey("flip"))
    }

    @Test
    fun `shake and flip dismiss modes survive settings encoding`() {
        val shake = ClockSettings(dismissMode = DismissMode.SHAKE, ringDurationMinutes = 10, fadeInEnabled = false)
        assertEquals(shake, StateCodec.decodeSettings(StateCodec.encodeSettings(shake)))
        val flip = ClockSettings(dismissMode = DismissMode.FLIP, upcomingNotifyEnabled = false)
        assertEquals(flip, StateCodec.decodeSettings(StateCodec.encodeSettings(flip)))
    }

    @Test
    fun `shake triggers after three strong peaks inside the window`() {
        val detector = ShakeDetector()
        // 21 m/s² along z → ~11.2 m/s² above gravity, a clear shake peak.
        assertFalse(detector.onSample(0f, 0f, 9.8f, 0))
        assertFalse(detector.onSample(0f, 0f, 21f, 100))
        assertFalse(detector.onSample(0f, 0f, 9.8f, 250))
        assertFalse(detector.onSample(0f, 0f, 21f, 400))
        assertFalse(detector.onSample(0f, 0f, 9.8f, 550))
        assertTrue(detector.onSample(0f, 0f, 21f, 700))
    }

    @Test
    fun `shake ignores gentle movement and slow peaks outside the window`() {
        val detector = ShakeDetector()
        // 14 m/s² → ~4.2 m/s² above gravity, below the 9 m/s² threshold.
        repeat(5) { index ->
            assertFalse(detector.onSample(0f, 0f, 14f, 100L * index))
            assertFalse(detector.onSample(0f, 0f, 9.8f, 100L * index + 50))
        }
        // Peaks spaced 800ms apart never put three samples inside the 1200ms window.
        assertFalse(detector.onSample(0f, 0f, 21f, 1_000))
        assertFalse(detector.onSample(0f, 0f, 9.8f, 1_100))
        assertFalse(detector.onSample(0f, 0f, 21f, 1_800))
        assertFalse(detector.onSample(0f, 0f, 9.8f, 1_900))
        assertFalse(detector.onSample(0f, 0f, 21f, 2_600))
    }

    @Test
    fun `shake requires re-arming between peaks and can be reset`() {
        val detector = ShakeDetector()
        // Without dropping below half the threshold, a burst counts as a single peak.
        assertFalse(detector.onSample(0f, 0f, 22f, 100))
        assertFalse(detector.onSample(0f, 0f, 22f, 400))
        assertFalse(detector.onSample(0f, 0f, 22f, 700))
        detector.reset()
        assertFalse(detector.onSample(0f, 0f, 21f, 800))
        assertFalse(detector.onSample(0f, 0f, 9.8f, 950))
        assertFalse(detector.onSample(0f, 0f, 21f, 1_100))
        assertFalse(detector.onSample(0f, 0f, 9.8f, 1_250))
        assertTrue(detector.onSample(0f, 0f, 21f, 1_400))
    }

    @Test
    fun `flip triggers only after facing up then held face down`() {
        val detector = FlipDetector()
        assertFalse(detector.onSample(0f, 0f, 9.8f, 0))
        assertFalse(detector.onSample(0f, 0f, -9.8f, 100))
        assertFalse(detector.onSample(0f, 0f, -9.8f, 599))
        assertTrue(detector.onSample(0f, 0f, -9.8f, 600))
        // Once used, another flip needs a fresh face-up phase.
        assertFalse(detector.onSample(0f, 0f, -9.8f, 1_500))
        assertFalse(detector.onSample(0f, 0f, -9.8f, 2_000))
    }

    @Test
    fun `flip ignores face down without prior face up and interrupted gestures`() {
        val detector = FlipDetector()
        // Already face down: do not dismiss just by picking the phone out of a pocket.
        assertFalse(detector.onSample(0f, 0f, -9.8f, 0))
        assertFalse(detector.onSample(0f, 0f, -9.8f, 1_000))

        // Face up, then a brief face-down that returns upright before the hold completes.
        assertFalse(detector.onSample(0f, 0f, 9.8f, 1_100))
        assertFalse(detector.onSample(0f, 0f, -9.8f, 1_200))
        assertFalse(detector.onSample(0f, 0f, 9.8f, 1_400))
        assertFalse(detector.onSample(0f, 0f, -9.8f, 1_500))
        assertFalse(detector.onSample(0f, 0f, -9.8f, 1_900))
        assertTrue(detector.onSample(0f, 0f, -9.8f, 2_000))
    }
}
