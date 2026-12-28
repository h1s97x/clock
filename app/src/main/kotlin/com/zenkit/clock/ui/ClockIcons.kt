package com.zenkit.clock.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.unit.dp

enum class NavIconType { CLOCK, WORLD, ALARM, STOPWATCH, TIMER }

/**
 * Lightweight hand-drawn navigation icons so the app does not need the extended icon pack.
 * Scales with the canvas size and tints with [LocalContentColor].
 */
@Composable
fun NavTabIcon(
    type: NavIconType,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Canvas(modifier = modifier.size(24.dp)) {
        val unit = size.minDimension / 24f
        val strokeWidth = 1.8f * unit
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * unit, y * unit)

        when (type) {
            NavIconType.CLOCK -> {
                val center = p(12f, 12f)
                drawCircle(color = tint, radius = 8.5f * unit, center = center, style = stroke)
                drawLine(tint, center, p(12f, 7.2f), strokeWidth, StrokeCap.Round)
                drawLine(tint, center, p(16.2f, 13.8f), strokeWidth, StrokeCap.Round)
            }

            NavIconType.WORLD -> {
                val center = p(12f, 12f)
                drawCircle(color = tint, radius = 8.5f * unit, center = center, style = stroke)
                drawOval(
                    color = tint,
                    topLeft = p(8.4f, 3.5f),
                    size = Size(7.2f * unit, 17f * unit),
                    style = stroke,
                )
                drawLine(tint, p(3.5f, 12f), p(20.5f, 12f), strokeWidth, StrokeCap.Round)
            }

            NavIconType.ALARM -> {
                val center = p(12f, 13.6f)
                drawCircle(color = tint, radius = 7.1f * unit, center = center, style = stroke)
                drawLine(tint, center, p(12f, 9.6f), strokeWidth, StrokeCap.Round)
                drawLine(tint, center, p(15f, 15.2f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(4.4f, 6.4f), p(6.9f, 3.9f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(19.6f, 6.4f), p(17.1f, 3.9f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(5.2f, 20.2f), p(7.3f, 18.2f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(18.8f, 20.2f), p(16.7f, 18.2f), strokeWidth, StrokeCap.Round)
            }

            NavIconType.STOPWATCH -> {
                val center = p(12f, 13.6f)
                drawCircle(color = tint, radius = 7.2f * unit, center = center, style = stroke)
                drawLine(tint, center, p(12f, 9.2f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(12f, 2.8f), p(12f, 5.6f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(9.8f, 2.8f), p(14.2f, 2.8f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(18.2f, 6.4f), p(19.8f, 4.8f), strokeWidth, StrokeCap.Round)
            }

            NavIconType.TIMER -> {
                val center = p(12f, 14f)
                drawCircle(color = tint, radius = 7.2f * unit, center = center, style = stroke)
                drawLine(tint, center, p(12f, 10f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(12f, 3.9f), p(12f, 6.8f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(9.4f, 2.8f), p(14.6f, 2.8f), strokeWidth, StrokeCap.Round)
            }
        }
    }
}
