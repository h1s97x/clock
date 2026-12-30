package com.zenkit.clock.timer

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zenkit.clock.R
import com.zenkit.clock.alarm.AlarmNotifier
import com.zenkit.clock.domain.time.Countdown
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.domain.time.TimerPreset
import com.zenkit.clock.ui.ActionIcon
import com.zenkit.clock.ui.ActionIconType
import com.zenkit.clock.ui.ClockFab
import com.zenkit.clock.ui.ClockHaptic
import com.zenkit.clock.ui.ClockMotion
import com.zenkit.clock.ui.ScreenTitle
import com.zenkit.clock.ui.SmallPillButton
import com.zenkit.clock.ui.TabularNumbers
import com.zenkit.clock.ui.TimerAlert
import com.zenkit.clock.ui.WheelPicker
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clickableWithFeedback
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.durationMillisText
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.rememberClockHaptics
import com.zenkit.clock.ui.rememberPressedScale
import com.zenkit.clock.ui.rememberWallClockMillis
import com.zenkit.clock.ui.theme.ClockCardShape
import com.zenkit.clock.ui.theme.ClockDesign
import com.zenkit.clock.ui.theme.ClockLargeShape
import com.zenkit.clock.ui.theme.ClockPillShape
import com.zenkit.clock.ui.theme.ClockSmallShape

private data class PresetDraft(
    val id: Long,
    val name: String,
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
)

@Composable
fun TimerScreen(viewModel: TimerViewModel) {
    val timers by viewModel.timers.collectAsState()
    val presets by viewModel.presets.collectAsState()
    val context = LocalContext.current
    // Background timer completion alerts are delivered as notifications; ask before starting one.
    var notificationsAllowed by remember { mutableStateOf(AlarmNotifier.canPostNotifications(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsAllowed = AlarmNotifier.canPostNotifications(context)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAllowed = AlarmNotifier.canPostNotifications(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AlarmNotifier.canPostNotifications(context)) {
            runCatching { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    // Only tick while at least one timer is running; idle / paused / finished cards are static.
    val hasRunning = timers.any { it.state.status == CountdownState.Status.RUNNING }
    val now = rememberWallClockMillis(100L, active = hasRunning)
    // When a timer finishes while this screen is visible, start the same foreground ringing
    // service as background finishes so it keeps ringing with「停止 / 再来一次」until dismissed.
    LaunchedEffect(now) {
        val finishedIds = viewModel.tick(now)
        if (finishedIds.isNotEmpty()) {
            val finished = viewModel.timers.value.filter { it.id in finishedIds }
            var fallbackBeep = false
            finished.forEach { timer ->
                if (!TimerRingService.start(context, timer)) fallbackBeep = true
            }
            if (fallbackBeep) TimerAlert.trigger(context)
        }
    }

    var hours by rememberSaveable { mutableIntStateOf(0) }
    var minutes by rememberSaveable { mutableIntStateOf(5) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    val totalMillis = (hours * 3600L + minutes * 60L + seconds) * 1000L
    var presetDraft by remember { mutableStateOf<PresetDraft?>(null) }
    var pendingDelete by remember { mutableStateOf<TimerPreset?>(null) }
    val haptics = rememberClockHaptics()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 130.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "title") {
                ScreenTitle(
                    text = stringResource(R.string.timer_title),
                    modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsAllowed) {
                item(key = "permission") {
                    ZenCard(modifier = Modifier.fillMaxWidth().animateItem()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.timer_permission_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.timer_permission_text),
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedContentColor(),
                            )
                            Spacer(Modifier.height(6.dp))
                            TextButton(
                                onClick = {
                                    haptics(ClockHaptic.CLICK)
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            },
                                        )
                                    }
                                },
                                interactionSource = remember { MutableInteractionSource() },
                            ) {
                                Text(
                                    text = stringResource(R.string.timer_permission_action),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }

            if (timers.isNotEmpty()) {
                item(key = "timers-header") {
                    Text(
                        text = stringResource(R.string.timer_background_section),
                        modifier = Modifier.padding(start = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = mutedContentColor(),
                    )
                }
                // Namespaced keys: timers and presets live in the same LazyColumn and both start ids at 1.
                items(timers, key = { "timer-${it.id}" }) { timer ->
                    ActiveTimerCard(
                        timer = timer,
                        nowMillis = now,
                        onStart = {
                            ensureNotificationPermission()
                            viewModel.start(timer.id)
                        },
                        onPause = { viewModel.pause(timer.id) },
                        onResume = {
                            ensureNotificationPermission()
                            viewModel.resume(timer.id)
                        },
                        onRestart = {
                            ensureNotificationPermission()
                            viewModel.restart(timer.id)
                        },
                        onClose = { viewModel.remove(timer.id) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            // Duration wheel picker
            item(key = "wheels") {
                ZenCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            WheelColumn(label = stringResource(R.string.timer_hours)) {
                                WheelPicker(
                                    count = 24,
                                    initialIndex = hours,
                                    onSelected = { hours = it },
                                    width = 76.dp,
                                    itemHeight = 50.dp,
                                    contentDescription = stringResource(R.string.timer_hours),
                                )
                            }
                            WheelColon()
                            WheelColumn(label = stringResource(R.string.timer_minutes)) {
                                WheelPicker(
                                    count = 60,
                                    initialIndex = minutes,
                                    onSelected = { minutes = it },
                                    width = 76.dp,
                                    itemHeight = 50.dp,
                                    contentDescription = stringResource(R.string.timer_minutes),
                                )
                            }
                            WheelColon()
                            WheelColumn(label = stringResource(R.string.timer_seconds)) {
                                WheelPicker(
                                    count = 60,
                                    initialIndex = seconds,
                                    onSelected = { seconds = it },
                                    width = 76.dp,
                                    itemHeight = 50.dp,
                                    contentDescription = stringResource(R.string.timer_seconds),
                                )
                            }
                        }
                    }
                }
            }

            // Presets header
            item(key = "presets-header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.timer_presets_title),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(
                        onClick = {
                            haptics(ClockHaptic.CLICK)
                            presetDraft = PresetDraft(id = 0L, name = "", hours = 0, minutes = 10, seconds = 0)
                        },
                        interactionSource = remember { MutableInteractionSource() },
                    ) {
                        Text(
                            text = stringResource(R.string.timer_preset_add),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            if (presets.isEmpty()) {
                item(key = "presets-empty") {
                    Text(
                        text = stringResource(R.string.timer_preset_empty),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedContentColor(),
                    )
                }
            } else {
                items(presets, key = { "preset-${it.id}" }) { preset ->
                    PresetRow(
                        preset = preset,
                        onStart = {
                            ensureNotificationPermission()
                            viewModel.startPreset(preset)
                        },
                        onEdit = {
                            val parts = TimeFormat.splitDuration(preset.durationMillis)
                            presetDraft = PresetDraft(
                                id = preset.id,
                                name = preset.name,
                                hours = parts.hours.coerceAtMost(23),
                                minutes = parts.minutes,
                                seconds = parts.seconds,
                            )
                        },
                        onDelete = { pendingDelete = preset },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }

        ClockFab(
            onClick = {
                if (totalMillis > 0) {
                    ensureNotificationPermission()
                    viewModel.addTimer(totalMillis, startNow = true)
                }
            },
            icon = ActionIconType.PLAY,
            contentDescription = stringResource(R.string.timer_start_custom),
            enabled = totalMillis > 0,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 104.dp),
        )
    }

    presetDraft?.let { draft ->
        PresetEditorDialog(
            draft = draft,
            onDismiss = { presetDraft = null },
            onSave = { name, durationMillis, id ->
                viewModel.savePreset(name, durationMillis, id)
                presetDraft = null
            },
        )
    }

    pendingDelete?.let { preset ->
        val colors = MaterialTheme.colorScheme
        val palette = ClockDesign.palette
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = palette.card,
            shape = ClockLargeShape,
            title = {
                Text(
                    text = stringResource(R.string.timer_preset_delete_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.timer_preset_delete_message, preset.name),
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics(ClockHaptic.CLICK)
                        viewModel.deletePreset(preset.id)
                        pendingDelete = null
                    },
                    interactionSource = remember { MutableInteractionSource() },
                ) {
                    Text(text = stringResource(R.string.action_delete), color = colors.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDelete = null },
                    interactionSource = remember { MutableInteractionSource() },
                ) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun WheelColumn(label: String, picker: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        picker()
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = mutedContentColor(),
        )
    }
}

@Composable
private fun WheelColon() {
    Box(
        modifier = Modifier
            .height(150.dp)
            .padding(horizontal = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = ":",
            fontSize = 28.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ActiveTimerCard(
    timer: CountdownTimer,
    nowMillis: Long,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val palette = ClockDesign.palette
    val haptics = rememberClockHaptics()
    val state = timer.state
    val status = state.status
    val remaining = Countdown.remaining(state, nowMillis)
    val duration = state.durationMillis
    val fraction = if (duration > 0) (remaining.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val title = timer.label.ifBlank { durationMillisText(duration) }
    val statusText = stringResource(
        when (status) {
            CountdownState.Status.IDLE -> R.string.timer_status_idle
            CountdownState.Status.RUNNING -> R.string.timer_status_running
            CountdownState.Status.PAUSED -> R.string.timer_status_paused
            CountdownState.Status.FINISHED -> R.string.timer_status_finished
        },
    )

    // Smooth hand-off between states: card tint, digits colour and the progress fill all ease.
    val container by animateColorAsState(
        targetValue = if (status == CountdownState.Status.FINISHED) {
            lerp(colors.surface, colors.primaryContainer, if (palette.isDark) 0.42f else 0.6f)
        } else {
            colors.surface
        },
        animationSpec = tween(ClockMotion.SLOW_MS),
        label = "timer-card",
    )
    val statusColor by animateColorAsState(
        targetValue = when (status) {
            CountdownState.Status.RUNNING, CountdownState.Status.FINISHED -> colors.primary
            else -> mutedContentColor()
        },
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "timer-status",
    )
    val digitsColor by animateColorAsState(
        targetValue = when (status) {
            CountdownState.Status.FINISHED -> colors.primary
            CountdownState.Status.PAUSED -> colors.onSurface.copy(alpha = 0.55f)
            else -> colors.onSurface
        },
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "timer-digits",
    )
    val progress by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(180, easing = LinearEasing),
        label = "timer-progress",
    )
    val barAlpha by animateFloatAsState(
        targetValue = if (status == CountdownState.Status.PAUSED) 0.45f else 1f,
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "timer-bar-alpha",
    )
    // Gentle breathing on the digits while the finished state waits to be acknowledged.
    val infinite = rememberInfiniteTransition(label = "timer-finished-pulse")
    val pulse = infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "timer-pulse-value",
    )
    val barBrush = if (status == CountdownState.Status.PAUSED) {
        Brush.horizontalGradient(listOf(colors.primary, colors.primary))
    } else {
        Brush.horizontalGradient(listOf(colors.primary, colors.secondary))
    }

    ZenCard(modifier = modifier, containerColor = container) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(3.dp))
                    AnimatedContent(
                        targetState = statusText,
                        transitionSpec = { fadeIn(tween(ClockMotion.FAST_MS)) togetherWith fadeOut(tween(90)) },
                        label = "timer-status-text",
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = TimeFormat.formatCountdown(remaining),
                    modifier = Modifier.graphicsLayer {
                        alpha = if (status == CountdownState.Status.FINISHED) pulse.value else 1f
                    },
                    style = clockDigitsStyle(38, FontWeight.W300),
                    color = digitsColor,
                    maxLines = 1,
                )
            }
            // Remaining-time progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .height(6.dp)
                    .clip(ClockPillShape)
                    .background(colors.onSurface.copy(alpha = 0.08f)),
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .graphicsLayer { alpha = barAlpha }
                            .clip(ClockPillShape)
                            .background(barBrush),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 14.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        haptics(ClockHaptic.CLICK)
                        onClose()
                    },
                    interactionSource = remember { MutableInteractionSource() },
                ) {
                    Text(
                        text = stringResource(
                            if (status == CountdownState.Status.FINISHED) R.string.timer_finished_close else R.string.timer_delete,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedContentColor(),
                    )
                }
                Spacer(Modifier.weight(1f))
                when (status) {
                    CountdownState.Status.RUNNING -> SmallPillButton(
                        text = stringResource(R.string.timer_pause),
                        onClick = onPause,
                    )

                    CountdownState.Status.PAUSED -> SmallPillButton(
                        text = stringResource(R.string.timer_resume),
                        onClick = onResume,
                    )

                    CountdownState.Status.FINISHED -> SmallPillButton(
                        text = stringResource(R.string.timer_restart),
                        onClick = onRestart,
                    )

                    CountdownState.Status.IDLE -> SmallPillButton(
                        text = stringResource(R.string.timer_start),
                        onClick = onStart,
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetRow(
    preset: TimerPreset,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = rememberClockHaptics()
    val interaction = remember { MutableInteractionSource() }
    val editInteraction = remember { MutableInteractionSource() }
    val deleteInteraction = remember { MutableInteractionSource() }
    val editScale = rememberPressedScale(editInteraction, pressedScale = 0.82f)
    val deleteScale = rememberPressedScale(deleteInteraction, pressedScale = 0.82f)

    ZenCard(
        modifier = modifier
            .clip(ClockCardShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                pressedScale = 0.985f,
                haptic = ClockHaptic.TICK,
                role = Role.Button,
                onClick = onStart,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = durationMillisText(preset.durationMillis),
                    style = MaterialTheme.typography.bodySmall.merge(TabularNumbers),
                    color = mutedContentColor(),
                )
            }
            IconButton(
                onClick = {
                    haptics(ClockHaptic.CLICK)
                    onEdit()
                },
                interactionSource = editInteraction,
                modifier = Modifier.graphicsLayer {
                    scaleX = editScale
                    scaleY = editScale
                },
            ) {
                ActionIcon(
                    type = ActionIconType.EDIT,
                    modifier = Modifier.size(18.dp),
                    tint = mutedContentColor(),
                    contentDescription = stringResource(R.string.timer_edit_desc, preset.name),
                )
            }
            IconButton(
                onClick = {
                    haptics(ClockHaptic.CLICK)
                    onDelete()
                },
                interactionSource = deleteInteraction,
                modifier = Modifier.graphicsLayer {
                    scaleX = deleteScale
                    scaleY = deleteScale
                },
            ) {
                ActionIcon(
                    type = ActionIconType.DELETE,
                    modifier = Modifier.size(18.dp),
                    tint = mutedContentColor(),
                    contentDescription = stringResource(R.string.timer_delete_desc, preset.name),
                )
            }
        }
    }
}

@Composable
private fun PresetEditorDialog(
    draft: PresetDraft,
    onDismiss: () -> Unit,
    onSave: (name: String, durationMillis: Long, id: Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val palette = ClockDesign.palette
    var name by remember(draft) { mutableStateOf(draft.name) }
    var hours by remember(draft) { mutableIntStateOf(draft.hours) }
    var minutes by remember(draft) { mutableIntStateOf(draft.minutes) }
    var seconds by remember(draft) { mutableIntStateOf(draft.seconds) }
    val totalMillis = (hours * 3600L + minutes * 60L + seconds) * 1000L
    val valid = name.isNotBlank() && totalMillis > 0

    val selectedStyle = TextStyle(
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )
    val unselectedStyle = TextStyle(
        fontSize = 17.sp,
        fontWeight = FontWeight.Normal,
        fontFeatureSettings = "tnum",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        shape = ClockLargeShape,
        title = {
            Text(
                text = stringResource(
                    if (draft.id == 0L) R.string.timer_preset_create_title else R.string.timer_preset_edit_title,
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(12) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.timer_preset_name)) },
                    placeholder = { Text(stringResource(R.string.timer_preset_name_hint)) },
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
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.Top,
                ) {
                    WheelColumn(label = stringResource(R.string.timer_hours)) {
                        WheelPicker(
                            count = 24,
                            initialIndex = hours,
                            onSelected = { hours = it },
                            width = 62.dp,
                            itemHeight = 44.dp,
                            contentDescription = stringResource(R.string.timer_hours),
                            selectedTextStyle = selectedStyle,
                            unselectedTextStyle = unselectedStyle,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(132.dp)
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = ":",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                    }
                    WheelColumn(label = stringResource(R.string.timer_minutes)) {
                        WheelPicker(
                            count = 60,
                            initialIndex = minutes,
                            onSelected = { minutes = it },
                            width = 62.dp,
                            itemHeight = 44.dp,
                            contentDescription = stringResource(R.string.timer_minutes),
                            selectedTextStyle = selectedStyle,
                            unselectedTextStyle = unselectedStyle,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(132.dp)
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = ":",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                        )
                    }
                    WheelColumn(label = stringResource(R.string.timer_seconds)) {
                        WheelPicker(
                            count = 60,
                            initialIndex = seconds,
                            onSelected = { seconds = it },
                            width = 62.dp,
                            itemHeight = 44.dp,
                            contentDescription = stringResource(R.string.timer_seconds),
                            selectedTextStyle = selectedStyle,
                            unselectedTextStyle = unselectedStyle,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (valid) onSave(name.trim(), totalMillis, draft.id) },
                enabled = valid,
                interactionSource = remember { MutableInteractionSource() },
            ) {
                Text(
                    text = stringResource(R.string.action_save),
                    color = if (valid) colors.primary else colors.onSurface.copy(alpha = 0.35f),
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                interactionSource = remember { MutableInteractionSource() },
            ) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
    )
}
