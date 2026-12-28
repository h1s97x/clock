package com.zenkit.clock.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.alarm.AlarmScreen
import com.zenkit.clock.alarm.AlarmViewModel
import com.zenkit.clock.clock.ClockScreen
import com.zenkit.clock.stopwatch.StopwatchScreen
import com.zenkit.clock.stopwatch.StopwatchViewModel
import com.zenkit.clock.timer.TimerScreen
import com.zenkit.clock.timer.TimerViewModel
import com.zenkit.clock.ui.NavTabIcon
import com.zenkit.clock.worldclock.WorldClockScreen
import com.zenkit.clock.worldclock.WorldClockViewModel
import com.zenkit.common.ui.ZenKitTopBar

@Composable
fun ClockApp(
    selectedTab: ClockTab = ClockTab.CLOCK,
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
            initializer { TimerViewModel(container.repository, container.timeSource) }
        },
    )
    val alarmViewModel: AlarmViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                AlarmViewModel(container.repository, container.timeSource, container.alarmScheduler)
            }
        },
    )

    val tabs = ClockTab.entries
    val currentTab = selectedTab

    BackHandler(enabled = currentTab != ClockTab.CLOCK) {
        onTabSelected(ClockTab.CLOCK)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ZenKitTopBar(title = stringResource(currentTab.titleRes))
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { onTabSelected(tab) },
                        icon = { NavTabIcon(type = tab.icon) },
                        label = { Text(stringResource(tab.titleRes), maxLines = 1) },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (currentTab) {
                ClockTab.CLOCK -> ClockScreen(alarmViewModel = alarmViewModel)
                ClockTab.WORLD_CLOCK -> WorldClockScreen(viewModel = worldClockViewModel)
                ClockTab.ALARM -> AlarmScreen(viewModel = alarmViewModel)
                ClockTab.STOPWATCH -> StopwatchScreen(viewModel = stopwatchViewModel)
                ClockTab.TIMER -> TimerScreen(viewModel = timerViewModel)
            }
        }
    }
}
