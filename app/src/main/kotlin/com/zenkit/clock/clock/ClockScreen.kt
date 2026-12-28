package com.zenkit.clock.clock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.clock.R
import com.zenkit.clock.alarm.AlarmViewModel
import com.zenkit.clock.alarm.nextAlarmTriggerText
import com.zenkit.clock.domain.time.TimeFormat
import com.zenkit.clock.domain.time.WorldClock
import com.zenkit.clock.ui.ZenCard
import com.zenkit.clock.ui.clockDigitsStyle
import com.zenkit.clock.ui.mutedContentColor
import com.zenkit.clock.ui.rememberWallClockMillis
import com.zenkit.clock.ui.utcOffsetLabel
import com.zenkit.clock.worldclock.CityCatalog
import com.zenkit.common.designsystem.ZenKitShapes
import java.time.Instant
import java.time.ZoneId

@Composable
fun ClockScreen(alarmViewModel: AlarmViewModel) {
    val now = rememberWallClockMillis(1_000L)
    val zone = remember { ZoneId.systemDefault() }
    val zoneId = zone.id
    val hourMinute = TimeFormat.formatHourMinute(now, zoneId)
    val seconds = TimeFormat.formatSeconds(now, zoneId)
    val dateText = TimeFormat.formatChineseDate(WorldClock.dateAt(now, zoneId))
    val offsetLabel = utcOffsetLabel(zone.rules.getOffset(Instant.ofEpochMilli(now)))
    val cityName = CityCatalog.displayName(zoneId)

    val alarms by alarmViewModel.alarms.collectAsState()
    val nextAlarm = remember(alarms, now) {
        alarms.filter { it.enabled }
            .mapNotNull { alarm -> alarmViewModel.nextTriggerOf(alarm, now)?.let { alarm to it } }
            .minByOrNull { it.second }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(56.dp))

        Text(
            text = stringResource(R.string.clock_local_label),
            style = MaterialTheme.typography.titleSmall,
            color = mutedContentColor(),
            letterSpacing = 2.sp,
        )

        Spacer(Modifier.height(24.dp))

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = hourMinute,
                style = clockDigitsStyle(size = 76, weight = FontWeight.W300),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )
            Text(
                text = ":$seconds",
                modifier = Modifier.padding(start = 2.dp, bottom = 9.dp),
                style = clockDigitsStyle(size = 36, weight = FontWeight.W300),
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                maxLines = 1,
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = dateText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(20.dp))

        Surface(
            shape = ZenKitShapes.Pill,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Text(
                text = "$cityName · $offsetLabel",
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelLarge,
            )
        }

        Spacer(Modifier.weight(1f))

        if (nextAlarm != null) {
            val (alarm, triggerAt) = nextAlarm
            ZenCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(36.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary,
                                shape = ZenKitShapes.Pill,
                            ),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.clock_next_alarm_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = mutedContentColor(),
                        )
                        Spacer(Modifier.height(4.dp))
                        val alarmName = alarm.label.ifBlank { stringResource(R.string.clock_default_alarm_label) }
                        Text(
                            text = "$alarmName · ${nextAlarmTriggerText(triggerAt, now)}",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = TimeFormat.formatTime(alarm.hour, alarm.minute),
                        style = clockDigitsStyle(size = 28),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}
