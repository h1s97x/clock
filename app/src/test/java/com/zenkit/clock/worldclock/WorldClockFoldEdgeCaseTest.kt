package com.zenkit.clock.worldclock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorldClockFoldEdgeCaseTest {
    private val eps = 1e-4f

    @Test
    fun `collapse fraction clamps scroll positions to zero and one`() {
        assertEquals(0f, dialCollapseFraction(100, restOffsetPx = 100f, rangePx = 180f), eps)
        assertEquals(0f, dialCollapseFraction(150, restOffsetPx = 100f, rangePx = 180f), eps)
        assertEquals(0.5f, dialCollapseFraction(10, restOffsetPx = 100f, rangePx = 180f), eps)
        assertEquals(1f, dialCollapseFraction(-80, restOffsetPx = 100f, rangePx = 180f), eps)
        assertEquals(1f, dialCollapseFraction(-500, restOffsetPx = 100f, rangePx = 180f), eps)
    }

    @Test
    fun `missing or invalid geometry degrades safely`() {
        assertEquals(1f, dialCollapseFraction(null, restOffsetPx = 100f, rangePx = 180f), eps)
        assertEquals(0f, dialCollapseFraction(null, restOffsetPx = 0f, rangePx = 180f), eps)
        assertEquals(0f, dialCollapseFraction(null, restOffsetPx = -10f, rangePx = 180f), eps)
        assertEquals(0f, dialCollapseFraction(50, restOffsetPx = 100f, rangePx = 0f), eps)
        assertEquals(0f, dialCollapseFraction(50, restOffsetPx = 100f, rangePx = -5f), eps)
        assertEquals(0f, dialCollapseFraction(null, restOffsetPx = 0f, rangePx = 0f), eps)
    }

    @Test
    fun `analog dial alpha fades out early and clamps progress`() {
        assertEquals(1f, analogDialAlpha(-1f), eps)
        assertEquals(1f, analogDialAlpha(0f), eps)
        assertEquals(0.15f, analogDialAlpha(0.5f), eps)
        assertEquals(0f, analogDialAlpha(0.6f), eps)
        assertEquals(0f, analogDialAlpha(2f), eps)
    }

    @Test
    fun `digital dial alpha fades in between zero point two eight and zero point eight`() {
        assertEquals(0f, digitalDialAlpha(-1f), eps)
        assertEquals(0f, digitalDialAlpha(0.28f), eps)
        assertEquals(0.5f, digitalDialAlpha(0.54f), eps)
        assertEquals(1f, digitalDialAlpha(0.8f), eps)
        assertEquals(1f, digitalDialAlpha(2f), eps)
    }

    @Test
    fun `caption fades out quickly and folded header fades in near the end`() {
        assertEquals(1f, dialCaptionAlpha(-0.5f), eps)
        assertEquals(1f, dialCaptionAlpha(0f), eps)
        assertEquals(0.45f, dialCaptionAlpha(0.25f), eps)
        assertEquals(0f, dialCaptionAlpha(0.5f), eps)
        assertEquals(0f, foldedHeaderAlpha(0f), eps)
        assertEquals(0f, foldedHeaderAlpha(0.55f), eps)
        assertEquals(0.5f, foldedHeaderAlpha(0.725f), eps)
        assertEquals(1f, foldedHeaderAlpha(0.9f), eps)
        assertEquals(1f, foldedHeaderAlpha(2f), eps)
    }

    @Test
    fun `collapse range constant is positive so the fold animation has room to run`() {
        assertTrue(DIAL_COLLAPSE_RANGE_DP > 0f)
    }
}
