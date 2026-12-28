package com.zenkit.clock.testing

import com.zenkit.clock.domain.time.TimeSource

class FakeTimeSource(
    var nowMillis: Long = 0L,
    var elapsedRealtimeMillis: Long = 0L,
) : TimeSource {
    override fun nowMillis(): Long = nowMillis

    override fun elapsedRealtimeMillis(): Long = elapsedRealtimeMillis

    fun advanceWall(millis: Long) {
        nowMillis += millis
    }

    fun advanceElapsed(millis: Long) {
        elapsedRealtimeMillis += millis
    }
}
