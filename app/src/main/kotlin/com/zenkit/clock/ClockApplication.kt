package com.zenkit.clock

import android.app.Application
import com.zenkit.clock.alarm.AlarmNotifier
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ChinaHolidays
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.HolidayDataFormat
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
        val saved = container.repository.loadCustomHolidayText()
        ChinaHolidays.setCustomCalendar(saved?.let { HolidayDataFormat.parse(it) })
    }

    /** Re-arms enabled alarms (including holiday rules and upcoming notifications); safe to call repeatedly. */
    fun rescheduleAlarms() {
        val now = System.currentTimeMillis()
        val settings = container.repository.loadSettings()
        container.repository.loadAlarms()
            .filter { it.enabled }
            .forEach { alarm ->
                val next = Alarms.nextTriggerMillis(alarm, now, calendar = ChinaHolidays.calendar) ?: return@forEach
                container.alarmScheduler.schedule(alarm, next)
                val upcomingAt = next - ClockSettings.UPCOMING_NOTIFY_LEAD_MILLIS
                if (settings.upcomingNotifyEnabled && upcomingAt > now) {
                    container.alarmScheduler.scheduleUpcoming(alarm, upcomingAt)
                }
            }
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
