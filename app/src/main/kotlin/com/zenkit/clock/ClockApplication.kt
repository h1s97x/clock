package com.zenkit.clock

import android.app.Application
import com.zenkit.clock.alarm.AlarmNotifier
import com.zenkit.clock.alarm.AlarmPlanner
import com.zenkit.clock.domain.time.ChinaHolidays
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.Stopwatch
import com.zenkit.clock.timer.TimerNotifier

class ClockApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AlarmNotifier.ensureChannels(this)
        TimerNotifier.ensureChannel(this)
        applyStoredHolidayData()
        rescheduleAlarms()
        rescheduleTimers()
    }

    /** Restores imported holiday data before any alarm scheduling happens. */
    private fun applyStoredHolidayData() {
        ChinaHolidays.setCustomCalendar(container.repository.loadCustomHolidayCalendar())
    }

    /** Re-arms enabled alarms and clears stale ones (including holiday rules and upcoming reminders); safe to repeat. */
    fun rescheduleAlarms() {
        val now = System.currentTimeMillis()
        val settings = container.repository.loadSettings()
        AlarmPlanner.rescheduleAll(
            scheduler = container.alarmScheduler,
            alarms = container.repository.loadAlarms(),
            settings = settings,
            nowMillis = now,
            calendar = ChinaHolidays.calendar,
        )
    }

    /** Pauses a stopwatch that was running when the device rebooted (elapsedRealtime was reset). */
    fun recoverStopwatchAfterReboot() {
        val repository = container.repository
        val stored = repository.loadStopwatch()
        val recovered = Stopwatch.pausedAfterReboot(stored)
        if (recovered != stored) repository.saveStopwatch(recovered)
    }

    /** Re-arms running countdowns after boot or time changes. */
    fun rescheduleTimers() {
        container.repository.loadTimers().forEach { timer ->
            val state = timer.state
            if (state.status == CountdownState.Status.RUNNING && state.endAtMillis != null) {
                container.timerScheduler.schedule(timer.id, state.endAtMillis, timer.label)
            }
        }
    }
}
