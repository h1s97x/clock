package com.zenkit.clock.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.alarm.AlarmScreen
import com.zenkit.clock.alarm.AlarmViewModel
import com.zenkit.clock.stopwatch.StopwatchScreen
import com.zenkit.clock.stopwatch.StopwatchViewModel
import com.zenkit.clock.timer.TimerScreen
import com.zenkit.clock.timer.TimerViewModel
import com.zenkit.clock.ui.NavTabIcon
import com.zenkit.clock.ui.theme.ClockPillShape
import com.zenkit.clock.worldclock.WorldClockScreen
import com.zenkit.clock.worldclock.WorldClockViewModel

/** Set to true by detail pages (alarm edit / alarm settings) so the floating tab bar steps aside. */
val LocalClockNavHidden: androidx.compose.runtime.ProvidableCompositionLocal<MutableState<Boolean>> =
    compositionLocalOf { mutableStateOf(false) }

@Composable
fun ClockApp(
    selectedTab: ClockTab = ClockTab.ALARM,
    onTabSelected: (ClockTab) -> Unit = {},
) {
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as ClockApplication).container
    }

    val worldClockViewModel: WorldClockViewModel = viewModel(
        factory = viewModelFactory {
            initializer { WorldClockViewModel(container.repository) }
        },
    )
    val stopwatchViewModel: StopwatchViewModel = viewModel(
        factory = viewModelFactory {
            initializer { StopwatchViewModel(container.repository, container.timeSource) }
        },
    )
    val timerViewModel: TimerViewModel = viewModel(
        factory = viewModelFactory {
            initializer { TimerViewModel(container.repository, container.timeSource, container.timerScheduler) }
        },
    )
    val alarmViewModel: AlarmViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                AlarmViewModel(container.repository, container.timeSource, container.alarmScheduler)
            }
        },
    )

    val navHidden = remember { mutableStateOf(false) }
    CompositionLocalProvider(LocalClockNavHidden provides navHidden) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                when (selectedTab) {
                    ClockTab.ALARM -> AlarmScreen(viewModel = alarmViewModel)
                    ClockTab.WORLD_CLOCK -> WorldClockScreen(viewModel = worldClockViewModel)
                    ClockTab.STOPWATCH -> StopwatchScreen(viewModel = stopwatchViewModel)
                    ClockTab.TIMER -> TimerScreen(viewModel = timerViewModel)
                }
            }

            if (!navHidden.value) {
                FloatingCapsuleNav(
                    selected = selectedTab,
                    onSelected = onTabSelected,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp),
                )
            }
        }
    }
}

@Composable
private fun FloatingCapsuleNav(
    selected: ClockTab,
    onSelected: (ClockTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = ClockPillShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 12.dp,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClockTab.entries.forEach { tab ->
                val isSelected = tab == selected
                val contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                }
                Column(
                    modifier = Modifier
                        .clip(ClockPillShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
                        )
                        .clickable { onSelected(tab) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NavTabIcon(
                        type = tab.icon,
                        modifier = Modifier.size(22.dp),
                        tint = contentColor,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(tab.titleRes),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = contentColor,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
