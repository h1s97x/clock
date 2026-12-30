package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.SchedulePattern
import com.zenkit.clock.domain.time.ScheduleRule
import com.zenkit.clock.domain.time.VibrateMode
import com.zenkit.clock.domain.time.WakeMissionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StateCodecV4Test {
    @Test
    fun `v4 alarms round trip the wake mission field`() {
        val alarm = Alarm(
            id = 7,
            hour = 6,
            minute = 30,
            label = "晨跑",
            repeatDays = Alarms.WORKDAYS,
            enabled = true,
            skipHolidays = true,
            ringtone = AlarmRingtone.BELL,
            vibrate = VibrateMode.STRONG,
            snoozeEnabled = true,
            snoozeIntervalMinutes = 10,
            snoozeMaxCount = 5,
            rule = ScheduleRule(
                pattern = SchedulePattern.CYCLE,
                anchorEpochDay = 20_000L,
                cycleLengthDays = 4,
                cycleWorkDays = 2,
            ),
            skipNextEpochDay = 20_010L,
            wakeMission = WakeMissionType.MATH_HARD,
        )
        val encoded = StateCodec.encodeAlarms(listOf(alarm))
        assertTrue(encoded.startsWith("5|"))
        assertTrue(encoded.endsWith("|math_hard|"))
        assertNull(alarm.customRingtoneId)
        assertNull(StateCodec.decodeAlarms(encoded).single().customRingtoneId)
        assertEquals(listOf(alarm), StateCodec.decodeAlarms(encoded))
    }

    @Test
    fun `v3 alarms without wake mission decode to none`() {
        val rule = ScheduleRule(pattern = SchedulePattern.WEEKLY).normalized().encode()
        val raw = "3|3|7|0|旧闹钟|0|1|0|morning|default|1|5|3|$rule|"
        val alarm = StateCodec.decodeAlarms(raw).single()
        assertEquals(3L, alarm.id)
        assertEquals(WakeMissionType.NONE, alarm.wakeMission)
        assertEquals(SchedulePattern.WEEKLY, alarm.rule.pattern)
    }

    @Test
    fun `v4 unknown wake mission falls back to none and short lines are skipped`() {
        val rule = ScheduleRule().normalized().encode()
        val unknown = StateCodec.decodeAlarms("4|1|7|0|x|0|1|0|morning|default|1|5|3|$rule||weird").single()
        assertEquals(WakeMissionType.NONE, unknown.wakeMission)

        val missing = StateCodec.decodeAlarms("4|2|7|0|x|0|1").singleOrNull()
        assertEquals(null, missing)
    }
}
