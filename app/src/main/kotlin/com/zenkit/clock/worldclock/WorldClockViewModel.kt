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

    private val _baseZoneId = MutableStateFlow(repository.loadWorldBaseZoneId())

    /** User-picked base zone for the dial and relative offsets; null means follow the system zone. */
    val baseZoneId: StateFlow<String?> = _baseZoneId.asStateFlow()

    /** Reloads cities and base zone after a bulk data replacement such as backup restore. */
    fun reloadFromRepository() {
        _zoneIds.value = repository.loadWorldZoneIds()
        _baseZoneId.value = repository.loadWorldBaseZoneId()
    }

    /** Sets (or clears, with null/blank) the base zone; returns false for unknown IANA zone ids. */
    fun setBaseZoneId(zoneId: String?): Boolean {
        val normalized = zoneId?.trim()?.takeIf { it.isNotEmpty() }
        val canonical = normalized?.let { runCatching { ZoneId.of(it).id }.getOrNull() ?: return false }
        _baseZoneId.value = canonical
        repository.saveWorldBaseZoneId(canonical)
        return true
    }

    fun addCity(zoneId: String) {
        val canonical = canonicalZoneId(zoneId) ?: return
        if (canonical in _zoneIds.value) return
        update(_zoneIds.value + canonical)
    }

    fun removeCity(zoneId: String) {
        val normalized = zoneId.trim()
        val target = canonicalZoneId(normalized)?.takeIf { it in _zoneIds.value } ?: normalized
        if (target !in _zoneIds.value) return
        update(_zoneIds.value - target)
    }

    private fun canonicalZoneId(zoneId: String): String? {
        val trimmed = zoneId.trim()
        if (trimmed.isEmpty()) return null
        return runCatching { ZoneId.of(trimmed).id }.getOrNull()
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
        val current = _zoneIds.value
        val normalized = zoneId.trim()
        val targetId = canonicalZoneId(normalized)?.takeIf { it in current } ?: normalized
        val index = current.indexOf(targetId)
        if (index < 0) return false
        // Widen before adding so extreme deltas cannot overflow into the opposite direction.
        val target = (index.toLong() + delta).coerceIn(0L, current.lastIndex.toLong()).toInt()
        return moveCity(index, target)
    }

    private fun update(newValue: List<String>) {
        _zoneIds.value = newValue
        repository.saveWorldZoneIds(newValue)
    }
}
