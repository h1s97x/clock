package com.zenkit.clock.stopwatch

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.LapRecord
import com.zenkit.clock.domain.time.Stopwatch
import com.zenkit.clock.domain.time.StopwatchState
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.ui.ActionIcon
import com.zenkit.clock.ui.ActionIconType
import com.zenkit.clock.ui.ClockHaptic
import com.zenkit.clock.ui.ClockMotion
import com.zenkit.clock.ui.RowDivider
import com.zenkit.clock.ui.ScreenTitle
import com.zenkit.clock.ui.TabularNumbers
import com.zenkit.clock.ui.TagPill
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.clickableWithFeedback
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.rememberClockHaptics
import com.zenkit.clock.ui.rememberElapsedRealtimeState
import com.zenkit.clock.ui.rememberPressedScale
import com.zenkit.clock.ui.theme.ClockDesign
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StopwatchScreen(viewModel: StopwatchViewModel) {
    val state by viewModel.state.collectAsState()
    val running = state.status == StopwatchState.Status.RUNNING
    // Frame-synced monotonic clock; read inside the dial item so that a running stopwatch
    // only recomposes the dial instead of the whole page (title, controls, laps, …).
    val elapsedNowState = rememberElapsedRealtimeState(intervalMs = 16L, active = running)
    val canReset = state.status != StopwatchState.Status.IDLE || state.accumulatedBeforeStartMillis > 0
    val laps = Stopwatch.laps(state)
    val colors = MaterialTheme.colorScheme
    val digitsColor by animateColorAsState(
        targetValue = if (running) colors.primary else colors.onSurface,
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "stopwatch-digits",
    )
    val digitsScale by animateFloatAsState(
        targetValue = if (running) 1f else 0.97f,
        animationSpec = ClockMotion.spatialSpring(dampingRatio = 0.7f, stiffness = 340f),
        label = "stopwatch-digits-scale",
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 130.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "title") {
            ScreenTitle(
                text = stringResource(R.string.stopwatch_title),
                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
            )
        }
        item(key = "dial") {
            val elapsed = Stopwatch.elapsedMillis(state, elapsedNowState.value)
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
                    modifier = Modifier
                        .offset(y = (-44).dp)
                        .graphicsLayer {
                            scaleX = digitsScale
                            scaleY = digitsScale
                        },
                    style = clockDigitsStyle(42, FontWeight.W300),
                    color = digitsColor,
                    maxLines = 1,
                )
            }
        }
        item(key = "controls") {
            StopwatchControls(
                status = state.status,
                canReset = canReset,
                onLap = { viewModel.lap() },
                onToggle = { viewModel.toggleStartPause() },
                onReset = { viewModel.reset() },
            )
        }
        if (laps.isEmpty()) {
            item(key = "laps-empty") {
                LapsHint()
            }
        } else {
            item(key = "laps") {
                LapListCard(laps = laps)
            }
        }
    }
}

@Composable
private fun LapsHint() {
    val colors = MaterialTheme.colorScheme
    var visible by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(ClockMotion.SLOW_MS, delayMillis = 80),
        label = "laps-hint",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { this.alpha = alpha }
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            ActionIcon(
                type = ActionIconType.FLAG,
                modifier = Modifier.size(14.dp),
                tint = colors.primary,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.stopwatch_empty_laps),
            style = MaterialTheme.typography.bodyMedium,
            color = mutedContentColor(),
        )
    }
}

@Composable
private fun StopwatchDial(
    elapsedMillis: Long,
    running: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val palette = ClockDesign.palette
    val tickColor = colors.onSurface
    val accent = colors.primary
    val numeralColor = tickColor.copy(alpha = 0.68f).toArgb()

    // Pulse ring around the sweep dot while the watch runs (read in draw scope only).
    val infinite = rememberInfiniteTransition(label = "stopwatch-pulse")
    val pulse = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "stopwatch-pulse-value",
    )

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Soft halo + domed face.
        drawCircle(color = palette.dialHalo, radius = radius, center = center)
        val faceR = radius * 0.935f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.surface, palette.dialFaceEdge),
                center = Offset(center.x - faceR * 0.28f, center.y - faceR * 0.32f),
                radius = faceR * 1.55f,
            ),
            radius = faceR,
            center = center,
        )
        drawCircle(
            color = tickColor.copy(alpha = 0.10f),
            radius = faceR - 0.75.dp.toPx(),
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
        )

        // Outer progress ring: full-minute sweep drawn as an arc around the rim.
        val secondFraction = (elapsedMillis % 60_000L) / 60_000f
        val ringR = radius * 0.972f
        drawCircle(
            color = tickColor.copy(alpha = 0.07f),
            radius = ringR,
            center = center,
            style = Stroke(width = 4.dp.toPx()),
        )
        if (secondFraction > 0.001f) {
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = secondFraction * 360f,
                useCenter = false,
                topLeft = Offset(center.x - ringR, center.y - ringR),
                size = Size(ringR * 2f, ringR * 2f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        // 60 second ticks (0..60), thicker/longer every 5
        for (i in 0 until 60) {
            val angle = Math.toRadians(i * 6.0 - 90.0)
            val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            val isMajor = i % 5 == 0
            val inner = faceR * if (isMajor) 0.86f else 0.90f
            val outer = faceR * 0.96f
            drawLine(
                color = tickColor.copy(alpha = if (isMajor) 0.68f else 0.26f),
                start = center + dir * inner,
                end = center + dir * outer,
                strokeWidth = if (isMajor) 2.4.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Numerals every 5 seconds: 5, 10, ... 55, 60 (60 sits at the top)
        val numeralPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 12.sp.toPx()
            color = numeralColor
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        for (second in 5..60 step 5) {
            val angle = Math.toRadians(second * 6.0 - 90.0)
            val x = center.x + (cos(angle) * faceR * 0.735f).toFloat()
            val y = center.y + (sin(angle) * faceR * 0.735f).toFloat()
            drawContext.canvas.nativeCanvas.drawText(
                second.toString(),
                x,
                y + numeralPaint.textSize * 0.36f,
                numeralPaint,
            )
        }

        // Inner small minute dial (counts the current minute: 0..60 s per revolution)
        val smallCenter = center + Offset(0f, faceR * 0.36f)
        val smallRadius = faceR * 0.175f
        drawCircle(color = palette.editorField, radius = smallRadius, center = smallCenter)
        drawCircle(
            color = tickColor.copy(alpha = 0.12f),
            radius = smallRadius,
            center = smallCenter,
            style = Stroke(width = 1.dp.toPx()),
        )
        for (i in 0 until 12) {
            val angle = Math.toRadians(i * 30.0 - 90.0)
            val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            drawLine(
                color = tickColor.copy(alpha = if (i % 3 == 0) 0.55f else 0.25f),
                start = smallCenter + dir * (smallRadius * 0.80f),
                end = smallCenter + dir * (smallRadius * 0.98f),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        val minuteAngle = Math.toRadians(secondFraction * 360.0 - 90.0)
        val minuteDir = Offset(cos(minuteAngle).toFloat(), sin(minuteAngle).toFloat())
        drawLine(
            color = accent,
            start = smallCenter,
            end = smallCenter + minuteDir * (smallRadius * 0.72f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(color = accent, radius = 2.6.dp.toPx(), center = smallCenter)

        // Blue sweep pointer riding the free band between numerals and ticks (spins once per 60 s)
        val sweepAngle = Math.toRadians(secondFraction * 360.0 - 90.0)
        val sweepDir = Offset(cos(sweepAngle).toFloat(), sin(sweepAngle).toFloat())
        val sweepStart = center + sweepDir * (faceR * 0.785f)
        val sweepEnd = center + sweepDir * (faceR * 0.845f)
        drawLine(
            color = accent.copy(alpha = 0.16f),
            start = sweepStart,
            end = sweepEnd,
            strokeWidth = 3.dp.toPx() + 3.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = accent,
            start = sweepStart,
            end = sweepEnd,
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(color = accent, radius = 3.2.dp.toPx(), center = sweepEnd)
        if (running) {
            // Expanding pulse: grows to r=8dp and fades out, then restarts.
            val p = pulse.value
            drawCircle(
                color = accent.copy(alpha = (1f - p) * 0.30f),
                radius = (3.2f + 5f * p).dp.toPx(),
                center = sweepEnd,
            )
        }
    }
}

@Composable
private fun StopwatchControls(
    status: StopwatchState.Status,
    canReset: Boolean,
    onLap: () -> Unit,
    onToggle: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val running = status == StopwatchState.Status.RUNNING
    val canLap = running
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
            activeContainerColor = colors.primary.copy(alpha = 0.12f),
            active = canLap,
            iconTint = if (canLap) colors.primary else colors.onSurface.copy(alpha = 0.25f),
            labelColor = if (canLap) colors.onSurface.copy(alpha = 0.8f) else muted,
            onClick = onLap,
        )
        ControlButton(
            label = when (status) {
                StopwatchState.Status.IDLE -> stringResource(R.string.stopwatch_start)
                StopwatchState.Status.RUNNING -> stringResource(R.string.stopwatch_pause)
                StopwatchState.Status.PAUSED -> stringResource(R.string.stopwatch_resume)
            },
            icon = if (running) ActionIconType.PAUSE else ActionIconType.PLAY,
            enabled = true,
            size = 84,
            containerColor = colors.primary,
            activeContainerColor = colors.primary,
            active = true,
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
            activeContainerColor = colors.surfaceVariant,
            active = false,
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
    containerColor: Color,
    activeContainerColor: Color,
    active: Boolean,
    iconTint: Color,
    labelColor: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressedScale(interaction, enabled, pressedScale = if (size >= 80) 0.92f else 0.9f)
    val haptics = rememberClockHaptics()
    val container by animateColorAsState(
        targetValue = if (active) activeContainerColor else containerColor,
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "control-container",
    )
    val animatedTint by animateColorAsState(
        targetValue = iconTint,
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "control-tint",
    )
    val animatedLabel by animateColorAsState(
        targetValue = labelColor,
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "control-label",
    )
    Column(
        modifier = Modifier.width(96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(size.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(CircleShape)
                .background(container)
                .semantics { this.contentDescription = label }
                .clickableWithFeedback(
                    interactionSource = interaction,
                    enabled = enabled,
                    pressedScale = 1f,
                    haptic = ClockHaptic.CLICK,
                    role = Role.Button,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.7f)) togetherWith
                        (fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.7f))
                },
                label = "control-icon",
            ) { type ->
                ActionIcon(
                    type = type,
                    modifier = Modifier.size((size * 0.34f).dp),
                    tint = animatedTint,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        AnimatedContent(
            targetState = label,
            modifier = Modifier.clearAndSetSemantics {},
            transitionSpec = { fadeIn(tween(ClockMotion.FAST_MS)) togetherWith fadeOut(tween(90)) },
            label = "control-label-text",
        ) { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = animatedLabel,
                maxLines = 1,
            )
        }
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
        Column(modifier = Modifier.padding(bottom = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 8.dp),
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
                key(lap.index) {
                    // New rows expand and slide in from the top; existing rows stay put.
                    val visibleState = remember { androidx.compose.animation.core.MutableTransitionState(false) }
                    androidx.compose.runtime.LaunchedEffect(Unit) { visibleState.targetState = true }
                    AnimatedVisibility(
                        visibleState = visibleState,
                        enter = fadeIn(tween(240)) +
                            slideInVertically(tween(ClockMotion.MEDIUM_MS)) { -it / 3 } +
                            expandVertically(tween(ClockMotion.MEDIUM_MS)),
                        exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
                    ) {
                        Column {
                            if (displayIndex > 0) {
                                RowDivider()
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
                                    AnimatedVisibility(
                                        visible = highlight && lap.lapMillis == minLap,
                                        enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.6f),
                                        exit = fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.6f),
                                    ) {
                                        Row {
                                            Spacer(Modifier.width(6.dp))
                                            TagPill(text = stringResource(R.string.stopwatch_fastest))
                                        }
                                    }
                                    AnimatedVisibility(
                                        visible = highlight && lap.lapMillis == maxLap,
                                        enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.6f),
                                        exit = fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.6f),
                                    ) {
                                        Row {
                                            Spacer(Modifier.width(6.dp))
                                            TagPill(
                                                text = stringResource(R.string.stopwatch_slowest),
                                                containerColor = colors.error.copy(alpha = 0.12f),
                                                contentColor = colors.error,
                                            )
                                        }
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
        }
    }
}
