package com.zenkit.clock.data

import android.os.SystemClock
import com.zenkit.clock.domain.time.TimeSource

class AndroidTimeSource : TimeSource {
    override fun nowMillis(): Long = System.currentTimeMillis()

    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
}
