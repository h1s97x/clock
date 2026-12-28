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

    private fun update(newValue: List<String>) {
        _zoneIds.value = newValue
        repository.saveWorldZoneIds(newValue)
    }
}
