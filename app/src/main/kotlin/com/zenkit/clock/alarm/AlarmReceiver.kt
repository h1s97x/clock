package com.zenkit.clock.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.domain.time.Alarms

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_FIRE_ALARM) return
        val app = context.applicationContext as? ClockApplication ?: return
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        val repository = app.container.repository
        val alarm = repository.loadAlarms().firstOrNull { it.id == alarmId } ?: return

        AlarmNotifier.notifyAlarm(context, alarm)

        val updated = Alarms.afterFired(alarm)
        repository.saveAlarms(repository.loadAlarms().map { if (it.id == alarmId) updated else it })
        if (updated.enabled) {
            val next = Alarms.nextTriggerMillis(updated, System.currentTimeMillis()) ?: return
            app.container.alarmScheduler.schedule(updated, next)
        }
    }

    companion object {
        const val ACTION_FIRE_ALARM = "com.zenkit.clock.action.FIRE_ALARM"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
    }
}
