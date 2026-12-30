package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.SchedulePattern
import com.zenkit.clock.domain.time.ScheduleRule
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StateCodecV3Test {
    private fun date(text: String): LocalDate = LocalDate.parse(text)

    @Test
    fun `v3 encodes alternating week alarms with overrides and skipped next occurrence`() {
        val rule = ScheduleRule(
            pattern = SchedulePattern.ALTERNATING_WEEK,
            anchorEpochDay = date("2026-12-28").toEpochDay(),
            weekADays = Alarms.WORKDAYS + DayOfWeek.SATURDAY,
            weekBDays = Alarms.WORKDAYS,
            overrides = mapOf(date("2027-01-02") to false, date("2027-01-09") to true),
        )
        val alarm = Alarm(
            id = 3,
            hour = 8,
            minute = 5,
            label = "大小周|班",
            repeatDays = emptySet(),
            enabled = true,
            skipHolidays = true,
            rule = rule,
            skipNextEpochDay = date("2026-12-31").toEpochDay(),
            ringtone = AlarmRingtone.BELL,
            snoozeEnabled = false,
            snoozeIntervalMinutes = 10,
            snoozeMaxCount = 2,
        )
        val encoded = StateCodec.encodeAlarms(listOf(alarm))
        assertTrue(encoded.startsWith("3|3|8|5|"))
        assertEquals(alarm, StateCodec.decodeAlarms(encoded).single())
    }

    @Test
    fun `v3 round trips cycle shift rules and legacy weekly alarms`() {
        val cycle = Alarm(
            id = 7,
            hour = 6,
            minute = 30,
            label = "做二休二",
            rule = ScheduleRule(
                pattern = SchedulePattern.CYCLE,
                anchorEpochDay = date("2026-12-28").toEpochDay(),
                cycleLengthDays = 4,
                cycleWorkDays = 2,
            ),
        )
        val weekly = Alarm(
            id = 8,
            hour = 7,
            minute = 0,
            label = "工作日",
            repeatDays = Alarms.WORKDAYS,
            skipHolidays = true,
        )
        val decoded = StateCodec.decodeAlarms(StateCodec.encodeAlarms(listOf(cycle, weekly)))
        assertEquals(listOf(cycle, weekly), decoded)
        assertEquals(ScheduleRule(), weekly.rule)
        assertNull(weekly.skipNextEpochDay)
    }

    @Test
    fun `v1 and v2 lines decode with the legacy weekly rule and no skip`() {
        val v1 = StateCodec.decodeAlarms("1|1|6|0|旧版|31|1").single()
        assertEquals(SchedulePattern.WEEKLY, v1.rule.pattern)
        assertEquals(Alarms.WORKDAYS, v1.repeatDays)
        assertNull(v1.skipNextEpochDay)

        val v2 = StateCodec.decodeAlarms("2|2|7|15|中文|127|0|1|bell|off|1|10|2").single()
        assertEquals(SchedulePattern.WEEKLY, v2.rule.pattern)
        assertEquals(AlarmRingtone.BELL, v2.ringtone)
        assertTrue(v2.skipHolidays)
        assertFalse(v2.enabled)
        assertNull(v2.skipNextEpochDay)
    }

    @Test
    fun `v3 with malformed rule or skip text degrades gracefully`() {
        val badRule = StateCodec.decodeAlarms("3|5|6|0|x|31|1|0|morning|default|1|5|3|garbage|abc").single()
        assertEquals(ScheduleRule(), badRule.rule)
        assertEquals(Alarms.WORKDAYS, badRule.repeatDays)
        assertNull(badRule.skipNextEpochDay)

        val badOverride = StateCodec.decodeAlarms(
            "3|6|6|0|x|31|1|0|morning|default|1|5|3|cycle;100;31;31;4;2;bad=1,10=2,11=1|",
        ).single()
        assertEquals(SchedulePattern.CYCLE, badOverride.rule.pattern)
        assertEquals(4, badOverride.rule.cycleLengthDays)
        assertEquals(2, badOverride.rule.cycleWorkDays)
        assertEquals(mapOf(date("1970-01-12") to true), badOverride.rule.overrides)
    }

    @Test
    fun `v3 lines with missing fields are skipped`() {
        val raw = listOf(
            "3|1|6|0|x|0|1",
            "3|2|6|0|x|31|1|0|morning|default|1|5|3",
            "3|3|6|0|x|31|1|0|morning|default|1|5|3|weekly;1774915200000;31;63;4;2;",
        ).joinToString("\n")
        assertEquals(listOf(3L), StateCodec.decodeAlarms(raw).map { it.id })
    }
}
