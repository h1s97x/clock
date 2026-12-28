package com.zenkit.clock.stopwatch

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.Stopwatch
import com.zenkit.clock.domain.time.StopwatchState
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.ui.PrimaryActionButton
import com.zenkit.clock.ui.SecondaryActionButton
import com.zenkit.clock.ui.TagPill
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.rememberElapsedRealtime

@Composable
fun StopwatchScreen(viewModel: StopwatchViewModel) {
    val state by viewModel.state.collectAsState()
    val running = state.status == StopwatchState.Status.RUNNING
    val elapsedNow = rememberElapsedRealtime(intervalMs = 32L, active = running)
    val elapsed = Stopwatch.elapsedMillis(state, elapsedNow)
    val laps = remember(state.lapEndMillis) { Stopwatch.laps(state) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(32.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = TimeFormat.formatStopwatch(elapsed),
                style = clockDigitsStyle(size = 54, weight = FontWeight.W300),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )
        }

        Spacer(Modifier.height(28.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (running) {
                SecondaryActionButton(
                    text = stringResource(R.string.stopwatch_lap),
                    onClick = { viewModel.lap() },
                    modifier = Modifier.weight(1f),
                )
            } else {
                SecondaryActionButton(
                    text = stringResource(R.string.stopwatch_reset),
                    onClick = { viewModel.reset() },
                    modifier = Modifier.weight(1f),
                    enabled = state.status != StopwatchState.Status.IDLE || elapsed > 0L,
                )
            }
            PrimaryActionButton(
                text = when (state.status) {
                    StopwatchState.Status.IDLE -> stringResource(R.string.stopwatch_start)
                    StopwatchState.Status.RUNNING -> stringResource(R.string.stopwatch_pause)
                    StopwatchState.Status.PAUSED -> stringResource(R.string.stopwatch_resume)
                },
                onClick = { viewModel.toggleStartPause() },
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(24.dp))

        if (laps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.stopwatch_empty_laps),
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedContentColor(),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            val fastest = laps.minOf { it.lapMillis }
            val slowest = laps.maxOf { it.lapMillis }
            val highlight = laps.size >= 2 && fastest != slowest

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.stopwatch_laps_title),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    color = mutedContentColor(),
                )
                Text(
                    text = stringResource(R.string.stopwatch_split),
                    modifier = Modifier.width(88.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = mutedContentColor(),
                    textAlign = TextAlign.End,
                )
                Text(
                    text = stringResource(R.string.stopwatch_total),
                    modifier = Modifier.width(98.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = mutedContentColor(),
                    textAlign = TextAlign.End,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(laps.asReversed(), key = { it.index }) { lap ->
                    val isFastest = highlight && lap.lapMillis == fastest
                    val isSlowest = highlight && lap.lapMillis == slowest
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.stopwatch_lap_number, lap.index),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (isFastest) {
                                    Spacer(Modifier.width(6.dp))
                                    TagPill(text = stringResource(R.string.stopwatch_fastest))
                                }
                                if (isSlowest) {
                                    Spacer(Modifier.width(6.dp))
                                    TagPill(text = stringResource(R.string.stopwatch_slowest))
                                }
                            }
                            Text(
                                text = TimeFormat.formatStopwatch(lap.lapMillis),
                                modifier = Modifier.width(88.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                textAlign = TextAlign.End,
                            )
                            Text(
                                text = TimeFormat.formatStopwatch(lap.totalMillis),
                                modifier = Modifier.width(98.dp),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = mutedContentColor(),
                                textAlign = TextAlign.End,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                    }
                }
            }
        }
    }
}
