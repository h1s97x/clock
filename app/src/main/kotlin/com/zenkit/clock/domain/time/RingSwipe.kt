package com.zenkit.clock.domain.time

/** Outcome of releasing a horizontal swipe on the alarm ring screen. */
enum class RingSwipeAction { NONE, SNOOZE, DISMISS }

/**
 * Pure gesture decision for the ring screen: swipe left to snooze, swipe right to dismiss.
 * Thresholds are expressed as fractions of the screen width plus a minimum fling velocity so
 * both slow full-width drags and quick flicks work, while taps and short jitters never trigger.
 */
object RingSwipe {
    const val TRIGGER_FRACTION = 0.32f
    const val FLING_MIN_FRACTION = 0.12f
    const val FLING_VELOCITY_PX_PER_SEC = 900f
    const val BLOCKED_RESISTANCE = 0.22f

    fun action(
        dragX: Float,
        velocityX: Float,
        widthPx: Float,
        canSnooze: Boolean,
    ): RingSwipeAction {
        if (widthPx <= 0f) return RingSwipeAction.NONE
        val threshold = widthPx * TRIGGER_FRACTION
        val flingMin = widthPx * FLING_MIN_FRACTION
        val dismissed = dragX >= threshold || (velocityX >= FLING_VELOCITY_PX_PER_SEC && dragX >= flingMin)
        if (dismissed) return RingSwipeAction.DISMISS
        val snoozed = dragX <= -threshold || (velocityX <= -FLING_VELOCITY_PX_PER_SEC && dragX <= -flingMin)
        return if (snoozed && canSnooze) RingSwipeAction.SNOOZE else RingSwipeAction.NONE
    }

    /** Visual translation for [dragX]: swiping toward a blocked action (snooze disabled) meets resistance. */
    fun translate(dragX: Float, canSnooze: Boolean): Float =
        if (!canSnooze && dragX < 0f) dragX * BLOCKED_RESISTANCE else dragX
}
