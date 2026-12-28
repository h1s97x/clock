package com.zenkit.clock.worldclock

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.domain.time.WorldClock
import com.zenkit.clock.ui.ActionIcon
import com.zenkit.clock.ui.ActionIconType
import com.zenkit.clock.ui.ClockFab
import com.zenkit.clock.ui.TabularNumbers
import com.zenkit.clock.ui.TagPill
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.offsetMinutesText
import com.zenkit.clock.ui.rememberWallClockMillis
import com.zenkit.clock.ui.theme.ClockCardShape
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WorldClockScreen(viewModel: WorldClockViewModel) {
    val zoneIds by viewModel.zoneIds.collectAsState()
    val now = rememberWallClockMillis(200L)
    val localZone = remember { ZoneId.systemDefault() }
    val localZoneId = localZone.id
    val localDate = remember(now) { Instant.ofEpochMilli(now).atZone(localZone).toLocalDate() }
    var showAdd by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.tab_world_clock),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            item {
                DialCard(nowMillis = now, localZoneId = localZoneId, localDate = localDate)
            }
            items(zoneIds, key = { it }) { zoneId ->
                CityCard(
                    zoneId = zoneId,
                    nowMillis = now,
                    localZoneId = localZoneId,
                    onRemove = { viewModel.removeCity(zoneId) },
                )
            }
            if (zoneIds.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.world_empty_list),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedContentColor(),
                        textAlign = TextAlign.Center,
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
    }

    if (showAdd) {
        AddCityDialog(
            existing = zoneIds.toSet(),
            localZoneId = localZoneId,
            onAdd = { zoneId ->
                viewModel.addCity(zoneId)
                showAdd = false
            },
            onDismiss = { showAdd = false },
        )
    }
}

@Composable
private fun DialCard(nowMillis: Long, localZoneId: String, localDate: LocalDate) {
    ZenCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnalogClock(nowMillis = nowMillis, modifier = Modifier.size(250.dp))
            Spacer(Modifier.height(14.dp))
            Text(
                text = "${TimeFormat.zoneDisplayTitle(localZoneId)} | ${TimeFormat.formatShortDate(localDate)} ${TimeFormat.weekdayShort(localDate.dayOfWeek)}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun AnalogClock(nowMillis: Long, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val zone = remember { ZoneId.systemDefault() }
    val tickColor = colors.onSurface
    val secondColor = colors.primary

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val zoned = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val seconds = zoned.second + zoned.nano / 1_000_000_000f
        val minutes = zoned.minute + seconds / 60f
        val hours = (zoned.hour % 12) + minutes / 60f

        // Face and outer rim
        drawCircle(color = colors.surface, radius = radius, center = center)
        drawCircle(
            color = colors.primary.copy(alpha = 0.05f),
            radius = radius * 0.94f,
            center = center,
        )
        drawCircle(
            color = colors.outlineVariant,
            radius = radius - 1.dp.toPx(),
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )

        // Minute ticks (60) and thicker hour ticks (12)
        for (i in 0 until 60) {
            val angle = Math.toRadians(i * 6.0 - 90.0)
            val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
            val isMajor = i % 5 == 0
            val inner = radius * if (isMajor) 0.845f else 0.885f
            val outer = radius * 0.935f
            drawLine(
                color = tickColor.copy(alpha = if (isMajor) 0.62f else 0.28f),
                start = center + dir * inner,
                end = center + dir * outer,
                strokeWidth = if (isMajor) 2.4.dp.toPx() else 1.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Hour numerals 1..12
        val numeralPaint = android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            textSize = 15.sp.toPx()
            color = tickColor.copy(alpha = 0.86f).toArgb()
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        for (h in 1..12) {
            val angle = Math.toRadians(h * 30.0 - 90.0)
            val x = center.x + (cos(angle) * radius * 0.715f).toFloat()
            val y = center.y + (sin(angle) * radius * 0.715f).toFloat()
            drawContext.canvas.nativeCanvas.drawText(
                h.toString(),
                x,
                y + numeralPaint.textSize * 0.36f,
                numeralPaint,
            )
        }

        // Hour hand
        val hourAngle = Math.toRadians(hours / 12.0 * 360.0 - 90.0)
        val hourDir = Offset(cos(hourAngle).toFloat(), sin(hourAngle).toFloat())
        drawLine(
            color = tickColor,
            start = center - hourDir * (radius * 0.10f),
            end = center + hourDir * (radius * 0.46f),
            strokeWidth = 5.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Minute hand
        val minuteAngle = Math.toRadians(minutes / 60.0 * 360.0 - 90.0)
        val minuteDir = Offset(cos(minuteAngle).toFloat(), sin(minuteAngle).toFloat())
        drawLine(
            color = tickColor,
            start = center - minuteDir * (radius * 0.12f),
            end = center + minuteDir * (radius * 0.68f),
            strokeWidth = 3.6.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Blue second hand with a short tail
        val secondAngle = Math.toRadians(seconds / 60.0 * 360.0 - 90.0)
        val secondDir = Offset(cos(secondAngle).toFloat(), sin(secondAngle).toFloat())
        drawLine(
            color = secondColor,
            start = center - secondDir * (radius * 0.16f),
            end = center + secondDir * (radius * 0.80f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(color = secondColor, radius = 5.dp.toPx(), center = center)
        drawCircle(color = colors.surface, radius = 2.2.dp.toPx(), center = center)
    }
}

@Composable
private fun CityCard(
    zoneId: String,
    nowMillis: Long,
    localZoneId: String,
    onRemove: () -> Unit,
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

    ZenCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 6.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
            IconButton(onClick = onRemove) {
                ActionIcon(
                    type = ActionIconType.CLOSE,
                    modifier = Modifier.size(16.dp),
                    tint = mutedContentColor(),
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
    var query by remember { mutableStateOf("") }
    val nowMillis = remember { System.currentTimeMillis() }
    val results = remember(query, existing) { CityCatalog.search(query, existing) }
    val allAdded = CityCatalog.cities.all { it.zoneId in existing }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = ClockCardShape,
        title = {
            Text(
                text = stringResource(R.string.world_add_title),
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
                )
                Spacer(Modifier.height(10.dp))
                when {
                    allAdded -> DialogHint(stringResource(R.string.world_all_added))
                    results.isEmpty() -> DialogHint(stringResource(R.string.world_no_result))
                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                    ) {
                        items(results, key = { it.zoneId }) { city ->
                            val offset = WorldClock.offsetMinutesBetween(localZoneId, city.zoneId, nowMillis)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onAdd(city.zoneId) }
                                    .padding(vertical = 11.dp),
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
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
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
