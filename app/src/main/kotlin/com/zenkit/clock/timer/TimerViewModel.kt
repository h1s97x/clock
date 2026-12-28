package com.zenkit.clock.timer

import androidx.lifecycle.ViewModel
import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.domain.time.Countdown
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.TimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TimerViewModel(
    private val repository: ClockRepository,
    private val timeSource: TimeSource,
) : ViewModel() {
    private val _timers = MutableStateFlow(repository.loadTimers())
    val timers: StateFlow<List<CountdownTimer>> = _timers.asStateFlow()

    private var nextId: Long = (_timers.value.maxOfOrNull { it.id } ?: 0L) + 1L

    fun addTimer(durationMillis: Long, startNow: Boolean = true): Long? {
        val duration = durationMillis.coerceAtLeast(0)
        if (duration <= 0) return null
        val id = nextId++
        val state = if (startNow) {
            Countdown.start(duration, timeSource.nowMillis())
        } else {
            Countdown.reset(duration)
        }
        update(_timers.value + CountdownTimer(id = id, state = state))
        return id
    }

    fun start(id: Long) = mutate(id) { Countdown.start(it.durationMillis, timeSource.nowMillis()) }

    fun pause(id: Long) = mutate(id) { Countdown.pause(it, timeSource.nowMillis()) }

    fun resume(id: Long) = mutate(id) { Countdown.resume(it, timeSource.nowMillis()) }

    fun reset(id: Long) = mutate(id) { Countdown.reset(it.durationMillis) }

    fun restart(id: Long) = mutate(id) { Countdown.start(it.durationMillis, timeSource.nowMillis()) }

    fun remove(id: Long) {
        if (_timers.value.none { it.id == id }) return
        update(_timers.value.filterNot { it.id == id })
    }

    fun tick(nowMillis: Long) {
        var changed = false
        val updated = _timers.value.map { timer ->
            val ticked = Countdown.tick(timer.state, nowMillis)
            if (ticked != timer.state) {
                changed = true
                timer.copy(state = ticked)
            } else {
                timer
            }
        }
        if (changed) update(updated)
    }

    fun remainingOf(timer: CountdownTimer, nowMillis: Long): Long =
        Countdown.remaining(timer.state, nowMillis)

    private fun mutate(id: Long, transform: (CountdownState) -> CountdownState) {
        val current = _timers.value.firstOrNull { it.id == id } ?: return
        val nextState = transform(current.state)
        if (nextState == current.state) return
        update(_timers.value.map { if (it.id == id) it.copy(state = nextState) else it })
    }

    private fun update(timers: List<CountdownTimer>) {
        _timers.value = timers
        repository.saveTimers(timers)
    }
}
