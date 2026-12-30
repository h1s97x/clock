package com.zenkit.clock.worldclock

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.MeetingWindow
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.domain.time.WorldClock
import com.zenkit.clock.ui.ActionIcon
import com.zenkit.clock.ui.ActionIconType
import com.zenkit.clock.ui.ClockFab
import com.zenkit.clock.ui.ClockHaptic
import com.zenkit.clock.ui.ClockMotion
import com.zenkit.clock.ui.EmptyState
import com.zenkit.clock.ui.NavIconType
import com.zenkit.clock.ui.NavTabIcon
import com.zenkit.clock.ui.ScreenTitle
import com.zenkit.clock.ui.SmallPillButton
import com.zenkit.clock.ui.TabularNumbers
import com.zenkit.clock.ui.TagPill
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clickableWithFeedback
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.offsetMinutesText
import com.zenkit.clock.ui.rememberClockHaptics
import com.zenkit.clock.ui.rememberFrameClockState
import com.zenkit.clock.ui.rememberPressedScale
import com.zenkit.clock.ui.rememberWallClockMillis
import com.zenkit.clock.ui.theme.ClockDesign
import com.zenkit.clock.ui.theme.ClockLargeShape
import com.zenkit.clock.ui.theme.ClockSmallShape
import com.zenkit.clock.ui.zoneOffsetLabel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WorldClockScreen(viewModel: WorldClockViewModel) {
    val zoneIds by viewModel.zoneIds.collectAsState()
    val baseZoneId by viewModel.baseZoneId.collectAsState()
    // Cards only show HH:mm and a day label, so one update per second (aligned to the boundary) is enough.
    val now = rememberWallClockMillis(1_000L)
    val systemZoneId = remember { ZoneId.systemDefault().id }
    val activeZoneId = baseZoneId ?: systemZoneId
    val activeZone = remember(activeZoneId) { ZoneId.of(activeZoneId) }
    val localDate = remember(now, activeZoneId) { Instant.ofEpochMilli(now).atZone(activeZone).toLocalDate() }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var showZonePicker by rememberSaveable { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val collapseRangePx = remember(density) { with(density) { DIAL_COLLAPSE_RANGE_DP.dp.toPx() } }
    // Rest offset of the dial item is captured once the list sits at the top; later offsets are
    // compared against it to derive a 0..1 fold progress that tracks the scroll position 1:1.
    val restOffsetHolder = remember { floatArrayOf(-1f) }
    LaunchedEffect(listState, collapseRangePx) {
        snapshotFlow {
            val atRest = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
            if (!atRest) {
                null
            } else {
                listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "dial" }?.offset
            }
        }.collect { offset ->
            if (offset != null && offset > 0) restOffsetHolder[0] = offset.toFloat()
        }
    }
    val foldProgress by remember(collapseRangePx) {
        derivedStateOf {
            val dial = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "dial" }
            dialCollapseFraction(dial?.offset, restOffsetHolder[0], collapseRangePx)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "title") {
                ScreenTitle(
                    text = stringResource(R.string.tab_world_clock),
                    modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                )
            }
            item(key = "dial") {
                DialCard(
                    zoneId = activeZoneId,
                    isSystemZone = baseZoneId == null,
                    localDate = localDate,
                    nowMillis = now,
                    foldProgress = foldProgress,
                    onChooseZone = { showZonePicker = true },
                )
            }
            if (zoneIds.isNotEmpty()) {
                item(key = "meeting") {
                    MeetingStripCard(
                        baseZoneId = activeZoneId,
                        cityZoneIds = zoneIds,
                        localDate = localDate,
                    )
                }
            }
            itemsIndexed(zoneIds, key = { _, zoneId -> zoneId }) { index, zoneId ->
                CityCard(
                    zoneId = zoneId,
                    nowMillis = now,
                    localZoneId = activeZoneId,
                    canMoveUp = index > 0,
                    canMoveDown = index < zoneIds.lastIndex,
                    onRemove = { viewModel.removeCity(zoneId) },
                    onMoveBy = { delta -> viewModel.moveCityBy(zoneId, delta) },
                    modifier = Modifier.animateItem(),
                )
            }
            if (zoneIds.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = {
                            NavTabIcon(
                                type = NavIconType.WORLD,
                                modifier = Modifier.size(32.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        title = stringResource(R.string.world_empty_title),
                        subtitle = stringResource(R.string.world_empty_list),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 36.dp, bottom = 24.dp, start = 24.dp, end = 24.dp),
                    )
                }
            }
        }

        ClockFab(
            onClick = { showAdd = true },
            icon = ActionIconType.PLUS,
            contentDescription = stringResource(R.string.world_add),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 104.dp),
        )

        val headerAlpha = foldedHeaderAlpha(foldProgress)
        if (headerAlpha > 0.01f) {
            FoldedHeader(
                zoneId = activeZoneId,
                localDate = localDate,
                nowMillis = now,
                alpha = headerAlpha,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }

    if (showAdd) {
        AddCityDialog(
            existing = zoneIds.toSet(),
            localZoneId = activeZoneId,
            onAdd = { zoneId ->
                viewModel.addCity(zoneId)
                showAdd = false
            },
            onDismiss = { showAdd = false },
        )
    }

    if (showZonePicker) {
        BaseZoneDialog(
            systemZoneId = systemZoneId,
            selectedZoneId = baseZoneId,
            onSelect = { zoneId ->
                viewModel.setBaseZoneId(zoneId)
                showZonePicker = false
            },
            onDismiss = { showZonePicker = false },
        )
    }
}

@Composable
private fun MeetingStripCard(
    baseZoneId: String,
    cityZoneIds: List<String>,
    localDate: LocalDate,
) {
    val colors = MaterialTheme.colorScheme
    ZenCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.world_meeting_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                text = stringResource(
                    R.string.world_meeting_desc,
                    MeetingWindow.START_HOUR,
                    MeetingWindow.END_HOUR,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = mutedContentColor(),
            )
            cityZoneIds.forEach { zoneId ->
                val slots = remember(baseZoneId, zoneId, localDate) {
                    MeetingWindow.slots(baseZoneId, zoneId, localDate)
                }
                val count = slots.count { it.overlapping }
                val ranges = remember(baseZoneId, zoneId, localDate) {
                    MeetingWindow.overlappingRanges(baseZoneId, zoneId, localDate)
                }
                val rangePattern = stringResource(R.string.world_meeting_range)
                val noneText = stringResource(R.string.world_meeting_none)
                val overlapText = if (count == 0) {
                    noneText
                } else {
                    val rangesText = ranges.joinToString("、") { range ->
                        String.format(java.util.Locale.ROOT, rangePattern, range.first, range.last + 1)
                    }
                    stringResource(R.string.world_meeting_overlap, rangesText, count)
                }
                val city = CityCatalog.displayName(zoneId)
                val spoken = stringResource(R.string.world_meeting_city_desc, city, overlapText)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = spoken },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = city,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = overlapText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (count > 0) colors.primary else mutedContentColor(),
                            maxLines = 1,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        slots.forEach { slot ->
                            val cellColor = when {
                                slot.overlapping -> colors.primary
                                slot.baseWorking -> colors.primary.copy(alpha = 0.20f)
                                else -> colors.outlineVariant.copy(alpha = 0.45f)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .background(cellColor, ClockSmallShape),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        listOf(0, 6, 12, 18, 23).forEach { hour ->
                            Text(
                                text = "%02d".format(hour),
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedContentColor(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialCard(
    zoneId: String,
    isSystemZone: Boolean,
    localDate: LocalDate,
    nowMillis: Long,
    foldProgress: Float,
    onChooseZone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val title = TimeFormat.zoneDisplayTitle(zoneId)
    val time = TimeFormat.formatHourMinute(nowMillis, zoneId)
    val date = "${TimeFormat.formatShortDate(localDate)} ${TimeFormat.weekdayShort(localDate.dayOfWeek)}"
    // The painted dial itself carries no text for screen readers, so the caption also speaks the time.
    val spoken = "$title $time，$date"
    val zoneHint = if (isSystemZone) {
        stringResource(R.string.world_base_zone_system)
    } else {
        stringResource(R.string.world_base_zone_custom)
    }
    val zoneButtonText = "${stringResource(R.string.world_base_zone_button, title)}（$zoneHint）"
    val analogAlpha = analogDialAlpha(foldProgress)
    val digitalAlpha = digitalDialAlpha(foldProgress)
    val captionAlpha = dialCaptionAlpha(foldProgress)
    ZenCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 22.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(262.dp),
                contentAlignment = Alignment.Center,
            ) {
                val analogScale = 1f - 0.22f * foldProgress
                if (analogAlpha > 0.01f) {
                    AnalogClock(
                        zoneId = zoneId,
                        modifier = Modifier
                            .size(262.dp)
                            .graphicsLayer {
                                alpha = analogAlpha
                                scaleX = analogScale
                                scaleY = analogScale
                            },
                    )
                }
                if (digitalAlpha > 0.01f) {
                    Column(
                        modifier = Modifier
                            .graphicsLayer {
                                alpha = digitalAlpha
                                val scale = 0.86f + 0.14f * foldProgress
                                scaleX = scale
                                scaleY = scale
                            }
                            .clearAndSetSemantics { contentDescription = spoken },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = time,
                            style = clockDigitsStyle(84, FontWeight.Light),
                            color = colors.onSurface,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = mutedContentColor(),
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            // Reserve the caption's space so collapsing never changes the item height mid-scroll.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (captionAlpha > 0.01f) {
                    Column(
                        modifier = Modifier.graphicsLayer { alpha = captionAlpha },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "$title | $date",
                            modifier = Modifier
                                .clearAndSetSemantics { contentDescription = spoken },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = colors.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        SmallPillButton(
                            text = zoneButtonText,
                            onClick = onChooseZone,
                        )
                    }
                }
            }
        }
    }
}

/** Compact pinned header that replaces the folded dial once the user scrolls up. */
@Composable
private fun FoldedHeader(
    zoneId: String,
    localDate: LocalDate,
    nowMillis: Long,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    val palette = ClockDesign.palette
    val colors = MaterialTheme.colorScheme
    val title = TimeFormat.zoneDisplayTitle(zoneId)
    val time = TimeFormat.formatHourMinute(nowMillis, zoneId)
    val date = "${TimeFormat.formatShortDate(localDate)} ${TimeFormat.weekdayShort(localDate.dayOfWeek)}"
    val spoken = "$title $time，$date"
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                translationY = (1f - alpha) * -12.dp.toPx()
            }
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundTop)))
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 10.dp)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = time,
                style = clockDigitsStyle(42, FontWeight.Light),
                color = colors.onSurface,
                maxLines = 1,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Analog clock with a soft radial face, layered hands and a 60 fps sweep second hand.
 * The frame ticker is read inside the draw lambda so the clock never recomposes while ticking.
 */
@Composable
fun AnalogClock(zoneId: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val palette = ClockDesign.palette
    val zone = remember(zoneId) { ZoneId.of(zoneId) }
    val nowState = rememberFrameClockState()
    val tickColor = colors.onSurface
    val secondColor = colors.primary
    val numeralColor = tickColor.copy(alpha = 0.84f).toArgb()

    Canvas(modifier = modifier) {
        val nowMillis = nowState.value
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val zoned = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val seconds = zoned.second + zoned.nano / 1_000_000_000f
        val minutes = zoned.minute + seconds / 60f
        val hours = (zoned.hour % 12) + minutes / 60f

        // Soft halo, then the domed face with a top-left light source.
        drawCircle(color = palette.dialHalo, radius = radius, center = center)
        val faceR = radius * 0.955f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colors.surface, palette.dialFaceEdge),
                center = Offset(center.x - faceR * 0.28f, center.y - faceR * 0.32f),
                radius = faceR * 1.55f,
            ),
            radius = faceR,
            center = center,
        )

        // Outer rim: a light hairline that reads well on both themes.
        drawCircle(
            color = tickColor.copy(alpha = 0.10f),
            radius = faceR - 0.75.dp.toPx(),
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
        )
        // Inner hairline ring that frames the numerals.
        drawCircle(
            color = tickColor.copy(alpha = 0.055f),
            radius = faceR * 0.90f,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )

        // Minute ticks (60) and thicker hour ticks (12)
        for (i in 0 until 60) {
            val angle = Math.toRadians(i * 6.0 - 90.0)
            val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            val isMajor = i % 5 == 0
            val inner = faceR * if (isMajor) 0.795f else 0.845f
            val outer = faceR * 0.885f
            drawLine(
                color = tickColor.copy(alpha = if (isMajor) 0.72f else 0.24f),
                start = center + dir * inner,
                end = center + dir * outer,
                strokeWidth = if (isMajor) 2.6.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Hour numerals 1..12
        val numeralPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 16.sp.toPx()
            color = numeralColor
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        for (h in 1..12) {
            val angle = Math.toRadians(h * 30.0 - 90.0)
            val x = center.x + (cos(angle) * faceR * 0.665f).toFloat()
            val y = center.y + (sin(angle) * faceR * 0.665f).toFloat()
            drawContext.canvas.nativeCanvas.drawText(
                h.toString(),
                x,
                y + numeralPaint.textSize * 0.36f,
                numeralPaint,
            )
        }

        // Hour hand: short counterweight + tapered bar, soft drop shadow underneath.
        val hourAngle = Math.toRadians(hours / 12.0 * 360.0 - 90.0)
        val hourDir = Offset(cos(hourAngle).toFloat(), sin(hourAngle).toFloat())
        val hourStart = center - hourDir * (faceR * 0.11f)
        val hourEnd = center + hourDir * (faceR * 0.44f)
        drawLine(
            color = tickColor.copy(alpha = 0.10f),
            start = hourStart + Offset(0f, 2.dp.toPx()),
            end = hourEnd + Offset(0f, 2.dp.toPx()),
            strokeWidth = 5.6.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tickColor,
            start = hourStart,
            end = hourEnd,
            strokeWidth = 5.6.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Minute hand
        val minuteAngle = Math.toRadians(minutes / 60.0 * 360.0 - 90.0)
        val minuteDir = Offset(cos(minuteAngle).toFloat(), sin(minuteAngle).toFloat())
        val minuteStart = center - minuteDir * (faceR * 0.13f)
        val minuteEnd = center + minuteDir * (faceR * 0.65f)
        drawLine(
            color = tickColor.copy(alpha = 0.10f),
            start = minuteStart + Offset(0f, 2.dp.toPx()),
            end = minuteEnd + Offset(0f, 2.dp.toPx()),
            strokeWidth = 3.8.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tickColor,
            start = minuteStart,
            end = minuteEnd,
            strokeWidth = 3.8.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Blue second hand: glow + crisp line + tail counterweight + layered hub.
        val secondAngle = Math.toRadians(seconds / 60.0 * 360.0 - 90.0)
        val secondDir = Offset(cos(secondAngle).toFloat(), sin(secondAngle).toFloat())
        val secondStart = center - secondDir * (faceR * 0.19f)
        val secondEnd = center + secondDir * (faceR * 0.78f)
        drawLine(
            color = secondColor.copy(alpha = 0.16f),
            start = secondStart,
            end = secondEnd,
            strokeWidth = 6.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = secondColor,
            start = secondStart,
            end = secondEnd,
            strokeWidth = 2.1.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = secondColor,
            radius = 3.4.dp.toPx(),
            center = center - secondDir * (faceR * 0.15f),
        )
        drawCircle(color = secondColor, radius = 6.5.dp.toPx(), center = center)
        drawCircle(color = colors.surface, radius = 2.8.dp.toPx(), center = center)
        drawCircle(color = secondColor, radius = 1.3.dp.toPx(), center = center)
    }
}

@Composable
private fun CityCard(
    zoneId: String,
    nowMillis: Long,
    localZoneId: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onRemove: () -> Unit,
    onMoveBy: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val offset = WorldClock.offsetMinutesBetween(localZoneId, zoneId, nowMillis)
    val dayOffset = WorldClock.dateOffsetDays(nowMillis, localZoneId, zoneId)
    val dst = WorldClock.isDaylightSavingAt(nowMillis, zoneId)
    val dayLabel = when (dayOffset) {
        0 -> stringResource(R.string.world_today)
        1 -> stringResource(R.string.world_tomorrow)
        -1 -> stringResource(R.string.world_yesterday)
        else -> TimeFormat.formatShortDate(WorldClock.dateAt(nowMillis, zoneId))
    }
    val haptics = rememberClockHaptics()
    val closeInteraction = remember { MutableInteractionSource() }
    val closeScale = rememberPressedScale(closeInteraction, pressedScale = 0.82f)

    // Long-press the handle, then drag vertically: every 44dp of travel shifts the card one slot.
    // TalkBack users get explicit「上移 / 下移」custom actions on the same handle.
    val latestOnMoveBy by rememberUpdatedState(onMoveBy)
    val latestCanMoveUp by rememberUpdatedState(canMoveUp)
    val latestCanMoveDown by rememberUpdatedState(canMoveDown)
    var dragging by remember { mutableStateOf(false) }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    val moveThresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
    val dragScale by animateFloatAsState(
        targetValue = if (dragging) 1.15f else 1f,
        animationSpec = ClockMotion.spatialSpring(dampingRatio = 0.7f, stiffness = 600f),
        label = "city-drag-scale",
    )
    val dragDescription = stringResource(R.string.world_drag_desc, CityCatalog.displayName(zoneId))
    val moveUpLabel = stringResource(R.string.world_move_up)
    val moveDownLabel = stringResource(R.string.world_move_down)
    val dragHandleModifier = Modifier
        .size(36.dp)
        .clip(CircleShape)
        .graphicsLayer {
            scaleX = dragScale
            scaleY = dragScale
        }
        .pointerInput(zoneId, moveThresholdPx) {
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    dragging = true
                    dragAccum = 0f
                    haptics(ClockHaptic.TICK)
                },
                onDragEnd = {
                    dragging = false
                    dragAccum = 0f
                },
                onDragCancel = {
                    dragging = false
                    dragAccum = 0f
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    dragAccum += dragAmount.y
                    if (dragAccum >= moveThresholdPx && latestCanMoveDown) {
                        latestOnMoveBy(1)
                        dragAccum = 0f
                        haptics(ClockHaptic.TICK)
                    } else if (dragAccum <= -moveThresholdPx && latestCanMoveUp) {
                        latestOnMoveBy(-1)
                        dragAccum = 0f
                        haptics(ClockHaptic.TICK)
                    }
                },
            )
        }
        .semantics {
            contentDescription = dragDescription
            customActions = buildList {
                if (latestCanMoveUp) {
                    add(
                        CustomAccessibilityAction(moveUpLabel) {
                            latestOnMoveBy(-1)
                            true
                        },
                    )
                }
                if (latestCanMoveDown) {
                    add(
                        CustomAccessibilityAction(moveDownLabel) {
                            latestOnMoveBy(1)
                            true
                        },
                    )
                }
            }
        }

    ZenCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 6.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = dragHandleModifier,
                contentAlignment = Alignment.Center,
            ) {
                ActionIcon(
                    type = ActionIconType.DRAG,
                    modifier = Modifier.size(16.dp),
                    tint = mutedContentColor(),
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = CityCatalog.displayName(zoneId),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (dst) {
                        Spacer(Modifier.width(6.dp))
                        TagPill(text = stringResource(R.string.world_dst))
                    }
                }
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TagPill(text = dayLabel)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = offsetMinutesText(offset),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedContentColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = TimeFormat.formatHourMinute(nowMillis, zoneId),
                style = clockDigitsStyle(36, FontWeight.W300),
                color = colors.onSurface,
                maxLines = 1,
            )
            IconButton(
                onClick = {
                    haptics(ClockHaptic.CLICK)
                    onRemove()
                },
                interactionSource = closeInteraction,
                modifier = Modifier.graphicsLayer {
                    scaleX = closeScale
                    scaleY = closeScale
                },
            ) {
                ActionIcon(
                    type = ActionIconType.CLOSE,
                    modifier = Modifier.size(16.dp),
                    tint = mutedContentColor(),
                    contentDescription = stringResource(R.string.world_remove, CityCatalog.displayName(zoneId)),
                )
            }
        }
    }
}

@Composable
private fun AddCityDialog(
    existing: Set<String>,
    localZoneId: String,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = ClockDesign.palette
    var query by remember { mutableStateOf("") }
    val nowMillis = remember { System.currentTimeMillis() }
    val groups = remember(query, existing) { CityCatalog.grouped(query, existing) }
    val allAdded = CityCatalog.cities.all { it.zoneId in existing }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        shape = ClockLargeShape,
        title = {
            Text(
                text = stringResource(R.string.world_add_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.world_search_hint)) },
                    singleLine = true,
                    shape = ClockSmallShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outlineVariant,
                        focusedContainerColor = palette.editorField,
                        unfocusedContainerColor = palette.editorField,
                        cursorColor = colors.primary,
                    ),
                )
                Spacer(Modifier.height(10.dp))
                when {
                    allAdded -> DialogHint(stringResource(R.string.world_all_added))
                    groups.isEmpty() -> DialogHint(stringResource(R.string.world_no_result))
                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                    ) {
                        groups.forEach { group ->
                            item(key = "header-${group.letter}") {
                                CityGroupHeader(letter = group.letter)
                            }
                            items(group.cities, key = { it.zoneId }) { city ->
                                val offset = WorldClock.offsetMinutesBetween(localZoneId, city.zoneId, nowMillis)
                                val interaction = remember(city.zoneId) { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem()
                                        .clip(ClockSmallShape)
                                        .clickableWithFeedback(
                                            interactionSource = interaction,
                                            pressedScale = 0.98f,
                                            haptic = ClockHaptic.TICK,
                                            role = Role.Button,
                                        ) { onAdd(city.zoneId) }
                                        .padding(horizontal = 10.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = city.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = colors.onSurface,
                                        )
                                        Text(
                                            text = offsetMinutesText(offset),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = mutedContentColor(),
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = TimeFormat.formatHourMinute(nowMillis, city.zoneId),
                                        style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers),
                                        color = mutedContentColor(),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        ActionIcon(
                                            type = ActionIconType.PLUS,
                                            modifier = Modifier.size(15.dp),
                                            tint = colors.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                interactionSource = remember { MutableInteractionSource() },
            ) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun BaseZoneDialog(
    systemZoneId: String,
    selectedZoneId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = ClockDesign.palette
    var query by remember { mutableStateOf("") }
    val nowMillis = remember { System.currentTimeMillis() }
    val groups = remember(query) { CityCatalog.grouped(query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        shape = ClockLargeShape,
        title = {
            Text(
                text = stringResource(R.string.world_base_zone_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.world_search_hint)) },
                    singleLine = true,
                    shape = ClockSmallShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outlineVariant,
                        focusedContainerColor = palette.editorField,
                        unfocusedContainerColor = palette.editorField,
                        cursorColor = colors.primary,
                    ),
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                ) {
                    item(key = "system") {
                        ZoneOptionRow(
                            title = stringResource(
                                R.string.world_base_zone_system_option,
                                TimeFormat.zoneDisplayTitle(systemZoneId),
                            ),
                            subtitle = stringResource(R.string.world_base_zone_system_desc),
                            time = TimeFormat.formatHourMinute(nowMillis, systemZoneId),
                            selected = selectedZoneId == null,
                            onClick = { onSelect(null) },
                        )
                    }
                    groups.forEach { group ->
                        item(key = "header-${group.letter}") {
                            CityGroupHeader(letter = group.letter)
                        }
                        items(group.cities, key = { it.zoneId }) { city ->
                            ZoneOptionRow(
                                title = city.name,
                                subtitle = stringResource(
                                    R.string.world_base_zone_city_desc,
                                    TimeFormat.zoneDisplayTitle(city.zoneId),
                                    zoneOffsetLabel(city.zoneId),
                                ),
                                time = TimeFormat.formatHourMinute(nowMillis, city.zoneId),
                                selected = selectedZoneId == city.zoneId,
                                onClick = { onSelect(city.zoneId) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                interactionSource = remember { MutableInteractionSource() },
            ) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun ZoneOptionRow(
    title: String,
    subtitle: String,
    time: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember(title) { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ClockSmallShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                pressedScale = 0.98f,
                haptic = ClockHaptic.TICK,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) colors.primary else colors.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = mutedContentColor(),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = time,
            style = MaterialTheme.typography.bodyMedium.merge(TabularNumbers),
            color = mutedContentColor(),
        )
        if (selected) {
            Spacer(Modifier.width(10.dp))
            ActionIcon(
                type = ActionIconType.CHECK,
                modifier = Modifier.size(18.dp),
                tint = colors.primary,
            )
        }
    }
}

@Composable
private fun CityGroupHeader(letter: String) {
    Text(
        text = letter,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, top = 8.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun DialogHint(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(vertical = 14.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = mutedContentColor(),
    )
}
