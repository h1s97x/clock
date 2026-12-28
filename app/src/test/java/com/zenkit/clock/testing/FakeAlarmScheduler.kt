package com.zenkit.clock.testing

import com.zenkit.clock.alarm.AlarmScheduler
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.RingAlert

class FakeAlarmScheduler : AlarmScheduler {
    val scheduled = mutableListOf<Pair<Alarm, Long>>()
    val cancelled = mutableListOf<Alarm>()
    val upcomingScheduled = mutableListOf<Pair<Alarm, Long>>()
    val upcomingCancelled = mutableListOf<Alarm>()
    val snoozed = mutableListOf<Pair<RingAlert, Long>>()
    val snoozeCancelled = mutableListOf<Long>()

    override fun schedule(alarm: Alarm, triggerAtMillis: Long) {
        scheduled += alarm to triggerAtMillis
    }

    override fun cancel(alarm: Alarm) {
        cancelled += alarm
    }

    override fun scheduleUpcoming(alarm: Alarm, triggerAtMillis: Long) {
        upcomingScheduled += alarm to triggerAtMillis
    }

    override fun cancelUpcoming(alarm: Alarm) {
        upcomingCancelled += alarm
    }

    override fun scheduleSnooze(alert: RingAlert, triggerAtMillis: Long) {
        snoozed += alert to triggerAtMillis
    }

    override fun cancelSnooze(alarmId: Long) {
        snoozeCancelled += alarmId
    }
}
