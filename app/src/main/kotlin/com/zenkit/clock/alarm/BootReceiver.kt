package com.zenkit.clock.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.widget.ClockWidgetProvider
import com.zenkit.clock.widget.NextAlarmWidgetProvider

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action !in RESCHEDULE_ACTIONS) return
        val app = context.applicationContext as? ClockApplication ?: return
        // Reboots reset elapsedRealtime; pause a running stopwatch before any screen restores it.
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) app.recoverStopwatchAfterReboot()
        app.rescheduleAlarms()
        ClockWidgetProvider.requestRefresh(context)
        NextAlarmWidgetProvider.requestRefresh(context)
    }

    private companion object {
        val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
