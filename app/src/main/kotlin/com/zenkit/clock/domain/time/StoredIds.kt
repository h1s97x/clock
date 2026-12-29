package com.zenkit.clock.domain.time

/**
 * Allocates positive ids for persisted alarm / timer / preset lists.
 * Falls back to the smallest unused positive id instead of letting `max + 1` overflow when
 * corrupted stored data already contains [Long.MAX_VALUE].
 */
object StoredIds {
    fun nextAvailable(ids: Collection<Long>): Long {
        val used = ids.toHashSet()
        val max = used.maxOrNull() ?: 0L
        if (max in 0L until Long.MAX_VALUE) return max + 1L
        var candidate = 1L
        while (candidate in used) candidate++
        return candidate
    }
}
