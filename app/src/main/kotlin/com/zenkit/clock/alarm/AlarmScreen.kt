package com.zenkit.clock.alarm

import android.Manifest
import android.app.AlarmManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.zenkit.clock.BuildConfig
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ChinaHolidays
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CustomRingtone
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.domain.time.FontScale
import com.zenkit.clock.domain.time.HolidayDataInfo
import com.zenkit.clock.domain.time.SchedulePattern
import com.zenkit.clock.domain.time.ScheduleRule
import com.zenkit.clock.domain.time.ThemeMode
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.domain.time.VibrateMode
import com.zenkit.clock.domain.time.WakeMissionType
import com.zenkit.clock.navigation.LocalClockNavHidden
import com.zenkit.clock.ui.ActionIcon
import com.zenkit.clock.ui.ActionIconType
import com.zenkit.clock.ui.AnimatedExpand
import com.zenkit.clock.ui.ChoiceDialog
import com.zenkit.clock.ui.ChoiceOption
import com.zenkit.clock.ui.ClockFab
import com.zenkit.clock.ui.ClockHaptic
import com.zenkit.clock.ui.ClockMotion
import com.zenkit.clock.ui.ClockSwitch
import com.zenkit.clock.ui.EmptyState
import com.zenkit.clock.ui.InfoDialog
import com.zenkit.clock.ui.NavIconType
import com.zenkit.clock.ui.NavTabIcon
import com.zenkit.clock.ui.PageHeader
import com.zenkit.clock.ui.PrimaryActionButton
import com.zenkit.clock.ui.RowDivider
import com.zenkit.clock.ui.ScreenTitle
import com.zenkit.clock.ui.SettingsRow
import com.zenkit.clock.ui.WheelPicker
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clickableWithFeedback
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.rememberClockHaptics
import com.zenkit.clock.ui.rememberPressedScale
import com.zenkit.clock.ui.rememberWallClockMillis
import com.zenkit.clock.ui.theme.ClockCardShape
import com.zenkit.clock.ui.theme.ClockDesign
import com.zenkit.clock.ui.theme.ClockLargeShape
import com.zenkit.clock.ui.theme.ClockPillShape
import com.zenkit.clock.ui.theme.ClockSmallShape
import com.zenkit.clock.widget.ClockWidgetProvider
import com.zenkit.clock.widget.NextAlarmWidgetProvider
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private enum class RepeatMode { ONCE, WORKDAYS, EVERYDAY, CUSTOM, ALTERNATING_WEEK, SHIFT_CYCLE }

private enum class AlarmDialog {
    RINGTONE,
    VIBRATE,
    SNOOZE_INTERVAL,
    SNOOZE_COUNT,
    WAKE_MISSION,
    ALTERNATING_START,
    SHIFT_CYCLE,
    DATE_OVERRIDES,
}

private enum class SettingsDialog { RING_DURATION, DISMISS_MODE, DEFAULT_RINGTONE, FADE_IN, THEME_MODE, FONT_SCALE, HOLIDAYS, PERMISSIONS, ABOUT, PRIVACY }

private sealed interface AlarmPage {
    data object List : AlarmPage
    data object Create : AlarmPage
    data class Edit(val id: Long) : AlarmPage
    data object Settings : AlarmPage
}

private data class RingtoneOption(val ringtone: AlarmRingtone, val customId: Long? = null)

private const val SNOOZE_INTERVAL_OPTIONS = "5,10,15,30"
private const val SNOOZE_COUNT_OPTIONS = "1,2,3,5"

/** Preset (cycleLengthDays, cycleWorkDays) pairs: 做二休二, 做三休一, 做三休二, 做四休二. */
private val SHIFT_CYCLE_OPTIONS = listOf(4 to 2, 4 to 3, 5 to 3, 6 to 4)

@Composable
fun AlarmScreen(
    viewModel: AlarmViewModel,
    onExportBackup: (Uri) -> Boolean = { false },
    onImportBackup: (Uri) -> Boolean = { false },
) {
    val alarms by viewModel.alarms.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val customRingtoneName by viewModel.customRingtoneName.collectAsState()
    val customRingtones by viewModel.customRingtones.collectAsState()
    val customRingtoneUri by viewModel.customRingtoneUri.collectAsState()
    val systemRingtoneName by viewModel.systemRingtoneName.collectAsState()
    val systemRingtoneUri by viewModel.systemRingtoneUri.collectAsState()
    val holidayData by viewModel.holidayData.collectAsState()
    val now = rememberWallClockMillis(1_000L)

    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    // Keep placed home screen widgets in sync with alarm, holiday and settings edits.
    LaunchedEffect(alarms, holidayData, settings) {
        ClockWidgetProvider.requestRefresh(context)
        NextAlarmWidgetProvider.requestRefresh(context)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !AlarmNotifier.canPostNotifications(context)) {
            runCatching { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
    val importCustomRingtone: (Uri) -> Boolean = { uri ->
        val resolver = context.contentResolver
        val displayName = queryDocumentDisplayName(resolver, uri).orEmpty()
        // Prefer a persisted document URI; fall back to copying the stream into app-private storage.
        val persisted = runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            resolver.openFileDescriptor(uri, "r")?.use { true } == true
        }.getOrDefault(false)
        if (persisted && viewModel.setCustomRingtoneUri(uri.toString(), displayName)) {
            true
        } else {
            if (persisted) {
                runCatching { resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            val stream = runCatching { resolver.openInputStream(uri) }.getOrNull()
            if (stream == null) {
                false
            } else {
                runCatching { stream.use { viewModel.importCustomRingtone(displayName, it) } }.getOrDefault(false)
            }
        }
    }
    val removeCustomRingtone: (Long?) -> Unit = { id ->
        val releaseUri: (String) -> Unit = { uri ->
            if (!uri.startsWith(CustomRingtoneStore.PRIVATE_URI_PREFIX)) {
                runCatching {
                    context.contentResolver.releasePersistableUriPermission(
                        Uri.parse(uri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
        }
        if (id == null) {
            customRingtoneUri?.let(releaseUri)
            viewModel.removeCustomRingtone()
        } else {
            customRingtones.firstOrNull { it.id == id }?.let { releaseUri(it.uri) }
            viewModel.removeCustomRingtone(id)
        }
    }

    val importCustomHolidays: (Uri) -> Boolean = { uri ->
        val resolver = context.contentResolver
        val displayName = queryDocumentDisplayName(resolver, uri).orEmpty()
        val stream = runCatching { resolver.openInputStream(uri) }.getOrNull()
        if (stream == null) {
            false
        } else {
            runCatching { stream.use { viewModel.importCustomHolidays(displayName, it) } }.getOrDefault(false)
        }
    }

    val editingAlarm = editingId?.let { id -> alarms.firstOrNull { it.id == id } }
    LaunchedEffect(editingId, editingAlarm) {
        if (editingId != null && editingAlarm == null) editingId = null
    }

    // Detail pages (edit / settings) hide the floating tab bar and manage their own bottom spacing.
    val navHidden = LocalClockNavHidden.current
    val page: AlarmPage = when {
        showSettings -> AlarmPage.Settings
        creating -> AlarmPage.Create
        editingAlarm != null -> AlarmPage.Edit(editingAlarm.id)
        else -> AlarmPage.List
    }
    val detailVisible = page != AlarmPage.List
    SideEffect { navHidden.value = detailVisible }
    DisposableEffect(Unit) {
        onDispose { navHidden.value = false }
    }

    AnimatedContent(
        targetState = page,
        contentKey = { p ->
            when (p) {
                AlarmPage.List -> "list"
                AlarmPage.Create -> "create"
                is AlarmPage.Edit -> "edit-${p.id}"
                AlarmPage.Settings -> "settings"
            }
        },
        transitionSpec = {
            val enteringDetail = targetState != AlarmPage.List
            if (enteringDetail) {
                (
                    slideInHorizontally(
                        animationSpec = tween(ClockMotion.SLOW_MS, easing = FastOutSlowInEasing),
                        initialOffsetX = { it / 4 },
                    ) + fadeIn(tween(260, delayMillis = 50))
                    ) togetherWith (
                    slideOutHorizontally(
                        animationSpec = tween(ClockMotion.MEDIUM_MS, easing = FastOutSlowInEasing),
                        targetOffsetX = { -it / 12 },
                    ) + fadeOut(tween(180))
                    )
            } else {
                (
                    slideInHorizontally(
                        animationSpec = tween(ClockMotion.SLOW_MS, easing = FastOutSlowInEasing),
                        initialOffsetX = { -it / 12 },
                    ) + fadeIn(tween(240, delayMillis = 60))
                    ) togetherWith (
                    slideOutHorizontally(
                        animationSpec = tween(ClockMotion.MEDIUM_MS, easing = FastOutSlowInEasing),
                        targetOffsetX = { it / 4 },
                    ) + fadeOut(tween(180))
                    )
            }
        },
        label = "alarm-page",
    ) { target ->
        when (target) {
            AlarmPage.List -> AlarmListPage(
                alarms = alarms,
                nowMillis = now,
                nextTrigger = viewModel.nextTriggerAmongEnabled(now),
                onToggle = { alarm, enabled ->
                    viewModel.toggle(alarm, enabled)
                    if (enabled) ensureNotificationPermission()
                },
                onEdit = { editingId = it.id },
                onAdd = { creating = true },
                onOpenSettings = { showSettings = true },
                onSkipNext = { viewModel.skipNext(it) },
                onClearSkipNext = { viewModel.clearSkipNext(it) },
            )

            AlarmPage.Create -> {
                BackHandler { creating = false }
                val template = remember { viewModel.newAlarmTemplate() }
                AlarmEditPage(
                    initial = template,
                    isNew = true,
                    settings = settings,
                    customRingtoneName = customRingtoneName,
                    customRingtones = customRingtones,
                    systemRingtoneName = systemRingtoneName,
                    systemRingtoneUri = systemRingtoneUri,
                    onImportCustomRingtone = importCustomRingtone,
                    onRemoveCustomRingtone = removeCustomRingtone,
                    onSelectSystemRingtone = viewModel::selectSystemRingtone,
                    onRemoveSystemRingtone = viewModel::removeSystemRingtone,
                    onBack = { creating = false },
                    onSave = { alarm ->
                        viewModel.saveAlarm(alarm)
                        if (alarm.enabled) ensureNotificationPermission()
                        creating = false
                    },
                    onDelete = null,
                )
            }

            is AlarmPage.Edit -> {
                val alarm = alarms.firstOrNull { it.id == target.id }
                if (alarm != null) {
                    key(alarm.id) {
                        BackHandler { editingId = null }
                        AlarmEditPage(
                            initial = alarm,
                            isNew = false,
                            settings = settings,
                            customRingtoneName = customRingtoneName,
                            customRingtones = customRingtones,
                            systemRingtoneName = systemRingtoneName,
                            systemRingtoneUri = systemRingtoneUri,
                            onImportCustomRingtone = importCustomRingtone,
                            onRemoveCustomRingtone = removeCustomRingtone,
                            onSelectSystemRingtone = viewModel::selectSystemRingtone,
                            onRemoveSystemRingtone = viewModel::removeSystemRingtone,
                            onBack = { editingId = null },
                            onSave = { saved ->
                                viewModel.saveAlarm(saved)
                                if (saved.enabled) ensureNotificationPermission()
                                editingId = null
                            },
                            onDelete = {
                                viewModel.delete(alarm)
                                editingId = null
                            },
                        )
                    }
                }
            }

            AlarmPage.Settings -> {
                BackHandler { showSettings = false }
                AlarmSettingsPage(
                    settings = settings,
                    customRingtoneName = customRingtoneName,
                    customRingtones = customRingtones,
                    systemRingtoneName = systemRingtoneName,
                    systemRingtoneUri = systemRingtoneUri,
                    holidayData = holidayData,
                    onImportCustomRingtone = importCustomRingtone,
                    onRemoveCustomRingtone = removeCustomRingtone,
                    onSelectSystemRingtone = viewModel::selectSystemRingtone,
                    onRemoveSystemRingtone = viewModel::removeSystemRingtone,
                    onImportCustomHolidays = importCustomHolidays,
                    onRemoveCustomHolidays = viewModel::removeCustomHolidays,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onUpdate = { viewModel.updateSettings(it) },
                    onBack = { showSettings = false },
                )
            }
        }
    }
}

@Composable
private fun AlarmListPage(
    alarms: List<Alarm>,
    nowMillis: Long,
    nextTrigger: Long?,
    onToggle: (Alarm, Boolean) -> Unit,
    onEdit: (Alarm) -> Unit,
    onAdd: () -> Unit,
    onOpenSettings: () -> Unit,
    onSkipNext: (Alarm) -> Unit,
    onClearSkipNext: (Alarm) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val settingsInteraction = remember { MutableInteractionSource() }
    val settingsScale = rememberPressedScale(settingsInteraction, pressedScale = 0.86f)
    val haptics = rememberClockHaptics()
    val nextText = if (nextTrigger != null) {
        stringResource(
            R.string.alarm_distance_until,
            TimeFormat.formatDistanceToAlarm(nextTrigger - nowMillis),
        )
    } else {
        stringResource(R.string.alarm_none_upcoming)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 10.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    ScreenTitle(text = stringResource(R.string.alarm_title))
                    Spacer(Modifier.height(4.dp))
                    AnimatedContent(
                        targetState = nextText,
                        transitionSpec = { fadeIn(tween(ClockMotion.MEDIUM_MS)) togetherWith fadeOut(tween(140)) },
                        label = "alarm-next-text",
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = mutedContentColor(),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        haptics(ClockHaptic.CLICK)
                        onOpenSettings()
                    },
                    interactionSource = settingsInteraction,
                    modifier = Modifier.graphicsLayer {
                        scaleX = settingsScale
                        scaleY = settingsScale
                    },
                ) {
                    ActionIcon(
                        type = ActionIconType.SETTINGS,
                        modifier = Modifier.size(24.dp),
                        contentDescription = stringResource(R.string.alarm_settings_title),
                    )
                }
            }

            if (alarms.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    EmptyState(
                        icon = {
                            NavTabIcon(
                                type = NavIconType.ALARM,
                                modifier = Modifier.size(32.dp),
                                tint = colors.primary,
                            )
                        },
                        title = stringResource(R.string.alarm_empty_title),
                        subtitle = stringResource(R.string.alarm_empty_subtitle),
                        modifier = Modifier.padding(bottom = 60.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 130.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(alarms, key = { it.id }) { alarm ->
                        AlarmCard(
                            alarm = alarm,
                            nowMillis = nowMillis,
                            nextTrigger = if (alarm.enabled) {
                                Alarms.nextTriggerMillis(alarm, nowMillis, ZoneId.systemDefault(), ChinaHolidays.calendar)
                            } else {
                                null
                            },
                            onToggle = { enabled -> onToggle(alarm, enabled) },
                            onEdit = { onEdit(alarm) },
                            onSkipNext = { onSkipNext(alarm) },
                            onClearSkipNext = { onClearSkipNext(alarm) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }

        ClockFab(
            onClick = onAdd,
            icon = ActionIconType.PLUS,
            contentDescription = stringResource(R.string.alarm_add),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 104.dp),
        )
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    nowMillis: Long,
    nextTrigger: Long?,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onSkipNext: () -> Unit,
    onClearSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val muted = mutedContentColor()
    val todayEpochDay = remember(nowMillis) {
        Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    }
    val pendingSkipDay = alarm.skipNextEpochDay?.takeIf { it >= todayEpochDay }
    val interaction = remember { MutableInteractionSource() }
    val timeColor by animateColorAsState(
        targetValue = if (alarm.enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f),
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "alarm-time",
    )
    val summaryColor by animateColorAsState(
        targetValue = if (alarm.enabled) colors.onSurface.copy(alpha = 0.72f) else muted,
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "alarm-summary",
    )
    val labelColor by animateColorAsState(
        targetValue = if (alarm.enabled) colors.onSurface.copy(alpha = 0.86f) else muted,
        animationSpec = tween(ClockMotion.MEDIUM_MS),
        label = "alarm-label",
    )

    ZenCard(
        modifier = modifier
            .clip(ClockCardShape)
            .clickableWithFeedback(
                interactionSource = interaction,
                pressedScale = 0.985f,
                haptic = ClockHaptic.TICK,
                role = Role.Button,
                onClick = onEdit,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = TimeFormat.formatTime(alarm.hour, alarm.minute),
                    style = clockDigitsStyle(46, FontWeight.W300),
                    color = timeColor,
                    maxLines = 1,
                )
                Spacer(Modifier.height(2.dp))
                val summary = buildString {
                    append(alarmScheduleSummary(alarm))
                    if (alarm.skipHolidays && Alarms.isRepeating(alarm)) {
                        append(" · ")
                        append(stringResource(R.string.alarm_skip_holidays_tag))
                    }
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = summaryColor,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (alarm.label.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = alarm.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = labelColor,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                AnimatedVisibility(
                    visible = alarm.enabled && nextTrigger != null,
                    enter = expandVertically(tween(ClockMotion.MEDIUM_MS)) + fadeIn(tween(200, delayMillis = 60)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(100)),
                ) {
                    if (nextTrigger != null) {
                        Text(
                            text = nextAlarmTriggerText(nextTrigger, nowMillis),
                            modifier = Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primary,
                            maxLines = 1,
                        )
                    }
                }
                if (alarm.enabled && Alarms.isRepeating(alarm)) {
                    Spacer(Modifier.height(2.dp))
                    if (pendingSkipDay != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(
                                    R.string.alarm_skip_next_done,
                                    TimeFormat.formatShortDate(LocalDate.ofEpochDay(pendingSkipDay)),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary.copy(alpha = 0.86f),
                                maxLines = 1,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.alarm_skip_next_undo),
                                modifier = Modifier
                                    .clip(ClockSmallShape)
                                    .clickable(role = Role.Button, onClick = onClearSkipNext)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.alarm_skip_next),
                            modifier = Modifier
                                .clip(ClockSmallShape)
                                .clickable(role = Role.Button, onClick = onSkipNext)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            ClockSwitch(
                checked = alarm.enabled,
                onCheckedChange = onToggle,
                contentDescription = stringResource(
                    R.string.alarm_switch_desc,
                    TimeFormat.formatTime(alarm.hour, alarm.minute),
                ),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun AlarmEditPage(
    initial: Alarm,
    isNew: Boolean,
    settings: ClockSettings,
    customRingtoneName: String?,
    customRingtones: List<CustomRingtone>,
    systemRingtoneName: String?,
    systemRingtoneUri: String?,
    onImportCustomRingtone: (Uri) -> Boolean,
    onRemoveCustomRingtone: (Long?) -> Unit,
    onSelectSystemRingtone: (String, String) -> Boolean,
    onRemoveSystemRingtone: () -> Unit,
    onBack: () -> Unit,
    onSave: (Alarm) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val palette = ClockDesign.palette
    var hour by rememberSaveable { mutableIntStateOf(initial.hour.coerceIn(0, 23)) }
    var minute by rememberSaveable { mutableIntStateOf(initial.minute.coerceIn(0, 59)) }
    var label by rememberSaveable { mutableStateOf(initial.label) }
    val initialMode = remember {
        when {
            initial.rule.pattern == SchedulePattern.ALTERNATING_WEEK -> RepeatMode.ALTERNATING_WEEK
            initial.rule.pattern == SchedulePattern.CYCLE -> RepeatMode.SHIFT_CYCLE
            initial.repeatDays.isEmpty() -> RepeatMode.ONCE
            initial.repeatDays == Alarms.WORKDAYS -> RepeatMode.WORKDAYS
            initial.repeatDays.size == 7 -> RepeatMode.EVERYDAY
            else -> RepeatMode.CUSTOM
        }
    }
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var customMask by rememberSaveable {
        val days = if (initialMode == RepeatMode.CUSTOM) initial.repeatDays else DayOfWeek.entries.toSet()
        mutableIntStateOf(days.toMask())
    }
    val today = remember { LocalDate.now() }
    val currentWeekMonday = remember(today) {
        today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
    var alternatingBigFirst by rememberSaveable {
        mutableStateOf(
            if (initialMode == RepeatMode.ALTERNATING_WEEK) initial.rule.weekADays.size >= 6 else true,
        )
    }
    var alternatingAnchorEpochDay by rememberSaveable {
        mutableStateOf(
            if (initialMode == RepeatMode.ALTERNATING_WEEK) {
                initial.rule.anchorMondayEpochDay
            } else {
                currentWeekMonday.toEpochDay()
            },
        )
    }
    var cycleLengthDays by rememberSaveable {
        mutableIntStateOf(if (initialMode == RepeatMode.SHIFT_CYCLE) initial.rule.cycleLengthDays else 4)
    }
    var cycleWorkDays by rememberSaveable {
        mutableIntStateOf(if (initialMode == RepeatMode.SHIFT_CYCLE) initial.rule.cycleWorkDays else 2)
    }
    var cycleAnchorEpochDay by rememberSaveable {
        mutableStateOf(
            if (initialMode == RepeatMode.SHIFT_CYCLE) initial.rule.anchorEpochDay else today.toEpochDay(),
        )
    }
    var skipHolidays by rememberSaveable { mutableStateOf(initial.skipHolidays) }
    var ringtone by rememberSaveable { mutableStateOf(initial.ringtone) }
    var customRingtoneId by rememberSaveable { mutableLongStateOf(initial.customRingtoneId ?: -1L) }
    var vibrate by rememberSaveable { mutableStateOf(initial.vibrate) }
    var snoozeEnabled by rememberSaveable { mutableStateOf(initial.snoozeEnabled) }
    var snoozeInterval by rememberSaveable { mutableIntStateOf(initial.snoozeIntervalMinutes) }
    var snoozeCount by rememberSaveable { mutableIntStateOf(initial.snoozeMaxCount) }
    var wakeMission by rememberSaveable { mutableStateOf(initial.wakeMission) }
    var overrideEncoded by rememberSaveable {
        mutableStateOf(ScheduleRule(overrides = initial.rule.overrides).encode())
    }
    val overrides = remember(overrideEncoded) { ScheduleRule.decode(overrideEncoded).overrides }
    var showOverrideDatePicker by remember { mutableStateOf(false) }
    var choosingOverrideDate by remember { mutableStateOf<LocalDate?>(null) }
    var dialog by remember { mutableStateOf<AlarmDialog?>(null) }
    var systemPicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (onImportCustomRingtone(uri)) {
                ringtone = AlarmRingtone.CUSTOM
                Toast.makeText(context, R.string.alarm_ringtone_import_success, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, R.string.alarm_ringtone_import_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val launchRingtoneImport = {
        runCatching { ringtonePicker.launch(arrayOf("audio/*")) }
            .onFailure { Toast.makeText(context, R.string.alarm_ringtone_import_failed, Toast.LENGTH_SHORT).show() }
    }
    val customDays = remember(customMask) { customMask.toDays() }
    val effectiveDays: Set<DayOfWeek> = when (mode) {
        RepeatMode.ONCE -> emptySet()
        RepeatMode.WORKDAYS -> Alarms.WORKDAYS
        RepeatMode.EVERYDAY -> DayOfWeek.entries.toSet()
        RepeatMode.CUSTOM -> customDays
        RepeatMode.ALTERNATING_WEEK, RepeatMode.SHIFT_CYCLE -> emptySet()
    }
    val effectiveRule = remember(
        mode,
        alternatingBigFirst,
        alternatingAnchorEpochDay,
        cycleLengthDays,
        cycleWorkDays,
        cycleAnchorEpochDay,
        overrides,
        mode,
    ) {
        val overridesForRule = if (mode == RepeatMode.ONCE) emptyMap() else overrides
        when (mode) {
            RepeatMode.ALTERNATING_WEEK -> {
                val bigWeek = Alarms.WORKDAYS + DayOfWeek.SATURDAY
                ScheduleRule(
                    pattern = SchedulePattern.ALTERNATING_WEEK,
                    anchorEpochDay = alternatingAnchorEpochDay,
                    weekADays = if (alternatingBigFirst) bigWeek else Alarms.WORKDAYS,
                    weekBDays = if (alternatingBigFirst) Alarms.WORKDAYS else bigWeek,
                    overrides = overridesForRule,
                )
            }
            RepeatMode.SHIFT_CYCLE -> ScheduleRule(
                pattern = SchedulePattern.CYCLE,
                anchorEpochDay = cycleAnchorEpochDay,
                cycleLengthDays = cycleLengthDays,
                cycleWorkDays = cycleWorkDays,
                overrides = overridesForRule,
            )
            else -> ScheduleRule(overrides = overridesForRule)
        }.normalized()
    }

    val now = rememberWallClockMillis(1_000L)
    val previewAlarm = Alarm(
        hour = hour,
        minute = minute,
        repeatDays = effectiveDays,
        enabled = true,
        skipHolidays = mode != RepeatMode.ONCE && skipHolidays,
        rule = effectiveRule,
    )
    val previewNext = remember(now, previewAlarm) {
        Alarms.nextTriggerMillis(
            previewAlarm,
            now,
            ZoneId.systemDefault(),
            ChinaHolidays.calendar,
        )
    }
    val previewUpcoming = remember(now, previewAlarm) {
        Alarms.upcomingTriggers(
            previewAlarm,
            now,
            3,
            ZoneId.systemDefault(),
            ChinaHolidays.calendar,
        )
    }

    val weekdays = stringArrayResource(R.array.alarm_weekday_short)
    val fullWeekdays = stringArrayResource(R.array.alarm_weekday_full)
    val haptics = rememberClockHaptics()
    val deleteInteraction = remember { MutableInteractionSource() }
    val deleteScale = rememberPressedScale(deleteInteraction, pressedScale = 0.86f)
    val previewText = if (previewNext != null) {
        stringResource(
            R.string.alarm_distance_until,
            TimeFormat.formatDistanceToAlarm(previewNext - now),
        )
    } else {
        stringResource(R.string.alarm_none_upcoming)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 36.dp),
    ) {
        PageHeader(
            title = stringResource(if (isNew) R.string.alarm_create_title else R.string.alarm_edit_title),
            onBack = onBack,
            modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 6.dp),
            trailing = {
                if (onDelete != null) {
                    IconButton(
                        onClick = {
                            haptics(ClockHaptic.CLICK)
                            confirmDelete = true
                        },
                        interactionSource = deleteInteraction,
                        modifier = Modifier.graphicsLayer {
                            scaleX = deleteScale
                            scaleY = deleteScale
                        },
                    ) {
                        ActionIcon(
                            type = ActionIconType.DELETE,
                            modifier = Modifier.size(22.dp),
                            contentDescription = stringResource(R.string.alarm_delete_title),
                        )
                    }
                }
            },
        )

        Column(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Time wheel card
            ZenCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WheelPicker(
                            count = 24,
                            initialIndex = hour,
                            onSelected = { hour = it },
                            width = 84.dp,
                            itemHeight = 54.dp,
                            contentDescription = stringResource(R.string.timer_hours),
                        )
                        Text(
                            text = ":",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            modifier = Modifier.padding(horizontal = 2.dp),
                        )
                        WheelPicker(
                            count = 60,
                            initialIndex = minute,
                            onSelected = { minute = it },
                            width = 84.dp,
                            itemHeight = 54.dp,
                            contentDescription = stringResource(R.string.timer_minutes),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    AnimatedContent(
                        targetState = previewText,
                        transitionSpec = { fadeIn(tween(ClockMotion.MEDIUM_MS)) togetherWith fadeOut(tween(140)) },
                        label = "alarm-preview-text",
                    ) { text ->
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = mutedContentColor(),
                        )
                    }
                    if (previewUpcoming.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.alarm_preview_upcoming_title),
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedContentColor(),
                        )
                        Spacer(Modifier.height(2.dp))
                        previewUpcoming.forEach { triggerAt ->
                            val date = java.time.Instant.ofEpochMilli(triggerAt)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                            Text(
                                text = stringResource(
                                    R.string.alarm_preview_item,
                                    TimeFormat.formatShortDate(date),
                                    TimeFormat.weekdayShort(date.dayOfWeek),
                                    TimeFormat.formatTime(hour, minute),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary.copy(alpha = 0.86f),
                            )
                        }
                    }
                }
            }

            // Repeat card
            ZenCard {
                Column {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.alarm_repeat_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = mutedContentColor(),
                        )
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RepeatChip(
                                text = stringResource(R.string.alarm_repeat_once),
                                selected = mode == RepeatMode.ONCE,
                                onClick = {
                                    if (mode != RepeatMode.ONCE) {
                                        overrideEncoded = ScheduleRule().encode()
                                    }
                                    mode = RepeatMode.ONCE
                                },
                            )
                            RepeatChip(
                                text = stringResource(R.string.alarm_repeat_workdays),
                                selected = mode == RepeatMode.WORKDAYS,
                                onClick = { mode = RepeatMode.WORKDAYS },
                            )
                            RepeatChip(
                                text = stringResource(R.string.alarm_repeat_everyday),
                                selected = mode == RepeatMode.EVERYDAY,
                                onClick = { mode = RepeatMode.EVERYDAY },
                            )
                            RepeatChip(
                                text = stringResource(R.string.alarm_repeat_custom),
                                selected = mode == RepeatMode.CUSTOM,
                                onClick = { mode = RepeatMode.CUSTOM },
                            )
                            RepeatChip(
                                text = stringResource(R.string.alarm_repeat_alternating_week),
                                selected = mode == RepeatMode.ALTERNATING_WEEK,
                                onClick = {
                                    if (mode != RepeatMode.ALTERNATING_WEEK) {
                                        alternatingAnchorEpochDay = currentWeekMonday.toEpochDay()
                                    }
                                    mode = RepeatMode.ALTERNATING_WEEK
                                },
                            )
                            RepeatChip(
                                text = stringResource(R.string.alarm_repeat_shift_cycle),
                                selected = mode == RepeatMode.SHIFT_CYCLE,
                                onClick = {
                                    if (mode != RepeatMode.SHIFT_CYCLE) {
                                        cycleAnchorEpochDay = today.toEpochDay()
                                    }
                                    mode = RepeatMode.SHIFT_CYCLE
                                },
                            )
                        }

                        AnimatedExpand(visible = mode == RepeatMode.CUSTOM) {
                            Column {
                                Spacer(Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    DayOfWeek.entries.forEachIndexed { index, day ->
                                        val selected = day in customDays
                                        val selectedColor by animateColorAsState(
                                            targetValue = if (selected) colors.primary else colors.surfaceVariant,
                                            animationSpec = tween(200),
                                            label = "day-bg",
                                        )
                                        val dayScale by animateFloatAsState(
                                            targetValue = if (selected) 1.06f else 1f,
                                            animationSpec = ClockMotion.bouncySpring,
                                            label = "day-scale",
                                        )
                                        val dayInteraction = remember(index) { MutableInteractionSource() }
                                        val pressScale = rememberPressedScale(dayInteraction, pressedScale = 0.86f)
                                        Box(
                                            modifier = Modifier
                                                .graphicsLayer {
                                                    scaleX = dayScale * pressScale
                                                    scaleY = dayScale * pressScale
                                                }
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(selectedColor)
                                                .semantics { contentDescription = fullWeekdays.getOrElse(index) { "" } }
                                                .toggleable(
                                                    value = selected,
                                                    interactionSource = dayInteraction,
                                                    indication = ripple(color = colors.primary.copy(alpha = 0.25f)),
                                                    role = Role.Checkbox,
                                                    onValueChange = {
                                                        haptics(ClockHaptic.TICK)
                                                        customMask = customMask xor (1 shl index)
                                                    },
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = weekdays.getOrElse(index) { "" },
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (selected) colors.onPrimary else colors.onSurface.copy(alpha = 0.72f),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        val baseSummary = when (mode) {
                            RepeatMode.ONCE -> stringResource(R.string.alarm_repeat_once)
                            RepeatMode.ALTERNATING_WEEK -> stringResource(
                                R.string.alarm_alternating_anchor_value,
                                TimeFormat.formatShortDate(LocalDate.ofEpochDay(alternatingAnchorEpochDay)),
                                stringResource(
                                    if (alternatingBigFirst) {
                                        R.string.alarm_alternating_big
                                    } else {
                                        R.string.alarm_alternating_small
                                    },
                                ),
                            )
                            RepeatMode.SHIFT_CYCLE -> stringResource(
                                R.string.alarm_shift_cycle_anchor_value,
                                TimeFormat.formatShortDate(LocalDate.ofEpochDay(cycleAnchorEpochDay)),
                                stringResource(
                                    R.string.alarm_shift_cycle_option,
                                    cycleWorkDays,
                                    (cycleLengthDays - cycleWorkDays).coerceAtLeast(0),
                                ),
                            )
                            RepeatMode.CUSTOM -> if (effectiveDays.isEmpty()) {
                                stringResource(R.string.alarm_repeat_none_selected)
                            } else {
                                repeatDaysSummary(effectiveDays)
                            }
                            RepeatMode.WORKDAYS, RepeatMode.EVERYDAY -> repeatDaysSummary(effectiveDays)
                        }
                        val repeats = mode != RepeatMode.ONCE && (mode != RepeatMode.CUSTOM || effectiveDays.isNotEmpty())
                        val summary = if (repeats && skipHolidays) {
                            baseSummary + " · " + stringResource(R.string.alarm_skip_holidays_tag)
                        } else {
                            baseSummary
                        }
                        AnimatedContent(
                            targetState = summary,
                            transitionSpec = { fadeIn(tween(ClockMotion.FAST_MS)) togetherWith fadeOut(tween(90)) },
                            label = "alarm-repeat-summary",
                        ) { text ->
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedContentColor(),
                            )
                        }
                    }

                    AnimatedExpand(visible = mode == RepeatMode.ALTERNATING_WEEK) {
                        Column {
                            Text(
                                text = stringResource(R.string.alarm_alternating_desc),
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedContentColor(),
                            )
                            SettingsRow(
                                title = stringResource(R.string.alarm_alternating_start_title),
                                value = stringResource(
                                    if (alternatingBigFirst) {
                                        R.string.alarm_alternating_big
                                    } else {
                                        R.string.alarm_alternating_small
                                    },
                                ),
                                onClick = { dialog = AlarmDialog.ALTERNATING_START },
                            )
                        }
                    }

                    AnimatedExpand(visible = mode == RepeatMode.SHIFT_CYCLE) {
                        Column {
                            Text(
                                text = stringResource(R.string.alarm_shift_cycle_desc),
                                modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = mutedContentColor(),
                            )
                            SettingsRow(
                                title = stringResource(R.string.alarm_shift_cycle_title),
                                value = stringResource(
                                    R.string.alarm_shift_cycle_option,
                                    cycleWorkDays,
                                    (cycleLengthDays - cycleWorkDays).coerceAtLeast(0),
                                ),
                                onClick = { dialog = AlarmDialog.SHIFT_CYCLE },
                            )
                            SettingsRow(
                                title = stringResource(R.string.alarm_shift_cycle_anchor),
                                subtitle = stringResource(R.string.alarm_shift_cycle_restart_today),
                                value = TimeFormat.formatShortDate(LocalDate.ofEpochDay(cycleAnchorEpochDay)),
                                onClick = { cycleAnchorEpochDay = today.toEpochDay() },
                            )
                        }
                    }

                    AnimatedExpand(visible = mode != RepeatMode.ONCE) {
                        Column {
                            RowDivider()
                            SettingsRow(
                                title = stringResource(R.string.alarm_setting_holiday),
                                subtitle = stringResource(R.string.alarm_holiday_desc),
                                trailing = {
                                    ClockSwitch(
                                        checked = skipHolidays,
                                        onCheckedChange = { skipHolidays = it },
                                        contentDescription = stringResource(R.string.alarm_setting_holiday),
                                    )
                                },
                            )
                            RowDivider()
                            SettingsRow(
                                title = stringResource(R.string.alarm_overrides_title),
                                subtitle = stringResource(R.string.alarm_overrides_desc),
                                value = if (overrides.isEmpty()) {
                                    stringResource(R.string.alarm_overrides_none)
                                } else {
                                    stringResource(R.string.alarm_overrides_count, overrides.size)
                                },
                                onClick = { dialog = AlarmDialog.DATE_OVERRIDES },
                            )
                        }
                    }
                }
            }

            // Name card
            ZenCard {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(30) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    label = { Text(stringResource(R.string.alarm_label_hint)) },
                    placeholder = { Text(stringResource(R.string.alarm_label_placeholder)) },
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
            }

            // Sound / vibration / snooze card
            ZenCard {
                Column {
                    SettingsRow(
                        title = stringResource(R.string.alarm_setting_ringtone),
                        value = ringtoneLabel(
                            ringtone = ringtone,
                            defaultRingtone = settings.defaultRingtone,
                            customRingtoneName = customNameFor(customRingtoneId, customRingtones, customRingtoneName),
                            systemRingtoneName = systemRingtoneName,
                        ),
                        onClick = { dialog = AlarmDialog.RINGTONE },
                    )
                    RowDivider()
                    SettingsRow(
                        title = stringResource(R.string.alarm_setting_vibrate),
                        value = vibrateLabel(vibrate),
                        onClick = { dialog = AlarmDialog.VIBRATE },
                    )
                    RowDivider()
                    SettingsRow(
                        title = stringResource(R.string.alarm_setting_wake_mission),
                        value = wakeMissionLabel(wakeMission),
                        onClick = { dialog = AlarmDialog.WAKE_MISSION },
                    )
                    RowDivider()
                    SettingsRow(
                        title = stringResource(R.string.alarm_setting_snooze),
                        subtitle = stringResource(R.string.alarm_snooze_desc),
                        trailing = {
                            ClockSwitch(
                                checked = snoozeEnabled,
                                onCheckedChange = { snoozeEnabled = it },
                                contentDescription = stringResource(R.string.alarm_setting_snooze),
                            )
                        },
                    )
                    AnimatedExpand(visible = snoozeEnabled) {
                        Column {
                            RowDivider()
                            SettingsRow(
                                title = stringResource(R.string.alarm_setting_snooze_interval),
                                value = stringResource(R.string.alarm_snooze_minutes_option, snoozeInterval),
                                onClick = { dialog = AlarmDialog.SNOOZE_INTERVAL },
                            )
                            RowDivider()
                            SettingsRow(
                                title = stringResource(R.string.alarm_setting_snooze_count),
                                value = stringResource(R.string.alarm_snooze_times_option, snoozeCount),
                                onClick = { dialog = AlarmDialog.SNOOZE_COUNT },
                            )
                        }
                    }
                }
            }

            PrimaryActionButton(
                text = stringResource(R.string.action_save),
                onClick = {
                    onSave(
                        Alarm(
                            id = initial.id,
                            hour = hour,
                            minute = minute,
                            label = label.trim(),
                            repeatDays = effectiveDays,
                            enabled = if (isNew) true else initial.enabled,
                            skipHolidays = mode != RepeatMode.ONCE && skipHolidays,
                            rule = effectiveRule,
                            skipNextEpochDay = null,
                            ringtone = ringtone,
                            vibrate = vibrate,
                            snoozeEnabled = snoozeEnabled,
                            snoozeIntervalMinutes = snoozeInterval,
                            snoozeMaxCount = snoozeCount,
                            wakeMission = wakeMission,
                            customRingtoneId = customRingtoneId.takeIf { ringtone == AlarmRingtone.CUSTOM && it >= 0L },
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    when (dialog) {
        AlarmDialog.RINGTONE -> {
            val options = buildList {
                add(RingtoneOption(AlarmRingtone.DEFAULT))
                add(RingtoneOption(AlarmRingtone.MORNING))
                add(RingtoneOption(AlarmRingtone.BREEZE))
                add(RingtoneOption(AlarmRingtone.BELL))
                add(RingtoneOption(AlarmRingtone.RANDOM))
                if (systemRingtoneName != null) add(RingtoneOption(AlarmRingtone.SYSTEM))
                if (customRingtones.isEmpty() && customRingtoneName != null) {
                    add(RingtoneOption(AlarmRingtone.CUSTOM, null))
                }
                customRingtones.forEach { entry -> add(RingtoneOption(AlarmRingtone.CUSTOM, entry.id)) }
            }
            ChoiceDialog(
                title = stringResource(R.string.alarm_ringtone_dialog_title),
                options = options.map { option ->
                    val label = when (option.ringtone) {
                        AlarmRingtone.DEFAULT -> stringResource(
                            R.string.alarm_ringtone_default,
                            ringtoneName(settings.defaultRingtone, customRingtoneName, systemRingtoneName),
                        )
                        AlarmRingtone.CUSTOM -> {
                            val name = option.customId
                                ?.let { id -> customRingtones.firstOrNull { it.id == id }?.name }
                                ?: customRingtoneName
                            if (name != null) {
                                stringResource(R.string.alarm_ringtone_custom_named, name)
                            } else {
                                stringResource(R.string.alarm_ringtone_custom)
                            }
                        }
                        else -> ringtoneName(option.ringtone, customRingtoneName, systemRingtoneName)
                    }
                    val selected = if (option.ringtone == AlarmRingtone.CUSTOM) {
                        ringtone == AlarmRingtone.CUSTOM &&
                            option.customId == customRingtoneId.takeIf { it >= 0L }
                    } else {
                        option.ringtone == ringtone
                    }
                    ChoiceOption(label = label, selected = selected)
                },
                onSelect = { index ->
                    val chosen = options[index]
                    ringtone = chosen.ringtone
                    customRingtoneId = if (chosen.ringtone == AlarmRingtone.CUSTOM) {
                        chosen.customId ?: -1L
                    } else {
                        -1L
                    }
                    dialog = null
                },
                onDismiss = { dialog = null },
                footer = {
                    RingtoneDialogFooter(
                        hasCustom = customRingtones.isNotEmpty() || customRingtoneName != null,
                        hasSystem = systemRingtoneName != null,
                        onPickSystem = {
                            dialog = null
                            systemPicker = true
                        },
                        onImport = {
                            dialog = null
                            launchRingtoneImport()
                        },
                        onRemoveCustom = {
                            val removingId = if (ringtone == AlarmRingtone.CUSTOM) {
                                customRingtoneId.takeIf { it >= 0L }
                            } else {
                                null
                            }
                            onRemoveCustomRingtone(removingId)
                            if (ringtone == AlarmRingtone.CUSTOM) {
                                ringtone = AlarmRingtone.DEFAULT
                                customRingtoneId = -1L
                            }
                            dialog = null
                        },
                        onRemoveSystem = {
                            onRemoveSystemRingtone()
                            if (ringtone == AlarmRingtone.SYSTEM) ringtone = AlarmRingtone.DEFAULT
                            dialog = null
                        },
                    )
                },
            )
        }

        AlarmDialog.VIBRATE -> ChoiceDialog(
            title = stringResource(R.string.alarm_vibrate_dialog_title),
            options = VibrateMode.entries.map { option ->
                ChoiceOption(label = vibrateLabel(option), selected = option == vibrate)
            },
            onSelect = { index ->
                vibrate = VibrateMode.entries[index]
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        AlarmDialog.WAKE_MISSION -> ChoiceDialog(
            title = stringResource(R.string.alarm_wake_mission_dialog_title),
            options = WakeMissionType.entries.map { option ->
                ChoiceOption(label = wakeMissionLabel(option), selected = option == wakeMission)
            },
            onSelect = { index ->
                wakeMission = WakeMissionType.entries[index]
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        AlarmDialog.SNOOZE_INTERVAL -> {
            val options = SNOOZE_INTERVAL_OPTIONS.split(',').map { it.toInt() }
                .let { if (snoozeInterval in it) it else (it + snoozeInterval).sorted() }
            ChoiceDialog(
                title = stringResource(R.string.alarm_snooze_interval_dialog_title),
                options = options.map { option ->
                    ChoiceOption(label = stringResource(R.string.alarm_snooze_minutes_option, option), selected = option == snoozeInterval)
                },
                onSelect = { index ->
                    snoozeInterval = options[index]
                    dialog = null
                },
                onDismiss = { dialog = null },
            )
        }

        AlarmDialog.SNOOZE_COUNT -> {
            val options = SNOOZE_COUNT_OPTIONS.split(',').map { it.toInt() }
                .let { if (snoozeCount in it) it else (it + snoozeCount).sorted() }
            ChoiceDialog(
                title = stringResource(R.string.alarm_snooze_count_dialog_title),
                options = options.map { option ->
                    ChoiceOption(label = stringResource(R.string.alarm_snooze_times_option, option), selected = option == snoozeCount)
                },
                onSelect = { index ->
                    snoozeCount = options[index]
                    dialog = null
                },
                onDismiss = { dialog = null },
            )
        }

        AlarmDialog.ALTERNATING_START -> ChoiceDialog(
            title = stringResource(R.string.alarm_alternating_start_dialog_title),
            options = listOf(
                ChoiceOption(
                    label = stringResource(R.string.alarm_alternating_big),
                    selected = alternatingBigFirst,
                ),
                ChoiceOption(
                    label = stringResource(R.string.alarm_alternating_small),
                    selected = !alternatingBigFirst,
                ),
            ),
            onSelect = { index ->
                alternatingBigFirst = index == 0
                alternatingAnchorEpochDay = currentWeekMonday.toEpochDay()
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        AlarmDialog.SHIFT_CYCLE -> {
            val options = SHIFT_CYCLE_OPTIONS
            ChoiceDialog(
                title = stringResource(R.string.alarm_shift_cycle_dialog_title),
                options = options.map { (length, work) ->
                    ChoiceOption(
                        label = stringResource(R.string.alarm_shift_cycle_option, work, length - work),
                        selected = length == cycleLengthDays && work == cycleWorkDays,
                    )
                },
                onSelect = { index ->
                    val (length, work) = options[index]
                    if (length != cycleLengthDays || work != cycleWorkDays) {
                        cycleLengthDays = length
                        cycleWorkDays = work
                        cycleAnchorEpochDay = today.toEpochDay()
                    }
                    dialog = null
                },
                onDismiss = { dialog = null },
            )
        }

        AlarmDialog.DATE_OVERRIDES -> {
            AlertDialog(
                onDismissRequest = { dialog = null },
                containerColor = palette.card,
                shape = ClockLargeShape,
                title = {
                    Text(
                        text = stringResource(R.string.alarm_overrides_dialog_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        if (overrides.isEmpty()) {
                            Text(
                                text = stringResource(R.string.alarm_overrides_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = mutedContentColor(),
                            )
                        } else {
                            overrides.entries.sortedBy { it.key }.forEach { (date, ring) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(
                                                R.string.alarm_override_date,
                                                TimeFormat.formatShortDate(date),
                                                TimeFormat.weekdayShort(date.dayOfWeek),
                                            ),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = stringResource(
                                                if (ring) R.string.alarm_override_ring else R.string.alarm_override_skip,
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (ring) colors.primary else mutedContentColor(),
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            overrideEncoded = ScheduleRule(overrides = overrides)
                                                .withoutOverride(date)
                                                .encode()
                                        },
                                    ) {
                                        Text(
                                            text = stringResource(R.string.alarm_override_remove),
                                            color = colors.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = overrides.size < ScheduleRule.MAX_OVERRIDES,
                        onClick = { showOverrideDatePicker = true },
                    ) {
                        Text(text = stringResource(R.string.alarm_override_add))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dialog = null }) {
                        Text(text = stringResource(R.string.action_done))
                    }
                },
            )
        }

        null -> Unit
    }

    if (showOverrideDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showOverrideDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            choosingOverrideDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            showOverrideDatePicker = false
                            dialog = null
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.action_next))
                }
            },
            dismissButton = {
                TextButton(onClick = { showOverrideDatePicker = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    choosingOverrideDate?.let { date ->
        val current = overrides[date]
        ChoiceDialog(
            title = stringResource(
                R.string.alarm_override_choice_title,
                TimeFormat.formatShortDate(date),
                TimeFormat.weekdayShort(date.dayOfWeek),
            ),
            options = listOf(
                ChoiceOption(label = stringResource(R.string.alarm_override_ring), selected = current == true),
                ChoiceOption(label = stringResource(R.string.alarm_override_skip), selected = current == false),
            ),
            onSelect = { index ->
                val ring = index == 0
                overrideEncoded = ScheduleRule(overrides = overrides).withOverride(date, ring).encode()
                choosingOverrideDate = null
                dialog = AlarmDialog.DATE_OVERRIDES
            },
            onDismiss = {
                choosingOverrideDate = null
                dialog = AlarmDialog.DATE_OVERRIDES
            },
        )
    }

    if (systemPicker) {
        SystemRingtonePickerDialog(
            selectedUri = systemRingtoneUri,
            onSelect = { chosen ->
                systemPicker = false
                if (onSelectSystemRingtone(chosen.uri, chosen.title)) {
                    ringtone = AlarmRingtone.SYSTEM
                } else {
                    Toast.makeText(context, R.string.alarm_ringtone_system_select_failed, Toast.LENGTH_SHORT).show()
                }
            },
            onRemove = if (systemRingtoneName != null) {
                {
                    systemPicker = false
                    onRemoveSystemRingtone()
                    if (ringtone == AlarmRingtone.SYSTEM) ringtone = AlarmRingtone.DEFAULT
                }
            } else {
                null
            },
            onDismiss = { systemPicker = false },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = palette.card,
            shape = ClockLargeShape,
            title = {
                Text(
                    text = stringResource(R.string.alarm_delete_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.alarm_delete_message),
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete?.invoke()
                    },
                ) {
                    Text(text = stringResource(R.string.action_delete), color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun RepeatChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberPressedScale(interaction, pressedScale = 0.93f)
    val haptics = rememberClockHaptics()
    val container by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.surfaceVariant,
        animationSpec = tween(200),
        label = "chip-bg",
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurface.copy(alpha = 0.86f),
        animationSpec = tween(200),
        label = "chip-fg",
    )
    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(ClockPillShape)
            .background(container)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = ripple(),
                role = Role.RadioButton,
                onClick = {
                    haptics(ClockHaptic.TICK)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = content,
            maxLines = 1,
        )
    }
}

@Composable
private fun ringtoneName(
    ringtone: AlarmRingtone,
    customRingtoneName: String? = null,
    systemRingtoneName: String? = null,
): String = when (ringtone) {
    AlarmRingtone.MORNING -> stringResource(R.string.alarm_ringtone_morning)
    AlarmRingtone.BREEZE -> stringResource(R.string.alarm_ringtone_breeze)
    AlarmRingtone.BELL -> stringResource(R.string.alarm_ringtone_bell)
    AlarmRingtone.SYSTEM -> if (systemRingtoneName != null) {
        stringResource(R.string.alarm_ringtone_system_named, systemRingtoneName)
    } else {
        stringResource(R.string.alarm_ringtone_system)
    }
    AlarmRingtone.CUSTOM -> if (customRingtoneName != null) {
        stringResource(R.string.alarm_ringtone_custom_named, customRingtoneName)
    } else {
        stringResource(R.string.alarm_ringtone_custom)
    }
    AlarmRingtone.RANDOM -> stringResource(R.string.alarm_ringtone_random)
    AlarmRingtone.DEFAULT -> stringResource(R.string.alarm_ringtone_morning)
}

@Composable
private fun ringtoneLabel(
    ringtone: AlarmRingtone,
    defaultRingtone: AlarmRingtone,
    customRingtoneName: String? = null,
    systemRingtoneName: String? = null,
): String =
    if (ringtone == AlarmRingtone.DEFAULT) {
        stringResource(
            R.string.alarm_ringtone_default,
            ringtoneName(defaultRingtone, customRingtoneName, systemRingtoneName),
        )
    } else {
        ringtoneName(ringtone, customRingtoneName, systemRingtoneName)
    }

@Composable
private fun RingtoneDialogFooter(
    hasCustom: Boolean,
    hasSystem: Boolean,
    onPickSystem: () -> Unit,
    onImport: () -> Unit,
    onRemoveCustom: () -> Unit,
    onRemoveSystem: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        RowDivider()
        Text(
            text = stringResource(R.string.alarm_ringtone_import_hint),
            modifier = Modifier.padding(top = 8.dp, start = 4.dp, bottom = 2.dp),
            style = MaterialTheme.typography.bodySmall,
            color = mutedContentColor(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onPickSystem) {
                Text(text = stringResource(R.string.alarm_ringtone_system_choose))
            }
            TextButton(onClick = onImport) {
                Text(text = stringResource(R.string.alarm_ringtone_import))
            }
        }
        if (hasCustom || hasSystem) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasSystem) {
                    TextButton(onClick = onRemoveSystem) {
                        Text(text = stringResource(R.string.alarm_ringtone_system_remove), color = colors.error)
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                if (hasCustom) {
                    TextButton(onClick = onRemoveCustom) {
                        Text(text = stringResource(R.string.alarm_ringtone_remove_custom), color = colors.error)
                    }
                }
            }
        }
    }
}

/** Searchable list of every alarm / ringtone / notification sound exposed by the system. */
@Composable
private fun SystemRingtonePickerDialog(
    selectedUri: String?,
    onSelect: (SystemRingtone) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = ClockDesign.palette
    val colors = MaterialTheme.colorScheme
    val items = remember { SystemRingtoneCatalog.load(context) }
    var query by remember { mutableStateOf("") }
    val keyword = query.trim()
    val filtered = remember(items, keyword) {
        if (keyword.isEmpty()) {
            items
        } else {
            items.filter {
                it.title.contains(keyword, ignoreCase = true) || it.uri.contains(keyword, ignoreCase = true)
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.card,
        shape = ClockLargeShape,
        title = {
            Text(
                text = stringResource(R.string.alarm_ringtone_system_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(40) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.alarm_ringtone_system_search_hint)) },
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
                Spacer(Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Text(
                        text = stringResource(R.string.alarm_ringtone_system_empty),
                        modifier = Modifier.padding(vertical = 18.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedContentColor(),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(filtered, key = { it.uri }) { item ->
                            val selected = item.uri == selectedUri
                            val rowInteraction = remember(item.uri) { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ClockSmallShape)
                                    .background(if (selected) colors.primary.copy(alpha = 0.10f) else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickableWithFeedback(
                                        interactionSource = rowInteraction,
                                        role = Role.RadioButton,
                                        onClick = { onSelect(item) },
                                    )
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.title,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) colors.primary else colors.onSurface,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 2,
                                )
                                if (selected) {
                                    ActionIcon(
                                        type = ActionIconType.CHECK,
                                        modifier = Modifier.size(20.dp),
                                        tint = colors.primary,
                                    )
                                }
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
        dismissButton = if (onRemove != null) {
            {
                TextButton(onClick = onRemove) {
                    Text(text = stringResource(R.string.alarm_ringtone_system_remove), color = colors.error)
                }
            }
        } else {
            null
        },
    )
}

/** Live permission / battery-optimization state, refreshed whenever the page resumes. */
private data class PermissionStatus(
    val notification: Boolean,
    val exactAlarm: Boolean,
    val fullScreen: Boolean,
    val ignoringBattery: Boolean,
)

@Composable
private fun rememberPermissionStatus(): PermissionStatus {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return remember(tick, context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val powerManager = context.getSystemService(PowerManager::class.java)
        PermissionStatus(
            notification = AlarmNotifier.canPostNotifications(context),
            exactAlarm = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager?.canScheduleExactAlarms() == true,
            fullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || AlarmNotifier.canUseFullScreenIntent(context),
            ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true,
        )
    }
}

private fun appDetailsIntent(context: Context): Intent = Intent(
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    Uri.fromParts("package", context.packageName, null),
).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun startFirstAvailable(context: Context, vararg intents: Intent): Boolean {
    for (intent in intents) {
        val opened = runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
        if (opened) return true
    }
    return false
}

@Composable
private fun PermissionGuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val status = rememberPermissionStatus()
    var requestedNotification by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val grantedText = stringResource(R.string.settings_permissions_granted)
    val deniedText = stringResource(R.string.settings_permissions_denied)
    val enableText = stringResource(R.string.settings_permissions_action_enable)
    val settingsText = stringResource(R.string.settings_permissions_action_settings)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ClockDesign.palette.card,
        shape = ClockLargeShape,
        title = {
            Text(
                text = stringResource(R.string.settings_permissions),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            ) {
                PermissionRow(
                    title = stringResource(R.string.settings_permissions_notification),
                    desc = stringResource(R.string.settings_permissions_notification_desc),
                    granted = status.notification,
                    grantedText = grantedText,
                    deniedText = deniedText,
                    actionLabel = if (!status.notification && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !requestedNotification) enableText else settingsText,
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !status.notification && !requestedNotification) {
                            requestedNotification = true
                            runCatching { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        } else {
                            startFirstAvailable(
                                context,
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                appDetailsIntent(context),
                            )
                        }
                    },
                )
                PermissionRow(
                    title = stringResource(R.string.settings_permissions_exact_alarm),
                    desc = stringResource(R.string.settings_permissions_exact_alarm_desc),
                    granted = status.exactAlarm,
                    grantedText = grantedText,
                    deniedText = deniedText,
                    actionLabel = if (status.exactAlarm) settingsText else enableText,
                    onAction = {
                        val intents = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            arrayOf(
                                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null)),
                                appDetailsIntent(context),
                            )
                        } else {
                            arrayOf(appDetailsIntent(context))
                        }
                        startFirstAvailable(context, *intents)
                    },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    PermissionRow(
                        title = stringResource(R.string.settings_permissions_fullscreen),
                        desc = stringResource(R.string.settings_permissions_fullscreen_desc),
                        granted = status.fullScreen,
                        grantedText = grantedText,
                        deniedText = deniedText,
                        actionLabel = if (status.fullScreen) settingsText else enableText,
                        onAction = {
                            startFirstAvailable(
                                context,
                                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.fromParts("package", context.packageName, null)),
                                appDetailsIntent(context),
                            )
                        },
                    )
                }
                PermissionRow(
                    title = stringResource(R.string.settings_permissions_battery),
                    desc = stringResource(R.string.settings_permissions_battery_desc),
                    granted = status.ignoringBattery,
                    grantedText = grantedText,
                    deniedText = deniedText,
                    actionLabel = if (status.ignoringBattery) settingsText else enableText,
                    onAction = {
                        startFirstAvailable(
                            context,
                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                            appDetailsIntent(context),
                        )
                    },
                )
                PermissionRow(
                    title = stringResource(R.string.settings_permissions_autostart),
                    desc = stringResource(R.string.settings_permissions_autostart_desc),
                    granted = null,
                    grantedText = grantedText,
                    deniedText = deniedText,
                    actionLabel = settingsText,
                    onAction = { startFirstAvailable(context, appDetailsIntent(context)) },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_permissions_autostart_guide),
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 19.sp,
                    color = mutedContentColor(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_ok))
            }
        },
    )
}

@Composable
private fun PermissionRow(
    title: String,
    desc: String,
    granted: Boolean?,
    grantedText: String,
    deniedText: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = mutedContentColor(),
            )
            if (granted != null) {
                Text(
                    text = if (granted) grantedText else deniedText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
        }
        TextButton(onClick = onAction) {
            Text(text = actionLabel)
        }
    }
}

private fun queryDocumentDisplayName(resolver: ContentResolver, uri: Uri): String? =
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

private fun customNameFor(
    customRingtoneId: Long,
    customRingtones: List<CustomRingtone>,
    legacyName: String?,
): String? = customRingtoneId.takeIf { it >= 0L }
    ?.let { id -> customRingtones.firstOrNull { it.id == id }?.name }
    ?: legacyName

@Composable
private fun vibrateLabel(mode: VibrateMode): String = stringResource(
    when (mode) {
        VibrateMode.DEFAULT -> R.string.alarm_vibrate_default
        VibrateMode.STRONG -> R.string.alarm_vibrate_strong
        VibrateMode.RAPID -> R.string.alarm_vibrate_rapid
        VibrateMode.OFF -> R.string.alarm_vibrate_off
    },
)

@Composable
private fun wakeMissionLabel(type: WakeMissionType): String = stringResource(
    when (type) {
        WakeMissionType.NONE -> R.string.alarm_wake_mission_none
        WakeMissionType.MATH_EASY -> R.string.alarm_wake_mission_math_easy
        WakeMissionType.MATH_MEDIUM -> R.string.alarm_wake_mission_math_medium
        WakeMissionType.MATH_HARD -> R.string.alarm_wake_mission_math_hard
        WakeMissionType.TYPING -> R.string.alarm_wake_mission_typing
        WakeMissionType.MEMORY -> R.string.alarm_wake_mission_memory
    },
)

@Composable
private fun dismissModeName(mode: DismissMode): String = stringResource(
    when (mode) {
        DismissMode.BUTTON -> R.string.settings_dismiss_button
        DismissMode.VOLUME_KEY -> R.string.settings_dismiss_volume
        DismissMode.SHAKE -> R.string.settings_dismiss_shake
        DismissMode.FLIP -> R.string.settings_dismiss_flip
    },
)

private fun Set<DayOfWeek>.toMask(): Int =
    fold(0) { mask, day -> mask or (1 shl day.ordinal) }

private fun Int.toDays(): Set<DayOfWeek> =
    DayOfWeek.entries.filter { (this and (1 shl it.ordinal)) != 0 }.toSet()

private fun currentFadeSeconds(settings: ClockSettings): Int =
    if (settings.fadeInEnabled) settings.fadeInSeconds.coerceIn(0, 30) else 0

@Composable
private fun themeModeName(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.settings_theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.settings_theme_light)
    ThemeMode.DARK -> stringResource(R.string.settings_theme_dark)
}

@Composable
private fun fontScaleName(mode: FontScale): String = when (mode) {
    FontScale.SYSTEM -> stringResource(R.string.settings_font_scale_system)
    FontScale.STANDARD -> stringResource(R.string.settings_font_scale_standard)
    FontScale.LARGE -> stringResource(R.string.settings_font_scale_large)
    FontScale.XLARGE -> stringResource(R.string.settings_font_scale_xlarge)
}

@Composable
private fun fadeInLabel(settings: ClockSettings): String {
    val seconds = currentFadeSeconds(settings)
    return if (seconds == 0) {
        stringResource(R.string.settings_fade_in_off)
    } else {
        stringResource(R.string.settings_fade_in_option, seconds)
    }
}

@Composable
private fun AlarmSettingsPage(
    settings: ClockSettings,
    customRingtoneName: String?,
    customRingtones: List<CustomRingtone>,
    systemRingtoneName: String?,
    systemRingtoneUri: String?,
    holidayData: HolidayDataInfo,
    onImportCustomRingtone: (Uri) -> Boolean,
    onRemoveCustomRingtone: (Long?) -> Unit,
    onSelectSystemRingtone: (String, String) -> Boolean,
    onRemoveSystemRingtone: () -> Unit,
    onImportCustomHolidays: (Uri) -> Boolean,
    onRemoveCustomHolidays: () -> Unit,
    onExportBackup: (Uri) -> Boolean,
    onImportBackup: (Uri) -> Boolean,
    onUpdate: (ClockSettings) -> Unit,
    onBack: () -> Unit,
) {
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var systemPicker by remember { mutableStateOf(false) }
    var pendingBackupImport by remember { mutableStateOf<Uri?>(null) }
    val context = LocalContext.current
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (onImportCustomRingtone(uri)) {
                onUpdate(settings.copy(defaultRingtone = AlarmRingtone.CUSTOM))
                Toast.makeText(context, R.string.alarm_ringtone_import_success, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, R.string.alarm_ringtone_import_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val launchRingtoneImport = {
        runCatching { ringtonePicker.launch(arrayOf("audio/*")) }
            .onFailure { Toast.makeText(context, R.string.alarm_ringtone_import_failed, Toast.LENGTH_SHORT).show() }
    }
    val holidayPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (onImportCustomHolidays(uri)) {
                Toast.makeText(context, R.string.settings_holiday_import_success, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, R.string.settings_holiday_import_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val launchHolidayImport = {
        runCatching { holidayPicker.launch(arrayOf("text/plain")) }
            .onFailure { Toast.makeText(context, R.string.settings_holiday_import_failed, Toast.LENGTH_SHORT).show() }
    }
    val backupExportName = remember {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        "clock-backup-$stamp.json"
    }
    val backupExportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = onExportBackup(uri)
            Toast.makeText(
                context,
                if (ok) R.string.settings_backup_export_success else R.string.settings_backup_export_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val launchBackupExport: () -> Unit = {
        runCatching { backupExportPicker.launch(backupExportName) }
            .onFailure { Toast.makeText(context, R.string.settings_backup_export_failed, Toast.LENGTH_SHORT).show() }
    }
    val backupImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingBackupImport = uri
    }
    val launchBackupImport: () -> Unit = {
        runCatching { backupImportPicker.launch(arrayOf("*/*")) }
            .onFailure { Toast.makeText(context, R.string.settings_backup_import_failed, Toast.LENGTH_SHORT).show() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PageHeader(
            title = stringResource(R.string.alarm_settings_title),
            onBack = onBack,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "section-appearance") {
                SectionLabel(stringResource(R.string.settings_section_appearance))
            }
            item(key = "card-appearance") {
                ZenCard {
                    Column {
                        SettingsRow(
                            title = stringResource(R.string.settings_theme),
                            subtitle = stringResource(R.string.settings_theme_desc),
                            value = themeModeName(settings.themeMode),
                            onClick = { dialog = SettingsDialog.THEME_MODE },
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_font_scale),
                            subtitle = stringResource(R.string.settings_font_scale_desc),
                            value = fontScaleName(settings.fontScale),
                            onClick = { dialog = SettingsDialog.FONT_SCALE },
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            RowDivider()
                            SettingsRow(
                                title = stringResource(R.string.settings_dynamic_color),
                                subtitle = stringResource(R.string.settings_dynamic_color_desc),
                                trailing = {
                                    ClockSwitch(
                                        checked = settings.dynamicColor,
                                        onCheckedChange = { onUpdate(settings.copy(dynamicColor = it)) },
                                        contentDescription = stringResource(R.string.settings_dynamic_color),
                                    )
                                },
                            )
                        }
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_pure_black),
                            subtitle = stringResource(R.string.settings_pure_black_desc),
                            trailing = {
                                ClockSwitch(
                                    checked = settings.pureBlack,
                                    onCheckedChange = { onUpdate(settings.copy(pureBlack = it)) },
                                    contentDescription = stringResource(R.string.settings_pure_black),
                                )
                            },
                        )
                    }
                }
            }
            item(key = "section-alarm") {
                SectionLabel(stringResource(R.string.settings_section_alarm))
            }
            item(key = "card-alarm") {
                ZenCard {
                    Column {
                        SettingsRow(
                            title = stringResource(R.string.settings_ring_duration),
                            subtitle = stringResource(R.string.settings_ring_duration_desc),
                            value = stringResource(R.string.settings_ring_duration_option, settings.ringDurationMinutes),
                            onClick = { dialog = SettingsDialog.RING_DURATION },
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_dismiss_mode),
                            value = dismissModeName(settings.dismissMode),
                            onClick = { dialog = SettingsDialog.DISMISS_MODE },
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_default_ringtone),
                            value = ringtoneName(settings.defaultRingtone, customRingtoneName, systemRingtoneName),
                            onClick = { dialog = SettingsDialog.DEFAULT_RINGTONE },
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_upcoming_notify),
                            subtitle = stringResource(R.string.settings_upcoming_notify_desc),
                            trailing = {
                                ClockSwitch(
                                    checked = settings.upcomingNotifyEnabled,
                                    onCheckedChange = { onUpdate(settings.copy(upcomingNotifyEnabled = it)) },
                                    contentDescription = stringResource(R.string.settings_upcoming_notify),
                                )
                            },
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_fade_in),
                            subtitle = stringResource(R.string.settings_fade_in_desc),
                            value = fadeInLabel(settings),
                            onClick = { dialog = SettingsDialog.FADE_IN },
                        )
                    }
                }
            }
            item(key = "card-permissions") {
                ZenCard {
                    SettingsRow(
                        title = stringResource(R.string.settings_permissions),
                        subtitle = stringResource(R.string.settings_permissions_summary),
                        onClick = { dialog = SettingsDialog.PERMISSIONS },
                    )
                }
            }
            item(key = "section-other") {
                SectionLabel(
                    text = stringResource(R.string.settings_section_other),
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            item(key = "card-other") {
                ZenCard {
                    Column {
                        SettingsRow(
                            title = stringResource(R.string.settings_holiday_data),
                            value = holidayData.customName ?: stringResource(
                                R.string.settings_holiday_value_builtin,
                                holidayData.startYear,
                                holidayData.endYear,
                            ),
                            onClick = { dialog = SettingsDialog.HOLIDAYS },
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_backup_export),
                            subtitle = stringResource(R.string.settings_backup_export_desc),
                            onClick = launchBackupExport,
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_backup_import),
                            subtitle = stringResource(R.string.settings_backup_import_desc),
                            onClick = launchBackupImport,
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_about),
                            onClick = { dialog = SettingsDialog.ABOUT },
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_privacy),
                            onClick = { dialog = SettingsDialog.PRIVACY },
                        )
                        RowDivider()
                        SettingsRow(
                            title = stringResource(R.string.settings_version),
                            value = BuildConfig.VERSION_NAME,
                        )
                    }
                }
            }
        }
    }

    when (dialog) {
        SettingsDialog.RING_DURATION -> ChoiceDialog(
            title = stringResource(R.string.settings_ring_duration),
            options = ClockSettings.RING_DURATION_OPTIONS.map { minutes ->
                ChoiceOption(
                    label = stringResource(R.string.settings_ring_duration_option, minutes),
                    selected = minutes == settings.ringDurationMinutes,
                )
            },
            onSelect = { index ->
                onUpdate(settings.copy(ringDurationMinutes = ClockSettings.RING_DURATION_OPTIONS[index]))
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        SettingsDialog.DISMISS_MODE -> ChoiceDialog(
            title = stringResource(R.string.settings_dismiss_mode),
            options = DismissMode.entries.map { mode ->
                ChoiceOption(label = dismissModeName(mode), selected = mode == settings.dismissMode)
            },
            onSelect = { index ->
                onUpdate(settings.copy(dismissMode = DismissMode.entries[index]))
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        SettingsDialog.DEFAULT_RINGTONE -> {
            val options = buildList {
                add(AlarmRingtone.MORNING)
                add(AlarmRingtone.BREEZE)
                add(AlarmRingtone.BELL)
                add(AlarmRingtone.RANDOM)
                if (systemRingtoneName != null) add(AlarmRingtone.SYSTEM)
                if (customRingtoneName != null || customRingtones.isNotEmpty()) add(AlarmRingtone.CUSTOM)
            }
            ChoiceDialog(
                title = stringResource(R.string.settings_default_ringtone),
                options = options.map { ringtone ->
                    ChoiceOption(
                        label = ringtoneName(ringtone, customRingtoneName, systemRingtoneName),
                        selected = ringtone == settings.defaultRingtone,
                    )
                },
                onSelect = { index ->
                    onUpdate(settings.copy(defaultRingtone = options[index]))
                    dialog = null
                },
                onDismiss = { dialog = null },
                footer = {
                    RingtoneDialogFooter(
                        hasCustom = customRingtones.isNotEmpty() || customRingtoneName != null,
                        hasSystem = systemRingtoneName != null,
                        onPickSystem = {
                            dialog = null
                            systemPicker = true
                        },
                        onImport = {
                            dialog = null
                            launchRingtoneImport()
                        },
                        onRemoveCustom = {
                            onRemoveCustomRingtone(null)
                            dialog = null
                        },
                        onRemoveSystem = {
                            onRemoveSystemRingtone()
                            dialog = null
                        },
                    )
                },
            )
        }

        SettingsDialog.FADE_IN -> ChoiceDialog(
            title = stringResource(R.string.settings_fade_in_duration),
            options = ClockSettings.FADE_IN_OPTIONS.map { seconds ->
                ChoiceOption(
                    label = if (seconds == 0) {
                        stringResource(R.string.settings_fade_in_off)
                    } else {
                        stringResource(R.string.settings_fade_in_option, seconds)
                    },
                    selected = currentFadeSeconds(settings) == seconds,
                )
            },
            onSelect = { index ->
                val seconds = ClockSettings.FADE_IN_OPTIONS[index]
                onUpdate(settings.copy(fadeInEnabled = seconds > 0, fadeInSeconds = seconds))
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        SettingsDialog.THEME_MODE -> ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = ThemeMode.entries.map { mode ->
                ChoiceOption(label = themeModeName(mode), selected = mode == settings.themeMode)
            },
            onSelect = { index ->
                onUpdate(settings.copy(themeMode = ThemeMode.entries[index]))
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        SettingsDialog.FONT_SCALE -> ChoiceDialog(
            title = stringResource(R.string.settings_font_scale),
            options = FontScale.entries.map { mode ->
                ChoiceOption(label = fontScaleName(mode), selected = mode == settings.fontScale)
            },
            onSelect = { index ->
                onUpdate(settings.copy(fontScale = FontScale.entries[index]))
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        SettingsDialog.PERMISSIONS -> PermissionGuideDialog(onDismiss = { dialog = null })

        SettingsDialog.HOLIDAYS -> {
            val summary = holidaySummaryText(holidayData)
            InfoDialog(
                title = stringResource(R.string.settings_holiday_data),
                content = summary + "\n\n" + stringResource(R.string.settings_holiday_dialog_hint),
                onDismiss = { dialog = null },
                footer = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                dialog = null
                                launchHolidayImport()
                            },
                        ) {
                            Text(text = stringResource(R.string.settings_holiday_import))
                        }
                        if (holidayData.isCustom) {
                            TextButton(
                                onClick = {
                                    onRemoveCustomHolidays()
                                    dialog = null
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_holiday_remove_custom),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                },
            )
        }

        SettingsDialog.ABOUT -> InfoDialog(
            title = stringResource(R.string.settings_about),
            content = stringResource(R.string.settings_about_content),
            onDismiss = { dialog = null },
        )

        SettingsDialog.PRIVACY -> InfoDialog(
            title = stringResource(R.string.settings_privacy),
            content = stringResource(R.string.settings_privacy_content),
            onDismiss = { dialog = null },
        )

        null -> Unit
    }

    val pendingBackup = pendingBackupImport
    if (pendingBackup != null) {
        InfoDialog(
            title = stringResource(R.string.settings_backup_import_confirm_title),
            content = stringResource(R.string.settings_backup_import_confirm_message),
            onDismiss = { pendingBackupImport = null },
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { pendingBackupImport = null }) {
                        Text(text = stringResource(R.string.settings_backup_cancel))
                    }
                    TextButton(
                        onClick = {
                            pendingBackupImport = null
                            val ok = onImportBackup(pendingBackup)
                            Toast.makeText(
                                context,
                                if (ok) R.string.settings_backup_import_success else R.string.settings_backup_import_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    ) {
                        Text(text = stringResource(R.string.settings_backup_confirm))
                    }
                }
            },
        )
    }

    if (systemPicker) {
        SystemRingtonePickerDialog(
            selectedUri = systemRingtoneUri,
            onSelect = { chosen ->
                systemPicker = false
                if (onSelectSystemRingtone(chosen.uri, chosen.title)) {
                    onUpdate(settings.copy(defaultRingtone = AlarmRingtone.SYSTEM))
                } else {
                    Toast.makeText(context, R.string.alarm_ringtone_system_select_failed, Toast.LENGTH_SHORT).show()
                }
            },
            onRemove = if (systemRingtoneName != null) {
                {
                    systemPicker = false
                    onRemoveSystemRingtone()
                }
            } else {
                null
            },
            onDismiss = { systemPicker = false },
        )
    }
}

@Composable
private fun holidaySummaryText(info: HolidayDataInfo): String =
    if (info.customName != null) {
        stringResource(
            R.string.settings_holiday_summary_custom,
            info.customName,
            info.startYear,
            info.endYear,
            info.offDayCount,
            info.makeupWorkdayCount,
        )
    } else {
        stringResource(
            R.string.settings_holiday_summary_builtin,
            info.startYear,
            info.endYear,
            info.offDayCount,
            info.makeupWorkdayCount,
        )
    }

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(start = 6.dp, top = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = mutedContentColor(),
    )
}
