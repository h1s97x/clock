package com.zenkit.clock.timer

/** Platform boundary for background timer completion alerts; implemented with AlarmManager. */
interface TimerScheduler {
    fun schedule(timerId: Long, triggerAtMillis: Long, label: String)
    fun cancel(timerId: Long)
}
