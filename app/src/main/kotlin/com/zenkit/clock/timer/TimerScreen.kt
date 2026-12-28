package com.zenkit.clock.timer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.Countdown
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.ui.NavIconType
import com.zenkit.clock.ui.NavTabIcon
import com.zenkit.clock.ui.PrimaryActionButton
import com.zenkit.clock.ui.SmallPillButton
import com.zenkit.clock.ui.TimerAlert
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.durationMillisText
import com.zenkit.clock.ui.durationMinutesText
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.rememberWallClockMillis
import com.zenkit.common.designsystem.ZenKitShapes

private val QUICK_PRESET_MINUTES = listOf(1, 3, 5, 10, 15, 30, 60)

@Composable
fun TimerScreen(viewModel: TimerViewModel) {
    val timers by viewModel.timers.collectAsState()
    val now = rememberWallClockMillis(intervalMs = 100L)
    LaunchedEffect(now) { viewModel.tick(now) }

    val context = LocalContext.current
    val finishedIds = remember(timers) {
        timers.filter { it.state.status == CountdownState.Status.FINISHED }.map { it.id }
    }
    val knownFinished = remember { mutableStateListOf<Long>().apply { addAll(finishedIds) } }
    LaunchedEffect(finishedIds) {
        if (finishedIds.any { it !in knownFinished }) {
            TimerAlert.trigger(context)
        }
        knownFinished.clear()
        knownFinished.addAll(finishedIds)
    }

    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (timers.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NavTabIcon(
                    type = NavIconType.TIMER,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.timer_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.timer_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedContentColor(),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                PrimaryActionButton(
                    text = stringResource(R.string.timer_add),
                    onClick = { showAddDialog = true },
                    modifier = Modifier.widthIn(min = 190.dp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(timers, key = { it.id }) { timer ->
                    TimerCard(
                        timer = timer,
                        nowMillis = now,
                        onStart = { viewModel.start(timer.id) },
                        onPause = { viewModel.pause(timer.id) },
                        onResume = { viewModel.resume(timer.id) },
                        onRestart = { viewModel.restart(timer.id) },
                        onReset = { viewModel.reset(timer.id) },
                        onDelete = { viewModel.remove(timer.id) },
                    )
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
                    contentDescription = stringResource(R.string.timer_add),
                )
            }
        }
    }

    if (showAddDialog) {
        AddTimerDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { durationMillis ->
                viewModel.addTimer(durationMillis, startNow = true)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun TimerCard(
    timer: CountdownTimer,
    nowMillis: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
) {
    val state = timer.state
    val remaining = Countdown.remaining(state, nowMillis)
    val duration = state.durationMillis.coerceAtLeast(1L)
    val progress = (remaining.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val finished = state.status == CountdownState.Status.FINISHED
    val statusText = when (state.status) {
        CountdownState.Status.IDLE -> stringResource(R.string.timer_status_idle)
        CountdownState.Status.RUNNING -> stringResource(R.string.timer_status_running)
        CountdownState.Status.PAUSED -> stringResource(R.string.timer_status_paused)
        CountdownState.Status.FINISHED -> stringResource(R.string.timer_status_finished)
    }

    ZenCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = durationMillisText(state.durationMillis),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (finished) MaterialTheme.colorScheme.primary else mutedContentColor(),
                    )
                }
                Text(
                    text = TimeFormat.formatCountdown(remaining),
                    style = clockDigitsStyle(size = 32, weight = FontWeight.W300),
                    color = if (finished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(ZenKitShapes.Pill)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(ZenKitShapes.Pill)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDelete) {
                    Text(
                        text = stringResource(R.string.timer_delete),
                        color = mutedContentColor(),
                    )
                }
                Spacer(Modifier.weight(1f))
                when (state.status) {
                    CountdownState.Status.IDLE -> {
                        SmallPillButton(
                            text = stringResource(R.string.timer_start),
                            onClick = onStart,
                        )
                    }

                    CountdownState.Status.RUNNING -> {
                        TextButton(onClick = onReset) {
                            Text(stringResource(R.string.timer_reset))
                        }
                        SmallPillButton(
                            text = stringResource(R.string.timer_pause),
                            onClick = onPause,
                        )
                    }

                    CountdownState.Status.PAUSED -> {
                        TextButton(onClick = onReset) {
                            Text(stringResource(R.string.timer_reset))
                        }
                        SmallPillButton(
                            text = stringResource(R.string.timer_resume),
                            onClick = onResume,
                        )
                    }

                    CountdownState.Status.FINISHED -> {
                        TextButton(onClick = onReset) {
                            Text(stringResource(R.string.timer_reset))
                        }
                        SmallPillButton(
                            text = stringResource(R.string.timer_restart),
                            onClick = onRestart,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddTimerDialog(
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    var hours by rememberSaveable { mutableIntStateOf(0) }
    var minutes by rememberSaveable { mutableIntStateOf(5) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    val totalMillis = (hours * 3600L + minutes * 60L + seconds) * 1000L

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(stringResource(R.string.timer_add_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = TimeFormat.formatDurationClock(totalMillis),
                    style = clockDigitsStyle(size = 40, weight = FontWeight.W300),
                    color = if (totalMillis > 0L) MaterialTheme.colorScheme.onSurface else mutedContentColor(),
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    NumberStepper(
                        label = stringResource(R.string.timer_hours),
                        value = hours,
                        onDecrease = { hours = (hours + 23) % 24 },
                        onIncrease = { hours = (hours + 1) % 24 },
                    )
                    NumberStepper(
                        label = stringResource(R.string.timer_minutes),
                        value = minutes,
                        onDecrease = { minutes = (minutes + 59) % 60 },
                        onIncrease = { minutes = (minutes + 1) % 60 },
                    )
                    NumberStepper(
                        label = stringResource(R.string.timer_seconds),
                        value = seconds,
                        onDecrease = { seconds = (seconds + 59) % 60 },
                        onIncrease = { seconds = (seconds + 1) % 60 },
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QUICK_PRESET_MINUTES.forEach { preset ->
                        val presetMillis = preset * 60_000L
                        FilterChip(
                            selected = totalMillis == presetMillis,
                            onClick = {
                                hours = preset / 60
                                minutes = preset % 60
                                seconds = 0
                            },
                            label = { Text(durationMinutesText(preset)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            border = null,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(totalMillis) },
                enabled = totalMillis > 0L,
                shape = ZenKitShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                ),
            ) {
                Text(stringResource(R.string.timer_start))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun NumberStepper(
    label: String,
    value: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = mutedContentColor(),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = TimeFormat.formatTwoDigits(value),
            style = clockDigitsStyle(size = 28, weight = FontWeight.W300),
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StepButton(symbol = "−", onClick = onDecrease)
            StepButton(symbol = "+", onClick = onIncrease)
        }
    }
}

@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.size(36.dp),
        contentPadding = PaddingValues(0.dp),
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Text(text = symbol, fontSize = 18.sp, textAlign = TextAlign.Center)
    }
}
