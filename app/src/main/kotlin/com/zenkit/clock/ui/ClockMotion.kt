package com.zenkit.clock.ui

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role

/** Shared motion tokens so every screen eases the same way. */
object ClockMotion {
    const val FAST_MS = 150
    const val MEDIUM_MS = 260
    const val SLOW_MS = 420
    const val EMPHASIZED_MS = 520

    fun <T> spatialSpring(dampingRatio: Float = 0.78f, stiffness: Float = 420f) =
        spring<T>(dampingRatio = dampingRatio, stiffness = stiffness)

    val bouncySpring = spring<Float>(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
}

enum class ClockHaptic { NONE, TICK, CLICK, CONFIRM }

/**
 * Lightweight haptic feedback wired to the platform constants directly (no Material density dependency):
 * TICK for selection changes, CLICK for taps, CONFIRM for state toggles.
 */
@Composable
fun rememberClockHaptics(): (ClockHaptic) -> Unit {
    val view = LocalView.current
    return remember(view) { { kind -> view.performClockHaptic(kind) } }
}

private fun View.performClockHaptic(kind: ClockHaptic) {
    val constant = when (kind) {
        ClockHaptic.NONE -> return
        ClockHaptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
        ClockHaptic.CLICK -> HapticFeedbackConstants.CONTEXT_CLICK
        ClockHaptic.CONFIRM -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
    }
    runCatching { performHapticFeedback(constant) }
}

/** Animated scale for a pressed surface, driven by a [MutableInteractionSource]. */
@Composable
fun rememberPressedScale(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 760f),
        label = "pressedScale",
    )
    return scale
}

/**
 * Clickable with ripple + press-down scale + optional haptic on a single modifier chain.
 * Combine with `.clip(shape)` before it so the ripple and scale stay inside rounded bounds.
 */
fun Modifier.clickableWithFeedback(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 0.97f,
    haptic: ClockHaptic = ClockHaptic.CLICK,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val scale = rememberPressedScale(interactionSource, enabled, pressedScale)
    val haptics = rememberClockHaptics()
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = ripple(),
            enabled = enabled,
            role = role,
            onClick = {
                haptics(haptic)
                onClick()
            },
        )
}
