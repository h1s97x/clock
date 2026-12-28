package com.zenkit.clock.navigation

import com.zenkit.clock.R
import com.zenkit.clock.ui.NavIconType

enum class ClockTab(
    val titleRes: Int,
    val icon: NavIconType,
) {
    CLOCK(R.string.tab_clock, NavIconType.CLOCK),
    WORLD_CLOCK(R.string.tab_world_clock, NavIconType.WORLD),
    ALARM(R.string.tab_alarm, NavIconType.ALARM),
    STOPWATCH(R.string.tab_stopwatch, NavIconType.STOPWATCH),
    TIMER(R.string.tab_timer, NavIconType.TIMER),
}
