package com.zenkit.clock.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ChinaHolidays
import com.zenkit.clock.domain.time.RingAlert
import com.zenkit.clock.widget.ClockWidgetProvider
import com.zenkit.clock.widget.NextAlarmWidgetProvider

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? ClockApplication ?: return
        when (intent?.action) {
            ACTION_FIRE_ALARM -> handleFire(context, app, intent)
            ACTION_UPCOMING_ALARM -> handleUpcoming(context, app, intent)
            ACTION_FIRE_SNOOZE -> handleSnooze(context, intent)
        }
    }

    private fun handleFire(context: Context, app: ClockApplication, intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        val container = app.container
        val repository = container.repository
        val alarm = repository.loadAlarms().firstOrNull { it.id == alarmId } ?: return
        // A ring broadcast already queued when the alarm was disabled must not ring.
        if (!alarm.enabled) return
        val settings = repository.loadSettings()

        AlarmNotifier.cancelUpcoming(context, alarmId)

        val updated = Alarms.afterFired(alarm)
        repository.saveAlarms(repository.loadAlarms().map { if (it.id == alarmId) updated else it })
        // One-shot alarms cancel themselves; repeating alarms roll forward to the next occurrence.
        AlarmPlanner.apply(
            scheduler = container.alarmScheduler,
            alarm = updated,
            settings = settings,
            nowMillis = System.currentTimeMillis(),
            calendar = ChinaHolidays.calendar,
        )
        // A one-shot alarm just disabled itself; keep the home screen widgets' next-alarm lines fresh.
        ClockWidgetProvider.requestRefresh(context)
        NextAlarmWidgetProvider.requestRefresh(context)
        RingLauncher.start(context, RingAlert.fromAlarm(alarm, settings))
    }

    private fun handleUpcoming(context: Context, app: ClockApplication, intent: Intent) {
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        val repository = app.container.repository
        val alarm = repository.loadAlarms().firstOrNull { it.id == alarmId } ?: return
        if (!alarm.enabled || !repository.loadSettings().upcomingNotifyEnabled) return
        AlarmNotifier.notifyUpcoming(context, alarm)
    }

    private fun handleSnooze(context: Context, intent: Intent) {
        val alert = RingAlertExtras.read(intent) ?: return
        RingLauncher.start(context, alert)
    }

    companion object {
        const val ACTION_FIRE_ALARM = "com.zenkit.clock.action.FIRE_ALARM"
        const val ACTION_UPCOMING_ALARM = "com.zenkit.clock.action.UPCOMING_ALARM"
        const val ACTION_FIRE_SNOOZE = "com.zenkit.clock.action.FIRE_SNOOZE"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
    }
}
