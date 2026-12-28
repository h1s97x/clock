package com.zenkit.clock.worldclock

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.domain.time.WorldClock
import com.zenkit.clock.ui.TagPill
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.offsetMinutesText
import com.zenkit.clock.ui.rememberWallClockMillis
import com.zenkit.clock.ui.utcOffsetLabel
import java.time.Instant
import java.time.ZoneId

@Composable
fun WorldClockScreen(viewModel: WorldClockViewModel) {
    val zoneIds by viewModel.zoneIds.collectAsState()
    val now = rememberWallClockMillis(1_000L)
    val localZoneId = remember { ZoneId.systemDefault().id }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "local") {
                LocalTimeCard(nowMillis = now, localZoneId = localZoneId)
            }
            items(zoneIds, key = { it }) { zoneId ->
                WorldCityCard(
                    zoneId = zoneId,
                    localZoneId = localZoneId,
                    nowMillis = now,
                    onRemove = { viewModel.removeCity(zoneId) },
                )
            }
            if (zoneIds.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.world_empty_list),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 32.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedContentColor(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.world_add),
            )
        }
    }

    if (showAddDialog) {
        AddCityDialog(
            existingZoneIds = zoneIds.toSet(),
            nowMillis = now,
            onDismiss = { showAddDialog = false },
            onSelect = { zoneId ->
                viewModel.addCity(zoneId)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun LocalTimeCard(nowMillis: Long, localZoneId: String) {
    val cityName = CityCatalog.displayName(localZoneId)
    val offsetLabel = utcOffsetLabel(ZoneId.of(localZoneId).rules.getOffset(Instant.ofEpochMilli(nowMillis)))
    ZenCard(containerColor = MaterialTheme.colorScheme.primary) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.world_local_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$cityName · $offsetLabel",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = TimeFormat.formatHourMinute(nowMillis, localZoneId),
                style = clockDigitsStyle(size = 36, weight = FontWeight.W400),
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WorldCityCard(
    zoneId: String,
    localZoneId: String,
    nowMillis: Long,
    onRemove: () -> Unit,
) {
    val cityName = CityCatalog.displayName(zoneId)
    val timeText = TimeFormat.formatHourMinute(nowMillis, zoneId)
    val offsetMinutes = WorldClock.offsetMinutesBetween(localZoneId, zoneId, nowMillis)
    val dayOffset = WorldClock.dateOffsetDays(nowMillis, localZoneId, zoneId)
    val isDst = WorldClock.isDaylightSavingAt(nowMillis, zoneId)
    val targetOffset = utcOffsetLabel(ZoneId.of(zoneId).rules.getOffset(Instant.ofEpochMilli(nowMillis)))

    ZenCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = cityName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isDst) {
                        Spacer(Modifier.width(6.dp))
                        TagPill(
                            text = stringResource(R.string.world_dst),
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$zoneId · $targetOffset",
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = timeText,
                    style = clockDigitsStyle(size = 30, weight = FontWeight.W400),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DayOffsetTag(dayOffset = dayOffset, nowMillis = nowMillis, zoneId = zoneId)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = offsetMinutesText(offsetMinutes),
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedContentColor(),
                        maxLines = 1,
                    )
                }
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.world_remove, cityName),
                    tint = mutedContentColor(),
                )
            }
        }
    }
}

@Composable
private fun DayOffsetTag(dayOffset: Int, nowMillis: Long, zoneId: String) {
    val label = when (dayOffset) {
        0 -> stringResource(R.string.world_today)
        1 -> stringResource(R.string.world_tomorrow)
        -1 -> stringResource(R.string.world_yesterday)
        else -> TimeFormat.formatShortDate(WorldClock.dateAt(nowMillis, zoneId))
    }
    TagPill(
        text = label,
        containerColor = if (dayOffset == 0) {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
        },
    )
}

@Composable
private fun AddCityDialog(
    existingZoneIds: Set<String>,
    nowMillis: Long,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query, existingZoneIds) { CityCatalog.search(query, existingZoneIds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.world_add_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.world_search_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                )
                Spacer(Modifier.height(12.dp))
                if (results.isEmpty()) {
                    Text(
                        text = stringResource(
                            if (query.isBlank()) R.string.world_all_added else R.string.world_no_result,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedContentColor(),
                        textAlign = TextAlign.Center,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                    ) {
                        items(results, key = { it.zoneId }) { city ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelect(city.zoneId) }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = city.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        text = city.zoneId,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = mutedContentColor(),
                                    )
                                }
                                Text(
                                    text = TimeFormat.formatHourMinute(nowMillis, city.zoneId),
                                    style = bodyClockStyle(),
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
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun bodyClockStyle() = clockDigitsStyle(size = 18, weight = FontWeight.W400)
