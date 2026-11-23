package com.zenkit.clock.domain.time

/**
 * Injectable time source. Keeps pure domain logic independent from Android.
 */
interface TimeSource {
    fun nowMillis(): Long

    fun elapsedRealtimeMillis(): Long
}
