package com.zenkit.clock.timer

import androidx.lifecycle.ViewModel
import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.domain.time.Countdown
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.StoredIds
import com.zenkit.clock.domain.time.TimeSource
import com.zenkit.clock.domain.time.TimerPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TimerViewModel(
    private val repository: ClockRepository,
    private val timeSource: TimeSource,
    private val scheduler: TimerScheduler = NoOpTimerScheduler,
) : ViewModel() {
    private val _timers = MutableStateFlow(repository.loadTimers())
    val timers: StateFlow<List<CountdownTimer>> = _timers.asStateFlow()

    private val _presets = MutableStateFlow(repository.loadPresets())
    val presets: StateFlow<List<TimerPreset>> = _presets.asStateFlow()

    fun addTimer(durationMillis: Long, startNow: Boolean = true, label: String = ""): Long? {
        val duration = durationMillis.coerceAtLeast(0)
        if (duration <= 0) return null
        val id = StoredIds.nextAvailable(_timers.value.map { it.id })
        val state = if (startNow) {
            Countdown.start(duration, timeSource.nowMillis())
        } else {
            Countdown.reset(duration)
        }
        update(_timers.value + CountdownTimer(id = id, label = label.trim(), state = state))
        return id
    }

    fun start(id: Long) = mutate(id) { Countdown.start(it.durationMillis, timeSource.nowMillis()) }

    fun pause(id: Long) = mutate(id) { Countdown.pause(it, timeSource.nowMillis()) }

    fun resume(id: Long) = mutate(id) { Countdown.resume(it, timeSource.nowMillis()) }

    fun reset(id: Long) = mutate(id) { Countdown.reset(it.durationMillis) }

    fun restart(id: Long) = mutate(id) { Countdown.start(it.durationMillis, timeSource.nowMillis()) }

    fun remove(id: Long) {
        if (_timers.value.none { it.id == id }) return
        scheduler.cancel(id)
        update(_timers.value.filterNot { it.id == id })
    }

    /**
     * Reloads stored timers after background components changed them (e.g. the fire receiver
     * marked an elapsed timer as finished) so the screen leaves stale running states behind.
     */
    fun reloadFromRepository() {
        val stored = repository.loadTimers()
        if (stored != _timers.value) _timers.value = stored
    }

    /** Reloads timers and presets after a bulk data replacement such as backup restore. */
    fun reloadAllFromRepository() {
        reloadFromRepository()
        val storedPresets = repository.loadPresets()
        if (storedPresets != _presets.value) _presets.value = storedPresets
    }

    /**
     * Advances running timers to [nowMillis] and returns the ids that just transitioned from
     * RUNNING to FINISHED during this call, so the visible screen can play its in-app alert once.
     * States restored by [reloadFromRepository] never show up here: background finishes were
     * already announced by the timer receiver's notification.
     */
    fun tick(nowMillis: Long): List<Long> {
        var changed = false
        val finished = mutableListOf<Long>()
        val updated = _timers.value.map { timer ->
            val ticked = Countdown.tick(timer.state, nowMillis)
            if (ticked != timer.state) {
                changed = true
                if (timer.state.status == CountdownState.Status.RUNNING &&
                    ticked.status == CountdownState.Status.FINISHED
                ) {
                    finished += timer.id
                }
                timer.copy(state = ticked)
            } else {
                timer
            }
        }
        if (changed) update(updated)
        return finished
    }

    fun remainingOf(timer: CountdownTimer, nowMillis: Long): Long =
        Countdown.remaining(timer.state, nowMillis)

    // ---- Presets ----

    fun startPreset(preset: TimerPreset): Long? =
        addTimer(preset.durationMillis, startNow = true, label = preset.name)

    /** Creates a preset when id == 0, otherwise updates the existing one. Returns null for invalid input. */
    fun savePreset(name: String, durationMillis: Long, id: Long = 0L): TimerPreset? {
        val trimmed = name.trim()
        val duration = durationMillis.coerceAtLeast(0)
        if (trimmed.isEmpty() || duration <= 0) return null
        val saved = if (id == 0L) {
            TimerPreset(
                id = StoredIds.nextAvailable(_presets.value.map { it.id }),
                name = trimmed,
                durationMillis = duration,
            )
        } else {
            if (_presets.value.none { it.id == id }) return null
            TimerPreset(id = id, name = trimmed, durationMillis = duration)
        }
        val updated = if (id == 0L) {
            _presets.value + saved
        } else {
            _presets.value.map { if (it.id == id) saved else it }
        }
        _presets.value = updated
        repository.savePresets(updated)
        return saved
    }

    fun deletePreset(id: Long) {
        if (_presets.value.none { it.id == id }) return
        val updated = _presets.value.filterNot { it.id == id }
        _presets.value = updated
        repository.savePresets(updated)
    }

    private fun mutate(id: Long, transform: (CountdownState) -> CountdownState) {
        val current = _timers.value.firstOrNull { it.id == id } ?: return
        val nextState = transform(current.state)
        if (nextState == current.state) return
        update(_timers.value.map { if (it.id == id) it.copy(state = nextState) else it })
    }

    private fun update(timers: List<CountdownTimer>) {
        _timers.value = timers
        repository.saveTimers(timers)
        syncSchedules(timers)
    }

    /** Keeps AlarmManager in sync: running timers are armed at their end time, everything else cancelled. */
    private fun syncSchedules(timers: List<CountdownTimer>) {
        timers.forEach { timer ->
            val state = timer.state
            if (state.status == CountdownState.Status.RUNNING && state.endAtMillis != null) {
                scheduler.schedule(timer.id, state.endAtMillis, timer.label)
            } else {
                scheduler.cancel(timer.id)
            }
        }
    }

    private object NoOpTimerScheduler : TimerScheduler {
        override fun schedule(timerId: Long, triggerAtMillis: Long, label: String) = Unit
        override fun cancel(timerId: Long) = Unit
    }
}
