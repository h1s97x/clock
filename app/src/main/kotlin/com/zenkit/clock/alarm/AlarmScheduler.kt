package com.zenkit.clock.alarm

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.RingAlert

/** Platform boundary for scheduling alarms; implemented with AlarmManager on Android. */
interface AlarmScheduler {
    fun schedule(alarm: Alarm, triggerAtMillis: Long)
    fun cancel(alarm: Alarm)

    /** Heads-up notification 15 minutes before the alarm rings. */
    fun scheduleUpcoming(alarm: Alarm, triggerAtMillis: Long) {}
    fun cancelUpcoming(alarm: Alarm) {}

    /** Re-rings a snoozed alarm with a self-contained [RingAlert] snapshot. */
    fun scheduleSnooze(alert: RingAlert, triggerAtMillis: Long) {}
    fun cancelSnooze(alarmId: Long) {}
}
