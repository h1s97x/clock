package com.zenkit.clock.testing

import com.zenkit.clock.alarm.AlarmScheduler
import com.zenkit.clock.domain.time.Alarm

class FakeAlarmScheduler : AlarmScheduler {
    val scheduled = mutableListOf<Pair<Alarm, Long>>()
    val cancelled = mutableListOf<Alarm>()

    override fun schedule(alarm: Alarm, triggerAtMillis: Long) {
        scheduled += alarm to triggerAtMillis
    }

    override fun cancel(alarm: Alarm) {
        cancelled += alarm
    }
}
