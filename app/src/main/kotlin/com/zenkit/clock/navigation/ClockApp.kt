package com.zenkit.clock.navigation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.alarm.AlarmScreen
import com.zenkit.clock.alarm.AlarmViewModel
import com.zenkit.clock.stopwatch.StopwatchScreen
import com.zenkit.clock.stopwatch.StopwatchViewModel
import com.zenkit.clock.timer.TimerRingService
import com.zenkit.clock.timer.TimerScreen
import com.zenkit.clock.timer.TimerViewModel
import com.zenkit.clock.ui.ClockHaptic
import com.zenkit.clock.ui.ClockMotion
import com.zenkit.clock.ui.NavTabIcon
import com.zenkit.clock.ui.rememberClockHaptics
import com.zenkit.clock.ui.rememberPressedScale
import com.zenkit.clock.ui.theme.ClockDesign
import com.zenkit.clock.ui.theme.ClockPillShape
import com.zenkit.clock.widget.ClockWidgetProvider
import com.zenkit.clock.widget.NextAlarmWidgetProvider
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
                AlarmViewModel(
                    container.repository,
                    container.timeSource,
                    container.alarmScheduler,
                    customRingtoneStore = container.customRingtoneStore,
                    uriAvailable = { uri ->
                        runCatching {
                            context.contentResolver.openFileDescriptor(android.net.Uri.parse(uri), "r")?.use { true } == true
                        }.getOrDefault(false)
                    },
                )
            }
        },
    )

    val palette = ClockDesign.palette
    val navHidden = remember { mutableStateOf(false) }
    val stateHolder = rememberSaveableStateHolder()

    val exportBackup: (Uri) -> Boolean = { uri ->
        runCatching {
            val raw = container.repository.exportBackup()
            context.contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(raw) } != null
        }.getOrDefault(false)
    }
    val importBackup: (Uri) -> Boolean = { uri ->
        val raw = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull()
        if (raw == null) {
            false
        } else {
            val restored = container.repository.importBackup(raw)
            if (restored) {
                alarmViewModel.reloadAllFromRepository()
                timerViewModel.reloadAllFromRepository()
                worldClockViewModel.reloadFromRepository()
                (context.applicationContext as? ClockApplication)?.rescheduleTimers()
                ClockWidgetProvider.requestRefresh(context)
                NextAlarmWidgetProvider.requestRefresh(context)
            }
            restored
        }
    }

    // A tab switch (e.g. from a notification) always restores the capsule.
    LaunchedEffect(selectedTab) { navHidden.value = false }

    // Alarm / timer receivers update storage in the background; reload when returning to the app.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                alarmViewModel.reloadFromRepository()
                timerViewModel.reloadFromRepository()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 「再来一次」from the timer ring notification restarts a timer while the app stays resumed.
    DisposableEffect(lifecycleOwner) {
        val appContext = context.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                timerViewModel.reloadFromRepository()
            }
        }
        val filter = IntentFilter(TimerRingService.ACTION_TIMER_CHANGED)
        val registered = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appContext.registerReceiver(receiver, filter)
            }
        }.isSuccess
        onDispose {
            if (registered) runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    CompositionLocalProvider(LocalClockNavHidden provides navHidden) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)),
                ),
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    val inDir = if (forward) 1 else -1
                    (
                        slideInHorizontally(
                            animationSpec = tween(ClockMotion.SLOW_MS, easing = FastOutSlowInEasing),
                            initialOffsetX = { inDir * it / 7 },
                        ) + fadeIn(tween(240, delayMillis = 70))
                        ) togetherWith (
                        slideOutHorizontally(
                            animationSpec = tween(ClockMotion.MEDIUM_MS, easing = FastOutSlowInEasing),
                            targetOffsetX = { -inDir * it / 9 },
                        ) + fadeOut(tween(170))
                        )
                },
                label = "clock-tab",
            ) { tab ->
                stateHolder.SaveableStateProvider(tab.name) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        when (tab) {
                            ClockTab.ALARM -> AlarmScreen(
                                viewModel = alarmViewModel,
                                onExportBackup = exportBackup,
                                onImportBackup = importBackup,
                            )
                            ClockTab.WORLD_CLOCK -> WorldClockScreen(viewModel = worldClockViewModel)
                            ClockTab.STOPWATCH -> StopwatchScreen(viewModel = stopwatchViewModel)
                            ClockTab.TIMER -> TimerScreen(viewModel = timerViewModel)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !navHidden.value,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp),
                enter = slideInVertically(
                    animationSpec = tween(ClockMotion.MEDIUM_MS, easing = FastOutSlowInEasing),
                    initialOffsetY = { it / 2 + 1 },
                ) + fadeIn(tween(ClockMotion.MEDIUM_MS, delayMillis = 60)),
                exit = slideOutVertically(
                    animationSpec = tween(ClockMotion.FAST_MS),
                    targetOffsetY = { it / 2 + 1 },
                ) + fadeOut(tween(120)),
            ) {
                FloatingCapsuleNav(
                    selected = selectedTab,
                    onSelected = onTabSelected,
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
    val colors = MaterialTheme.colorScheme
    val palette = ClockDesign.palette
    val haptics = rememberClockHaptics()

    Surface(
        modifier = modifier,
        shape = ClockPillShape,
        color = palette.navContainer,
        contentColor = colors.onSurface,
        shadowElevation = if (palette.isDark) 0.dp else 16.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, palette.navBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClockTab.entries.forEach { tab ->
                val isSelected = tab == selected
                val interaction = remember(tab) { MutableInteractionSource() }
                val scale = rememberPressedScale(interaction, pressedScale = 0.9f)
                val container by animateColorAsState(
                    targetValue = if (isSelected) palette.navSelectedContainer else Color.Transparent,
                    animationSpec = tween(ClockMotion.MEDIUM_MS),
                    label = "nav-container",
                )
                val content by animateColorAsState(
                    targetValue = if (isSelected) colors.primary else colors.onSurface.copy(alpha = 0.55f),
                    animationSpec = tween(ClockMotion.MEDIUM_MS),
                    label = "nav-content",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.08f else 1f,
                    animationSpec = ClockMotion.spatialSpring(dampingRatio = 0.6f, stiffness = 520f),
                    label = "nav-icon",
                )
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(ClockPillShape)
                        .background(container)
                        .clickable(
                            interactionSource = interaction,
                            indication = ripple(bounded = true, color = colors.primary.copy(alpha = 0.2f)),
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    haptics(ClockHaptic.TICK)
                                    onSelected(tab)
                                }
                            },
                        )
                        .padding(horizontal = 15.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NavTabIcon(
                        type = tab.icon,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                        tint = content,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(tab.titleRes),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = content,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
