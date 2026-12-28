package com.zenkit.clock

import android.app.Application
import com.zenkit.clock.alarm.AlarmNotifier
import com.zenkit.clock.domain.time.Alarms

class ClockApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AlarmNotifier.ensureChannel(this)
        rescheduleAlarms()
    }

    /** Re-arms enabled alarms; safe to call repeatedly (same PendingIntent per alarm id). */
    fun rescheduleAlarms() {
        val now = System.currentTimeMillis()
        container.repository.loadAlarms()
            .filter { it.enabled }
            .forEach { alarm ->
                val next = Alarms.nextTriggerMillis(alarm, now) ?: return@forEach
                container.alarmScheduler.schedule(alarm, next)
            }
    }
}
