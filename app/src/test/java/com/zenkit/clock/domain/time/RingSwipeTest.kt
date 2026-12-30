package com.zenkit.clock.domain.time

import kotlin.test.Test
import kotlin.test.assertEquals

class RingSwipeTest {
    private val width = 1000f

    @Test
    fun `drag past the width fraction dismisses to the right and snoozes to the left`() {
        assertEquals(
            RingSwipeAction.DISMISS,
            RingSwipe.action(dragX = 320f, velocityX = 0f, widthPx = width, canSnooze = true),
        )
        assertEquals(
            RingSwipeAction.SNOOZE,
            RingSwipe.action(dragX = -320f, velocityX = 0f, widthPx = width, canSnooze = true),
        )
        assertEquals(
            RingSwipeAction.DISMISS,
            RingSwipe.action(dragX = 700f, velocityX = -5000f, widthPx = width, canSnooze = false),
        )
    }

    @Test
    fun `short slow drags and taps never trigger an action`() {
        assertEquals(RingSwipeAction.NONE, RingSwipe.action(0f, 0f, width, canSnooze = true))
        assertEquals(RingSwipeAction.NONE, RingSwipe.action(319f, 300f, width, canSnooze = true))
        assertEquals(RingSwipeAction.NONE, RingSwipe.action(-319f, -300f, width, canSnooze = true))
        assertEquals(RingSwipeAction.NONE, RingSwipe.action(10f, 0f, width, canSnooze = true))
        assertEquals(RingSwipeAction.NONE, RingSwipe.action(-10f, 0f, width, canSnooze = true))
    }

    @Test
    fun `left swipe never snoozes when snooze is exhausted`() {
        assertEquals(
            RingSwipeAction.NONE,
            RingSwipe.action(dragX = -600f, velocityX = -4000f, widthPx = width, canSnooze = false),
        )
        assertEquals(
            RingSwipeAction.NONE,
            RingSwipe.action(dragX = -320f, velocityX = 0f, widthPx = width, canSnooze = false),
        )
    }

    @Test
    fun `quick flicks trigger once they pass the minimum distance in the same direction`() {
        assertEquals(
            RingSwipeAction.DISMISS,
            RingSwipe.action(dragX = 120f, velocityX = 900f, widthPx = width, canSnooze = true),
        )
        assertEquals(
            RingSwipeAction.SNOOZE,
            RingSwipe.action(dragX = -120f, velocityX = -900f, widthPx = width, canSnooze = true),
        )
        // Fast flick but barely moved: ignored to avoid accidental dismissal.
        assertEquals(
            RingSwipeAction.NONE,
            RingSwipe.action(dragX = 60f, velocityX = 5000f, widthPx = width, canSnooze = true),
        )
        // Velocity opposite to drag direction does not help.
        assertEquals(
            RingSwipeAction.NONE,
            RingSwipe.action(dragX = 150f, velocityX = -4000f, widthPx = width, canSnooze = true),
        )
        assertEquals(
            RingSwipeAction.NONE,
            RingSwipe.action(dragX = -150f, velocityX = 4000f, widthPx = width, canSnooze = true),
        )
        // Slightly below the fling velocity threshold keeps waiting for the distance threshold.
        assertEquals(
            RingSwipeAction.NONE,
            RingSwipe.action(dragX = 200f, velocityX = 899f, widthPx = width, canSnooze = true),
        )
        assertEquals(
            RingSwipeAction.NONE,
            RingSwipe.action(dragX = -200f, velocityX = -899f, widthPx = width, canSnooze = true),
        )
    }

    @Test
    fun `missing width disables swipe decisions`() {
        assertEquals(RingSwipeAction.NONE, RingSwipe.action(9999f, 9999f, 0f, canSnooze = true))
        assertEquals(RingSwipeAction.NONE, RingSwipe.action(-9999f, -9999f, -10f, canSnooze = true))
    }

    @Test
    fun `translation resists only swipes toward a blocked snooze action`() {
        assertEquals(250f, RingSwipe.translate(250f, canSnooze = false))
        assertEquals(250f, RingSwipe.translate(250f, canSnooze = true))
        assertEquals(-250f, RingSwipe.translate(-250f, canSnooze = true))
        assertEquals(-250f * RingSwipe.BLOCKED_RESISTANCE, RingSwipe.translate(-250f, canSnooze = false))
        assertEquals(0f, RingSwipe.translate(0f, canSnooze = false))
    }
}
