package com.zenkit.clock.alarm

import androidx.lifecycle.ViewModel
import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.Alarms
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
) : ViewModel() {
    private val _alarms = MutableStateFlow(repository.loadAlarms())
    val alarms: StateFlow<List<Alarm>> = _alarms.asStateFlow()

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
        applySchedule(updated)
    }

    fun delete(alarm: Alarm) {
        scheduler.cancel(alarm)
        if (_alarms.value.none { it.id == alarm.id }) return
        update(_alarms.value.filterNot { it.id == alarm.id })
    }

    fun nextTriggerOf(alarm: Alarm, nowMillis: Long = timeSource.nowMillis()): Long? =
        Alarms.nextTriggerMillis(alarm, nowMillis, zoneId)

    private fun applySchedule(alarm: Alarm) {
        if (!alarm.enabled) {
            scheduler.cancel(alarm)
            return
        }
        val next = Alarms.nextTriggerMillis(alarm, timeSource.nowMillis(), zoneId)
        if (next != null) scheduler.schedule(alarm, next) else scheduler.cancel(alarm)
    }

    private fun update(alarms: List<Alarm>) {
        _alarms.value = alarms
        repository.saveAlarms(alarms)
    }
}
