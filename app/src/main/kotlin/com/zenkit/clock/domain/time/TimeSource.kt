package com.zenkit.clock.domain.time

/**
 * Injectable time source. Keeps pure domain logic independent from Android.
 */
fun interface TimeSource {
    fun nowMillis(): Long

    fun elapsedRealtimeMillis(): Long
}
