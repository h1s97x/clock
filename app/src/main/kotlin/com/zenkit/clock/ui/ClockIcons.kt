package com.zenkit.clock.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
                // Hourglass so it reads differently from the stopwatch at 22dp.
                drawLine(tint, p(6.4f, 4.2f), p(17.6f, 4.2f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(6.4f, 19.8f), p(17.6f, 19.8f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(8f, 4.6f), p(12f, 12f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(16f, 4.6f), p(12f, 12f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(8f, 19.4f), p(12f, 12f), strokeWidth, StrokeCap.Round)
                drawLine(tint, p(16f, 19.4f), p(12f, 12f), strokeWidth, StrokeCap.Round)
            }
        }
    }
}

enum class ActionIconType {
    PLUS, BACK, CLOSE, SETTINGS, FLAG, PLAY, PAUSE, RESET, EDIT, DELETE, DRAG, CHEVRON_RIGHT, CHECK,
}

/** Hand-drawn action icons matching the tab icons (24dp grid, round caps). */
@Composable
fun ActionIcon(
    type: ActionIconType,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    val semantics = if (contentDescription != null) {
        val label = contentDescription
        Modifier.semantics { this.contentDescription = label }
    } else {
        Modifier
    }
    Canvas(modifier = modifier.size(24.dp).then(semantics)) {
        val unit = size.minDimension / 24f
        val sw = 2f * unit
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * unit, y * unit)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float = 2f) {
            drawLine(tint, p(x1, y1), p(x2, y2), width * unit, StrokeCap.Round)
        }
        fun polyline(vararg pts: Float) {
            val path = Path()
            path.moveTo(pts[0] * unit, pts[1] * unit)
            var i = 2
            while (i + 1 < pts.size) {
                path.lineTo(pts[i] * unit, pts[i + 1] * unit)
                i += 2
            }
            drawPath(path, tint, style = stroke)
        }

        when (type) {
            ActionIconType.PLUS -> {
                line(12f, 5f, 12f, 19f, 2.1f)
                line(5f, 12f, 19f, 12f, 2.1f)
            }

            ActionIconType.BACK -> polyline(14.5f, 5f, 7.5f, 12f, 14.5f, 19f)

            ActionIconType.CLOSE -> {
                line(6.5f, 6.5f, 17.5f, 17.5f, 2f)
                line(17.5f, 6.5f, 6.5f, 17.5f, 2f)
            }

            ActionIconType.SETTINGS -> {
                val center = p(12f, 12f)
                drawCircle(tint, 5.2f * unit, center, style = stroke)
                drawCircle(tint, 1.9f * unit, center)
                for (i in 0 until 8) {
                    val angle = Math.toRadians(i * 45.0)
                    val dx = kotlin.math.cos(angle).toFloat()
                    val dy = kotlin.math.sin(angle).toFloat()
                    drawLine(
                        tint,
                        Offset(center.x + dx * 7.2f * unit, center.y + dy * 7.2f * unit),
                        Offset(center.x + dx * 9.4f * unit, center.y + dy * 9.4f * unit),
                        2.6f * unit,
                        StrokeCap.Round,
                    )
                }
            }

            ActionIconType.FLAG -> {
                line(6f, 4f, 6f, 20f, 2f)
                val flag = Path().apply {
                    moveTo(6f * unit, 5f * unit)
                    lineTo(18.5f * unit, 5f * unit)
                    lineTo(15.2f * unit, 9f * unit)
                    lineTo(18.5f * unit, 13f * unit)
                    lineTo(6f * unit, 13f * unit)
                }
                drawPath(flag, tint, style = stroke)
            }

            ActionIconType.PLAY -> {
                val path = Path().apply {
                    moveTo(8f * unit, 5f * unit)
                    lineTo(19f * unit, 12f * unit)
                    lineTo(8f * unit, 19f * unit)
                    close()
                }
                drawPath(path, tint)
            }

            ActionIconType.PAUSE -> {
                line(9f, 6f, 9f, 18f, 3.6f)
                line(15f, 6f, 15f, 18f, 3.6f)
            }

            ActionIconType.RESET -> {
                drawArc(
                    color = tint,
                    startAngle = -70f,
                    sweepAngle = 300f,
                    useCenter = false,
                    topLeft = p(4.5f, 4.5f),
                    size = Size(15f * unit, 15f * unit),
                    style = stroke,
                )
                // arrow head at the arc start (top-right)
                polyline(13.2f, 3.4f, 17.4f, 5.2f, 15.6f, 9.2f)
            }

            ActionIconType.EDIT -> {
                polyline(4.5f, 19.5f, 5.6f, 15.2f, 15.8f, 5f, 19f, 8.2f, 8.8f, 18.4f, 4.5f, 19.5f)
                line(13.8f, 7f, 17f, 10.2f, 1.8f)
            }

            ActionIconType.DELETE -> {
                line(4.5f, 7f, 19.5f, 7f, 2f)
                polyline(9.5f, 7f, 9.5f, 4.5f, 14.5f, 4.5f, 14.5f, 7f)
                polyline(6.5f, 7f, 7.6f, 20f, 16.4f, 20f, 17.5f, 7f)
                line(10.2f, 10.5f, 10.2f, 16.8f, 1.8f)
                line(13.8f, 10.5f, 13.8f, 16.8f, 1.8f)
            }

            ActionIconType.DRAG -> {
                for (row in 0 until 3) {
                    val y = (7f + row * 5f) * unit
                    drawCircle(tint, radius = 1.35f * unit, center = Offset(9f * unit, y))
                    drawCircle(tint, radius = 1.35f * unit, center = Offset(15f * unit, y))
                }
            }

            ActionIconType.CHEVRON_RIGHT -> polyline(9.5f, 5.5f, 16f, 12f, 9.5f, 18.5f)

            ActionIconType.CHECK -> polyline(5f, 12.5f, 10f, 17.5f, 19f, 7.5f)
        }
    }
}
