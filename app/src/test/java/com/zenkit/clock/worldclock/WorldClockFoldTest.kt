package com.zenkit.clock.worldclock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorldClockFoldTest {
    @Test
    fun `fraction is zero at rest and one once scrolled past the range`() {
        assertEquals(0f, dialCollapseFraction(240, 240f, 600f))
        assertEquals(0f, dialCollapseFraction(300, 240f, 600f))
        assertEquals(0.5f, dialCollapseFraction(-60, 240f, 600f), 0.0001f)
        assertEquals(1f, dialCollapseFraction(-360, 240f, 600f))
        assertEquals(1f, dialCollapseFraction(-900, 240f, 600f))
    }

    @Test
    fun `missing dial counts as collapsed only after rest offset is known`() {
        assertEquals(0f, dialCollapseFraction(null, -1f, 600f))
        assertEquals(0f, dialCollapseFraction(240, 0f, 600f))
        assertEquals(1f, dialCollapseFraction(null, 240f, 600f))
        assertEquals(0f, dialCollapseFraction(240, 240f, 0f))
    }

    @Test
    fun `visual curves fade the analog dial before the digital readout and header finish`() {
        assertEquals(1f, analogDialAlpha(0f))
        assertEquals(0f, analogDialAlpha(1f))
        assertEquals(0f, digitalDialAlpha(0f))
        assertEquals(0f, digitalDialAlpha(0.28f))
        assertEquals(1f, digitalDialAlpha(0.9f))
        assertEquals(1f, dialCaptionAlpha(0f))
        assertEquals(0f, dialCaptionAlpha(0.5f))
        assertEquals(0f, foldedHeaderAlpha(0.5f))
        assertEquals(1f, foldedHeaderAlpha(0.95f))
        // Values stay clamped and monotonic mid-fold.
        val samples = (0..10).map { it / 10f }
        samples.forEach { p ->
            assertTrue(analogDialAlpha(p) in 0f..1f)
            assertTrue(digitalDialAlpha(p) in 0f..1f)
            assertTrue(foldedHeaderAlpha(p) in 0f..1f)
        }
        for (i in 1..samples.size - 1) {
            assertTrue(analogDialAlpha(samples[i]) <= analogDialAlpha(samples[i - 1]))
            assertTrue(digitalDialAlpha(samples[i]) >= digitalDialAlpha(samples[i - 1]))
            assertTrue(foldedHeaderAlpha(samples[i]) >= foldedHeaderAlpha(samples[i - 1]))
        }
    }
}
