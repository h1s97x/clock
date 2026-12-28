package com.zenkit.clock.stopwatch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.Stopwatch
import com.zenkit.clock.domain.time.StopwatchState
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.ui.ActionIcon
import com.zenkit.clock.ui.ActionIconType
import com.zenkit.clock.ui.TabularNumbers
import com.zenkit.clock.ui.TagPill
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.rememberElapsedRealtime
import com.zenkit.clock.domain.time.LapRecord
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StopwatchScreen(viewModel: StopwatchViewModel) {
    val state by viewModel.state.collectAsState()
    val running = state.status == StopwatchState.Status.RUNNING
    val elapsedNow = rememberElapsedRealtime(intervalMs = 32L, active = running)
    val elapsed = Stopwatch.elapsedMillis(state, elapsedNow)
    val laps = Stopwatch.laps(state)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.stopwatch_title),
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        item {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                StopwatchDial(
                    elapsedMillis = elapsed,
                    running = running,
                    modifier = Modifier.size(300.dp),
                )
                Text(
                    text = TimeFormat.formatStopwatch(elapsed),
                    modifier = Modifier.offset(y = (-44).dp),
                    style = clockDigitsStyle(42, FontWeight.W300),
                    color = if (running) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                )
            }
        }
        item {
            StopwatchControls(
                status = state.status,
                elapsedMillis = elapsed,
                onLap = { viewModel.lap() },
                onToggle = { viewModel.toggleStartPause() },
                onReset = { viewModel.reset() },
            )
        }
        if (laps.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.stopwatch_empty_laps),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedContentColor(),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            item {
                LapListCard(laps = laps)
            }
        }
    }
}

@Composable
private fun StopwatchDial(
    elapsedMillis: Long,
    running: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val tickColor = colors.onSurface
    val accent = colors.primary

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Face and rim
        drawCircle(color = colors.surface, radius = radius, center = center)
        drawCircle(
            color = colors.outlineVariant,
            radius = radius - 1.dp.toPx(),
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )

        // 60 second ticks (0..60), thicker/longer every 5
        for (i in 0 until 60) {
            val angle = Math.toRadians(i * 6.0 - 90.0)
            val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            val isMajor = i % 5 == 0
            val inner = radius * if (isMajor) 0.86f else 0.90f
            val outer = radius * 0.965f
            drawLine(
                color = tickColor.copy(alpha = if (isMajor) 0.65f else 0.30f),
                start = center + dir * inner,
                end = center + dir * outer,
                strokeWidth = if (isMajor) 2.4.dp.toPx() else 1.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Numerals every 5 seconds: 5, 10, ... 55, 60 (60 sits at the top)
        val numeralPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 12.sp.toPx()
            color = tickColor.copy(alpha = 0.68f).toArgb()
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        for (second in 5..60 step 5) {
            val angle = Math.toRadians(second * 6.0 - 90.0)
            val x = center.x + (cos(angle) * radius * 0.765f).toFloat()
            val y = center.y + (sin(angle) * radius * 0.765f).toFloat()
            drawContext.canvas.nativeCanvas.drawText(
                second.toString(),
                x,
                y + numeralPaint.textSize * 0.36f,
                numeralPaint,
            )
        }

        // Inner small minute dial (counts the current minute: 0..60 s per revolution)
        val smallCenter = center + Offset(0f, radius * 0.39f)
        val smallRadius = radius * 0.185f
        drawCircle(color = colors.surfaceVariant, radius = smallRadius, center = smallCenter)
        drawCircle(
            color = colors.outline.copy(alpha = 0.6f),
            radius = smallRadius,
            center = smallCenter,
            style = Stroke(width = 1.2.dp.toPx()),
        )
        for (i in 0 until 12) {
            val angle = Math.toRadians(i * 30.0 - 90.0)
            val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            drawLine(
                color = tickColor.copy(alpha = if (i % 3 == 0) 0.6f else 0.3f),
                start = smallCenter + dir * (smallRadius * 0.78f),
                end = smallCenter + dir * (smallRadius * 0.98f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        val minuteFraction = (elapsedMillis % 60_000L) / 60_000f
        val minuteAngle = Math.toRadians(minuteFraction * 360.0 - 90.0)
        val minuteDir = Offset(cos(minuteAngle).toFloat(), sin(minuteAngle).toFloat())
        drawLine(
            color = accent,
            start = smallCenter,
            end = smallCenter + minuteDir * (smallRadius * 0.72f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(color = accent, radius = 2.6.dp.toPx(), center = smallCenter)

        // Blue sweep pointer riding the outer tick ring (spins once per 60 s)
        val secondFraction = (elapsedMillis % 60_000L) / 60_000f
        val sweepAngle = Math.toRadians(secondFraction * 360.0 - 90.0)
        val sweepDir = Offset(cos(sweepAngle).toFloat(), sin(sweepAngle).toFloat())
        val sweepStart = center + sweepDir * (radius * 0.60f)
        val sweepEnd = center + sweepDir * (radius * 0.875f)
        drawLine(
            color = accent,
            start = sweepStart,
            end = sweepEnd,
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(color = accent, radius = 4.2.dp.toPx(), center = sweepEnd)
        if (running) {
            drawCircle(color = accent.copy(alpha = 0.18f), radius = 8.dp.toPx(), center = sweepEnd)
        }
    }
}

@Composable
private fun StopwatchControls(
    status: StopwatchState.Status,
    elapsedMillis: Long,
    onLap: () -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val running = status == StopwatchState.Status.RUNNING
    val canLap = running
    val canReset = status != StopwatchState.Status.IDLE || elapsedMillis > 0
    val muted = mutedContentColor()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top,
    ) {
        ControlButton(
            label = stringResource(R.string.stopwatch_lap),
            icon = ActionIconType.FLAG,
            enabled = canLap,
            size = 64,
            containerColor = colors.surfaceVariant,
            iconTint = if (canLap) colors.primary else colors.onSurface.copy(alpha = 0.25f),
            labelColor = if (canLap) colors.onSurface.copy(alpha = 0.8f) else muted,
            onClick = onLap,
        )
        val centerLabel = when (status) {
            StopwatchState.Status.IDLE -> stringResource(R.string.stopwatch_start)
            StopwatchState.Status.RUNNING -> stringResource(R.string.stopwatch_pause)
            StopwatchState.Status.PAUSED -> stringResource(R.string.stopwatch_resume)
        }
        ControlButton(
            label = centerLabel,
            icon = if (running) ActionIconType.PAUSE else ActionIconType.PLAY,
            enabled = true,
            size = 84,
            containerColor = colors.primary,
            iconTint = colors.onPrimary,
            labelColor = colors.onSurface.copy(alpha = 0.8f),
            onClick = onToggle,
        )
        ControlButton(
            label = stringResource(R.string.stopwatch_reset),
            icon = ActionIconType.RESET,
            enabled = canReset,
            size = 64,
            containerColor = colors.surfaceVariant,
            iconTint = if (canReset) colors.onSurface.copy(alpha = 0.8f) else colors.onSurface.copy(alpha = 0.25f),
            labelColor = if (canReset) colors.onSurface.copy(alpha = 0.8f) else muted,
            onClick = onReset,
        )
    }
}

@Composable
private fun ControlButton(
    label: String,
    icon: ActionIconType,
    enabled: Boolean,
    size: Int,
    containerColor: androidx.compose.ui.graphics.Color,
    iconTint: androidx.compose.ui.graphics.Color,
    labelColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(CircleShape)
                .background(containerColor)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            ActionIcon(
                type = icon,
                modifier = Modifier.size((size * 0.34f).dp),
                tint = iconTint,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = labelColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun LapListCard(laps: List<LapRecord>) {
    val colors = MaterialTheme.colorScheme
    val muted = mutedContentColor()
    val minLap = laps.minOfOrNull { it.lapMillis }
    val maxLap = laps.maxOfOrNull { it.lapMillis }
    val highlight = laps.size >= 2 && minLap != maxLap
    // Newest lap first.
    val ordered = laps.asReversed()

    ZenCard {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.stopwatch_lap),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                )
                Text(
                    text = stringResource(R.string.stopwatch_split),
                    modifier = Modifier.width(92.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    textAlign = TextAlign.End,
                )
                Text(
                    text = stringResource(R.string.stopwatch_total),
                    modifier = Modifier.width(106.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    textAlign = TextAlign.End,
                )
            }
            ordered.forEachIndexed { displayIndex, lap ->
                if (displayIndex > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .height(1.dp)
                            .background(colors.outlineVariant),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.stopwatch_lap_number, lap.index),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                            maxLines = 1,
                        )
                        if (highlight && lap.lapMillis == minLap) {
                            Spacer(Modifier.width(6.dp))
                            TagPill(text = stringResource(R.string.stopwatch_fastest))
                        }
                        if (highlight && lap.lapMillis == maxLap) {
                            Spacer(Modifier.width(6.dp))
                            TagPill(
                                text = stringResource(R.string.stopwatch_slowest),
                                containerColor = colors.error.copy(alpha = 0.12f),
                                contentColor = colors.error,
                            )
                        }
                    }
                    Text(
                        text = TimeFormat.formatStopwatch(lap.lapMillis),
                        modifier = Modifier.width(92.dp),
                        style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers),
                        color = colors.onSurface,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                    Text(
                        text = TimeFormat.formatStopwatch(lap.totalMillis),
                        modifier = Modifier.width(106.dp),
                        style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers),
                        color = muted,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
