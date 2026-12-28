package com.zenkit.clock.alarm

import com.zenkit.clock.domain.time.Alarm

/** Platform boundary for scheduling alarms; implemented with AlarmManager on Android. */
interface AlarmScheduler {
    fun schedule(alarm: Alarm, triggerAtMillis: Long)
    fun cancel(alarm: Alarm)
}
