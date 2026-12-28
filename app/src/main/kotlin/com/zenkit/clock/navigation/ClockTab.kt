package com.zenkit.clock.navigation

import com.zenkit.clock.R
import com.zenkit.clock.ui.NavIconType

/** Bottom floating capsule tabs, ordered like the ColorOS clock app: 闹钟 / 世界时钟 / 秒表 / 计时器. */
enum class ClockTab(
    val titleRes: Int,
    val icon: NavIconType,
) {
    ALARM(R.string.tab_alarm, NavIconType.ALARM),
    WORLD_CLOCK(R.string.tab_world_clock, NavIconType.WORLD),
    STOPWATCH(R.string.tab_stopwatch, NavIconType.STOPWATCH),
    TIMER(R.string.tab_timer, NavIconType.TIMER),
}
