package com.zenkit.clock.worldclock

import androidx.lifecycle.ViewModel
import com.zenkit.clock.data.ClockRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId

class WorldClockViewModel(
    private val repository: ClockRepository,
) : ViewModel() {
    private val _zoneIds = MutableStateFlow(repository.loadWorldZoneIds())
    val zoneIds: StateFlow<List<String>> = _zoneIds.asStateFlow()

    fun addCity(zoneId: String) {
        if (zoneId in _zoneIds.value) return
        if (runCatching { ZoneId.of(zoneId) }.isFailure) return
        update(_zoneIds.value + zoneId)
    }

    fun removeCity(zoneId: String) {
        if (zoneId !in _zoneIds.value) return
        update(_zoneIds.value - zoneId)
    }

    /** Moves the city at [fromIndex] to [toIndex] (clamped to the list bounds); returns false for no-ops. */
    fun moveCity(fromIndex: Int, toIndex: Int): Boolean {
        val current = _zoneIds.value
        if (fromIndex !in current.indices) return false
        val target = toIndex.coerceIn(0, current.lastIndex)
        if (target == fromIndex) return false
        val reordered = current.toMutableList().apply {
            add(target, removeAt(fromIndex))
        }
        update(reordered)
        return true
    }

    /** Shifts the city at [zoneId] by [delta] slots (e.g. -1 = up, +1 = down). */
    fun moveCityBy(zoneId: String, delta: Int): Boolean {
        val index = _zoneIds.value.indexOf(zoneId)
        if (index < 0) return false
        return moveCity(index, index + delta)
    }

    private fun update(newValue: List<String>) {
        _zoneIds.value = newValue
        repository.saveWorldZoneIds(newValue)
    }
}
