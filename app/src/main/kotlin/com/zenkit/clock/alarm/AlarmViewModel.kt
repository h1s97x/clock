package com.zenkit.clock.alarm

import androidx.lifecycle.ViewModel
import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ChinaHolidays
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.HolidayCalendar
import com.zenkit.clock.domain.time.TimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId

class AlarmViewModel(
    private val repository: ClockRepository,
    private val timeSource: TimeSource,
    private val scheduler: AlarmScheduler,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val calendar: HolidayCalendar = ChinaHolidays.calendar,
) : ViewModel() {
    private val _alarms = MutableStateFlow(repository.loadAlarms())
    val alarms: StateFlow<List<Alarm>> = _alarms.asStateFlow()

    private val _settings = MutableStateFlow(repository.loadSettings())
    val settings: StateFlow<ClockSettings> = _settings.asStateFlow()

    private var nextId: Long = (_alarms.value.maxOfOrNull { it.id } ?: 0L) + 1L

    /** Inserts a new alarm when id == 0, otherwise updates the existing one, then (re)schedules it. */
    fun saveAlarm(alarm: Alarm): Alarm {
        val normalized = Alarms.normalize(alarm)
        val isNew = normalized.id == 0L
        val saved = if (isNew) normalized.copy(id = nextId++) else normalized
        val updated = if (isNew) {
            _alarms.value + saved
        } else {
            _alarms.value.map { if (it.id == saved.id) saved else it }
        }
        update(updated)
        applySchedule(saved)
        return saved
    }

    fun toggle(alarm: Alarm, enabled: Boolean) {
        val updated = alarm.copy(enabled = enabled)
        if (_alarms.value.none { it.id == updated.id }) return
        update(_alarms.value.map { if (it.id == updated.id) updated else it })
        if (!enabled) scheduler.cancelSnooze(updated.id)
        applySchedule(updated)
    }

    fun delete(alarm: Alarm) {
        scheduler.cancel(alarm)
        scheduler.cancelSnooze(alarm.id)
        if (_alarms.value.none { it.id == alarm.id }) return
        update(_alarms.value.filterNot { it.id == alarm.id })
    }

    fun updateSettings(next: ClockSettings) {
        if (next == _settings.value) return
        _settings.value = next
        repository.saveSettings(next)
        // Default ringtone and upcoming-notification switches affect every enabled alarm.
        _alarms.value.forEach { applySchedule(it) }
    }

    /** Defaults for a brand new alarm (follows the settings default ringtone). */
    fun newAlarmTemplate(): Alarm = Alarm(
        hour = 7,
        minute = 0,
        ringtone = com.zenkit.clock.domain.time.AlarmRingtone.DEFAULT,
        enabled = true,
    )

    fun nextTriggerOf(alarm: Alarm, nowMillis: Long = timeSource.nowMillis()): Long? =
        Alarms.nextTriggerMillis(alarm, nowMillis, zoneId, calendar)

    /** Next trigger among all enabled alarms, or null when no alarm is active. */
    fun nextTriggerAmongEnabled(nowMillis: Long = timeSource.nowMillis()): Long? =
        _alarms.value.filter { it.enabled }
            .mapNotNull { nextTriggerOf(it, nowMillis) }
            .minOrNull()

    private fun applySchedule(alarm: Alarm) {
        if (!alarm.enabled) {
            scheduler.cancel(alarm)
            scheduler.cancelUpcoming(alarm)
            return
        }
        val now = timeSource.nowMillis()
        val next = Alarms.nextTriggerMillis(alarm, now, zoneId, calendar)
        if (next == null) {
            scheduler.cancel(alarm)
            return
        }
        scheduler.schedule(alarm, next)
        val upcomingAt = next - ClockSettings.UPCOMING_NOTIFY_LEAD_MILLIS
        if (_settings.value.upcomingNotifyEnabled && upcomingAt > now) {
            scheduler.scheduleUpcoming(alarm, upcomingAt)
        } else {
            scheduler.cancelUpcoming(alarm)
        }
    }

    private fun update(alarms: List<Alarm>) {
        _alarms.value = alarms
        repository.saveAlarms(alarms)
    }
}
