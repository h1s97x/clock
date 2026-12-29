package com.zenkit.clock.worldclock

/** Distance (dp) the dial item must travel up before the fold animation completes. */
internal const val DIAL_COLLAPSE_RANGE_DP = 180f

/**
 * Maps the screen-space offset of the dial item to a 0..1 fold progress.
 * [restOffsetPx] is the offset captured when the list is at rest (before any scroll);
 * a null [dialOffsetPx] (item scrolled off-screen) counts as fully collapsed.
 */
internal fun dialCollapseFraction(
    dialOffsetPx: Int?,
    restOffsetPx: Float,
    rangePx: Float,
): Float {
    if (restOffsetPx <= 0f || rangePx <= 0f) return 0f
    if (dialOffsetPx == null) return 1f
    return ((restOffsetPx - dialOffsetPx) / rangePx).coerceIn(0f, 1f)
}

/** Analog dial fades and shrinks early in the fold. */
internal fun analogDialAlpha(progress: Float): Float = (1f - progress * 1.7f).coerceIn(0f, 1f)

/** Digital readout fades in as the analog dial leaves. */
internal fun digitalDialAlpha(progress: Float): Float = ((progress - 0.28f) / 0.52f).coerceIn(0f, 1f)

/** Caption and base-zone button fade out quickly once folding starts. */
internal fun dialCaptionAlpha(progress: Float): Float = (1f - progress * 2.2f).coerceIn(0f, 1f)

/** Compact pinned top header appears near the end of the fold. */
internal fun foldedHeaderAlpha(progress: Float): Float = ((progress - 0.55f) / 0.35f).coerceIn(0f, 1f)
