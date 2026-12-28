package com.zenkit.clock.alarm

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.ui.NavIconType
import com.zenkit.clock.ui.NavTabIcon
import com.zenkit.clock.ui.PrimaryActionButton
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.rememberWallClockMillis
import com.zenkit.common.designsystem.ZenKitShapes
import java.time.DayOfWeek

@Composable
fun AlarmScreen(viewModel: AlarmViewModel) {
    val alarms by viewModel.alarms.collectAsState()
    val now = rememberWallClockMillis(1_000L)
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }

    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { }
    val ensureNotificationPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (alarms.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                NavTabIcon(
                    type = NavIconType.ALARM,
                    modifier = Modifier.size(72.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.alarm_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.alarm_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = mutedContentColor(),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                PrimaryActionButton(
                    text = stringResource(R.string.alarm_add),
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
                items(alarms, key = { it.id }) { alarm ->
                    AlarmCard(
                        alarm = alarm,
                        nowMillis = now,
                        nextTriggerMillis = viewModel.nextTriggerOf(alarm, now),
                        onToggle = { enabled ->
                            if (enabled) ensureNotificationPermission()
                            viewModel.toggle(alarm, enabled)
                        },
                        onEdit = { editingId = alarm.id },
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
                    contentDescription = stringResource(R.string.alarm_add),
                )
            }
        }
    }

    if (showAddDialog) {
        key("add") {
            AlarmEditDialog(
                initial = null,
                onDismiss = { showAddDialog = false },
                onSave = { alarm ->
                    if (alarm.enabled) ensureNotificationPermission()
                    viewModel.saveAlarm(alarm)
                    showAddDialog = false
                },
            )
        }
    }

    val editingAlarm = editingId?.let { id -> alarms.firstOrNull { it.id == id } }
    if (editingAlarm != null) {
        key(editingAlarm.id) {
            AlarmEditDialog(
                initial = editingAlarm,
                onDismiss = { editingId = null },
                onSave = { alarm ->
                    if (alarm.enabled) ensureNotificationPermission()
                    viewModel.saveAlarm(alarm)
                    editingId = null
                },
                onDelete = { alarm ->
                    viewModel.delete(alarm)
                    editingId = null
                },
            )
        }
    }
}

@Composable
private fun AlarmCard(
    alarm: Alarm,
    nowMillis: Long,
    nextTriggerMillis: Long?,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val enabledAlpha = if (alarm.enabled) 1f else 0.4f
    ZenCard(
        modifier = Modifier
            .clip(ZenKitShapes.Card)
            .clickable(onClick = onEdit),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = TimeFormat.formatTime(alarm.hour, alarm.minute),
                    style = clockDigitsStyle(size = 40, weight = FontWeight.W300),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = enabledAlpha),
                    maxLines = 1,
                )
                if (alarm.label.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = alarm.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (alarm.enabled) 0.85f else 0.4f),
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = repeatDaysSummary(alarm.repeatDays),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                )
                if (nextTriggerMillis != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = nextAlarmTriggerText(nextTriggerMillis, nowMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = alarm.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    uncheckedTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    uncheckedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f),
                ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmEditDialog(
    initial: Alarm?,
    onDismiss: () -> Unit,
    onSave: (Alarm) -> Unit,
    onDelete: ((Alarm) -> Unit)? = null,
) {
    val timeState = rememberTimePickerState(
        initialHour = initial?.hour ?: 7,
        initialMinute = initial?.minute ?: 30,
        is24Hour = true,
    )
    var label by rememberSaveable { mutableStateOf(initial?.label ?: "") }
    var repeatDays by remember {
        mutableStateOf(initial?.repeatDays ?: emptySet<DayOfWeek>())
    }
    val dayLetters = stringArrayResource(R.array.alarm_weekday_short)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.alarm_add_title else R.string.alarm_edit_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TimeInput(state = timeState)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.alarm_label_hint)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = day in repeatDays
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                    },
                                )
                                .clickable {
                                    repeatDays = if (selected) repeatDays - day else repeatDays + day
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = dayLetters[day.value - 1],
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = repeatDaysSummary(repeatDays),
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor(),
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        Alarm(
                            id = initial?.id ?: 0L,
                            hour = timeState.hour,
                            minute = timeState.minute,
                            label = label.trim(),
                            repeatDays = repeatDays,
                            enabled = initial?.enabled ?: true,
                        ),
                    )
                },
                shape = ZenKitShapes.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (initial != null && onDelete != null) {
                    TextButton(onClick = { onDelete(initial) }) {
                        Text(
                            text = stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
    )
}
