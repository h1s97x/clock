package com.zenkit.clock.stopwatch

import androidx.lifecycle.ViewModel
import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.domain.time.Stopwatch
import com.zenkit.clock.domain.time.StopwatchState
import com.zenkit.clock.domain.time.TimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class StopwatchViewModel(
    private val repository: ClockRepository,
    private val timeSource: TimeSource,
) : ViewModel() {
    private val _state = MutableStateFlow(repository.loadStopwatch())
    val state: StateFlow<StopwatchState> = _state.asStateFlow()

    fun toggleStartPause() {
        val current = _state.value
        val now = timeSource.elapsedRealtimeMillis()
        val next = when (current.status) {
            StopwatchState.Status.IDLE -> Stopwatch.start(current, now)
            StopwatchState.Status.RUNNING -> Stopwatch.pause(current, now)
            StopwatchState.Status.PAUSED -> Stopwatch.resume(current, now)
        }
        set(next)
    }

    fun lap() {
        val next = Stopwatch.lap(_state.value, timeSource.elapsedRealtimeMillis())
        if (next != _state.value) set(next)
    }

    fun reset() {
        set(Stopwatch.reset())
    }

    private fun set(next: StopwatchState) {
        _state.value = next
        repository.saveStopwatch(next)
    }
}
