package com.zenkit.clock.domain.time

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleRuleTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun date(text: String): LocalDate = LocalDate.parse(text)

    private fun millis(text: String): Long = Instant.parse(text).toEpochMilli()

    private val bigWeek = Alarms.WORKDAYS + DayOfWeek.SATURDAY

    private fun alternatingRule(bigFirst: Boolean = true, anchor: LocalDate = date("2026-12-28")) = ScheduleRule(
        pattern = SchedulePattern.ALTERNATING_WEEK,
        anchorEpochDay = anchor.toEpochDay(),
        weekADays = if (bigFirst) bigWeek else Alarms.WORKDAYS,
        weekBDays = if (bigFirst) Alarms.WORKDAYS else bigWeek,
    )

    private fun cycleRule(anchor: LocalDate, length: Int, work: Int) = ScheduleRule(
        pattern = SchedulePattern.CYCLE,
        anchorEpochDay = anchor.toEpochDay(),
        cycleLengthDays = length,
        cycleWorkDays = work,
    )

    @Test
    fun `alternating big week rings monday to saturday and alternates across the year boundary`() {
        val rule = alternatingRule(bigFirst = true, anchor = date("2026-12-28"))
        // Big week: Mon 12/28 to Sat 1/2 ring, Sun 1/3 rests.
        assertTrue(rule.matchesDate(date("2026-12-28")))
        assertTrue(rule.matchesDate(date("2027-01-01")))
        assertTrue(rule.matchesDate(date("2027-01-02")))
        assertFalse(rule.matchesDate(date("2027-01-03")))
        // Small week: Mon 1/4 to Fri 1/8, Saturday 1/9 rests.
        assertTrue(rule.matchesDate(date("2027-01-04")))
        assertTrue(rule.matchesDate(date("2027-01-08")))
        assertFalse(rule.matchesDate(date("2027-01-09")))
        // Back to big week: Saturday 1/16 rings.
        assertTrue(rule.matchesDate(date("2027-01-16")))
    }

    @Test
    fun `alternating small first swaps the masks and dates before the anchor use the previous week`() {
        val rule = alternatingRule(bigFirst = false, anchor = date("2026-12-28"))
        assertFalse(rule.matchesDate(date("2027-01-02")))
        assertTrue(rule.matchesDate(date("2027-01-09")))
        // Week -1 relative to the anchor is week B (big week when bigFirst is false).
        assertTrue(rule.matchesDate(date("2026-12-26")))
        // Week -2 is week A again.
        assertFalse(rule.matchesDate(date("2026-12-19")))
    }

    @Test
    fun `alternating week normalizes its anchor to the monday of the anchor week and picks week masks`() {
        val rule = alternatingRule(anchor = date("2027-01-06"))
        assertEquals(date("2027-01-04").toEpochDay(), rule.anchorMondayEpochDay)
        assertEquals(date("2027-01-04").toEpochDay(), rule.normalized().anchorEpochDay)
        assertEquals(bigWeek, rule.daysForWeek(date("2027-01-08")))
        assertEquals(Alarms.WORKDAYS, rule.daysForWeek(date("2027-01-11")))
    }

    @Test
    fun `empty alternating masks fall back to default masks when normalized`() {
        val rule = ScheduleRule(
            pattern = SchedulePattern.ALTERNATING_WEEK,
            weekADays = emptySet(),
            weekBDays = emptySet(),
        ).normalized()
        assertEquals(Alarms.WORKDAYS, rule.weekADays)
        assertEquals(Alarms.WORKDAYS + DayOfWeek.SATURDAY, rule.weekBDays)
    }

    @Test
    fun `cycle rule rotates work and rest days including dates before the anchor`() {
        val rule = cycleRule(anchor = date("2026-12-28"), length = 4, work = 2)
        assertEquals(0, rule.cycleOffset(date("2026-12-28")))
        assertTrue(rule.matchesDate(date("2026-12-28")))
        assertTrue(rule.matchesDate(date("2026-12-29")))
        assertFalse(rule.matchesDate(date("2026-12-30")))
        assertFalse(rule.matchesDate(date("2026-12-31")))
        assertTrue(rule.matchesDate(date("2027-01-01")))
        assertTrue(rule.matchesDate(date("2027-01-02")))
        assertFalse(rule.matchesDate(date("2027-01-03")))
        // Days before the anchor wrap within the same cycle.
        assertEquals(3, rule.cycleOffset(date("2026-12-27")))
        assertFalse(rule.matchesDate(date("2026-12-27")))
        assertEquals(1, rule.cycleOffset(date("2026-12-25")))
        assertTrue(rule.matchesDate(date("2026-12-25")))
    }

    @Test
    fun `cycle rule supports three-on-one-off and normalizes out of range parameters`() {
        val rule = cycleRule(anchor = date("2026-12-28"), length = 4, work = 3)
        assertTrue(rule.matchesDate(date("2026-12-28")))
        assertTrue(rule.matchesDate(date("2026-12-30")))
        assertFalse(rule.matchesDate(date("2026-12-31")))
        assertTrue(rule.matchesDate(date("2027-01-01")))

        val clamped = ScheduleRule(
            pattern = SchedulePattern.CYCLE,
            cycleLengthDays = 99,
            cycleWorkDays = 0,
        ).normalized()
        assertEquals(ScheduleRule.MAX_CYCLE_DAYS, clamped.cycleLengthDays)
        assertEquals(1, clamped.cycleWorkDays)

        val low = ScheduleRule(
            pattern = SchedulePattern.CYCLE,
            cycleLengthDays = 1,
            cycleWorkDays = 5,
        ).normalized()
        assertEquals(ScheduleRule.MIN_CYCLE_DAYS, low.cycleLengthDays)
        assertEquals(ScheduleRule.MIN_CYCLE_DAYS, low.cycleWorkDays)
        assertEquals(false, ScheduleRule(pattern = SchedulePattern.WEEKLY).matchesDate(date("2026-12-28")))
    }

    @Test
    fun `overrides beat the pattern and one-off skip beats overrides`() {
        val monday = date("2026-12-28")
        val wednesday = date("2026-12-30")
        val rule = ScheduleRule().withOverride(monday, false).withOverride(wednesday, true)
        val alarm = Alarm(hour = 7, minute = 0, repeatDays = setOf(DayOfWeek.MONDAY), rule = rule)
        assertFalse(Alarms.ringsOnDate(alarm, monday))
        assertTrue(Alarms.ringsOnDate(alarm, wednesday))

        val skipped = alarm.copy(skipNextEpochDay = wednesday.toEpochDay())
        assertFalse(Alarms.ringsOnDate(skipped, wednesday))
        assertFalse(Alarms.ringsOnDate(alarm.copy(skipNextEpochDay = monday.toEpochDay()), monday))

        val cleared = rule.withoutOverride(wednesday)
        assertFalse(cleared.overrides.containsKey(wednesday))
        assertTrue(cleared.overrides.containsKey(monday))
    }

    @Test
    fun `shift rules respect holidays and makeup workdays when holiday skipping is enabled`() {
        val holiday = date("2026-12-29")
        val restDay = date("2026-12-30")
        val makeup = date("2027-01-03")
        val calendar = HolidayCalendar(
            offDays = setOf(holiday, restDay),
            makeupWorkdays = setOf(makeup),
        )
        val cycle = cycleRule(anchor = date("2026-12-28"), length = 4, work = 2)
        val alarm = Alarm(hour = 7, minute = 0, skipHolidays = true, rule = cycle)
        // 12/29 is a scheduled work day but a statutory holiday.
        assertFalse(Alarms.ringsOnDate(alarm, holiday, calendar))
        // 12/30 is a rest day inside the cycle.
        assertFalse(Alarms.ringsOnDate(alarm, restDay, calendar))
        // 1/3 falls on the next cycle's rest day but is an adjusted makeup workday.
        assertTrue(Alarms.ringsOnDate(alarm, makeup, calendar))
        // 12/28 stays a normal ring day.
        assertTrue(Alarms.ringsOnDate(alarm, date("2026-12-28"), calendar))

        val withoutHoliday = alarm.copy(skipHolidays = false)
        assertTrue(Alarms.ringsOnDate(withoutHoliday, holiday, calendar))
        assertFalse(Alarms.ringsOnDate(withoutHoliday, makeup, calendar))

        val alternating = Alarm(hour = 7, minute = 0, skipHolidays = true, rule = alternatingRule())
        assertFalse(Alarms.ringsOnDate(alternating, holiday, calendar))
        assertTrue(Alarms.ringsOnDate(alternating, makeup, calendar))
    }

    @Test
    fun `upcoming triggers lists the next occurrences in order and caps one-shot alarms`() {
        // Monday 2026-12-28 06:00 Shanghai, before the 07:00 alarm.
        val now = millis("2026-12-27T22:00:00Z")
        val alarm = Alarm(hour = 7, minute = 0, enabled = true, rule = alternatingRule())
        val triggers = Alarms.upcomingTriggers(alarm, now, limit = 3, zoneId = zone)
        assertEquals(3, triggers.size)
        val dates = triggers.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        assertEquals(listOf(date("2026-12-28"), date("2026-12-29"), date("2026-12-30")), dates)
        assertEquals(triggers.sorted(), triggers)

        val once = Alarm(hour = 7, minute = 0, enabled = true)
        assertEquals(1, Alarms.upcomingTriggers(once, now, limit = 3, zoneId = zone).size)
        assertTrue(Alarms.upcomingTriggers(once.copy(enabled = false), now, limit = 3, zoneId = zone).isEmpty())
        assertTrue(Alarms.upcomingTriggers(alarm, now, limit = 0, zoneId = zone).isEmpty())
    }

    @Test
    fun `upcoming triggers skips holidays and the skipped next occurrence`() {
        // Friday 2026-12-25 06:00 Shanghai; workday alarm rings Fri 12/25 itself is in the past at 07:00? no it's upcoming.
        val now = millis("2026-12-24T22:00:00Z")
        val holiday = date("2026-12-25")
        val calendar = HolidayCalendar(offDays = setOf(holiday), makeupWorkdays = emptySet())
        val alarm = Alarm(hour = 7, minute = 0, repeatDays = Alarms.WORKDAYS, skipHolidays = true)
        val next = Alarms.nextTriggerMillis(alarm, now, zone, calendar)
        assertEquals(date("2026-12-28"), Instant.ofEpochMilli(next!!).atZone(zone).toLocalDate())

        val skipped = alarm.copy(skipHolidays = false, skipNextEpochDay = date("2026-12-25").toEpochDay())
        val afterSkip = Alarms.nextTriggerMillis(skipped, now, zone, calendar)
        assertEquals(date("2026-12-28"), Instant.ofEpochMilli(afterSkip!!).atZone(zone).toLocalDate())
    }

    @Test
    fun `after fired clears the skipped date and only disables one-shot alarms`() {
        val skippedDay = date("2026-12-28").toEpochDay()
        val repeating = Alarm(
            hour = 7,
            minute = 0,
            enabled = true,
            rule = alternatingRule(),
            skipNextEpochDay = skippedDay,
        )
        val afterRepeating = Alarms.afterFired(repeating)
        assertTrue(afterRepeating.enabled)
        assertNull(afterRepeating.skipNextEpochDay)

        val once = Alarm(hour = 7, minute = 0, enabled = true, skipNextEpochDay = skippedDay)
        val afterOnce = Alarms.afterFired(once)
        assertFalse(afterOnce.enabled)
        assertNull(afterOnce.skipNextEpochDay)

        assertTrue(Alarms.isRepeating(repeating))
        assertTrue(Alarms.isRepeating(Alarm(hour = 7, minute = 0, rule = cycleRule(date("2026-12-28"), 4, 2))))
        assertFalse(Alarms.isRepeating(once))
        assertTrue(Alarms.isRepeating(Alarm(hour = 7, minute = 0, repeatDays = Alarms.WORKDAYS)))
    }

    @Test
    fun `schedule rule encode decode round trips and rejects malformed payloads`() {
        val rule = ScheduleRule(
            pattern = SchedulePattern.CYCLE,
            anchorEpochDay = date("2026-12-28").toEpochDay(),
            cycleLengthDays = 4,
            cycleWorkDays = 2,
            overrides = mapOf(date("2027-01-01") to false, date("2027-01-02") to true),
        )
        assertEquals(rule, ScheduleRule.decode(rule.encode()))

        val alternating = alternatingRule(bigFirst = false, anchor = date("2027-01-06"))
        val decoded = ScheduleRule.decode(alternating.encode())
        assertEquals(SchedulePattern.ALTERNATING_WEEK, decoded.pattern)
        assertEquals(alternating.anchorMondayEpochDay, decoded.anchorEpochDay)
        assertEquals(alternating.weekADays, decoded.weekADays)
        assertEquals(alternating.weekBDays, decoded.weekBDays)

        assertEquals(ScheduleRule(), ScheduleRule.decode(null))
        assertEquals(ScheduleRule(), ScheduleRule.decode("garbage"))
        assertEquals(ScheduleRule(pattern = SchedulePattern.CYCLE), ScheduleRule.decode("cycle;abc;0;0;x;y;bad=1,zz=2"))
        assertEquals(SchedulePattern.WEEKLY, ScheduleRule.decode("unknown;1;127;127;4;2;").pattern)
    }

    @Test
    fun `schedule rule overrides are capped to the latest 64 entries`() {
        val start = date("2026-01-01")
        val overrides = (0 until 80).associate { start.plusDays(it.toLong()) to (it % 2 == 0) }
        val rule = ScheduleRule(overrides = overrides).normalized()
        assertEquals(ScheduleRule.MAX_OVERRIDES, rule.overrides.size)
        val latest = start.plusDays(79)
        assertTrue(rule.overrides.containsKey(latest))
        assertFalse(rule.overrides.containsKey(start))
        assertEquals(ScheduleRule.MAX_OVERRIDES, ScheduleRule.decode(rule.encode()).overrides.size)
    }

    @Test
    fun `editor override add toggle and remove survive encode round trip and affect upcoming triggers`() {
        val forcedOn = date("2027-01-02")
        val forcedOff = date("2027-01-04")
        val rule = ScheduleRule(pattern = SchedulePattern.WEEKLY, overrides = emptyMap())
            .withOverride(forcedOff, false)
            .withOverride(forcedOn, true)
        val decoded = ScheduleRule.decode(rule.encode())
        assertEquals(mapOf(forcedOff to false, forcedOn to true), decoded.overrides)

        val alarm = Alarms.normalize(
            Alarm(hour = 7, minute = 0, repeatDays = Alarms.WORKDAYS, rule = decoded),
        )
        assertTrue(Alarms.ringsOnDate(alarm, forcedOn))
        assertFalse(Alarms.ringsOnDate(alarm, forcedOff))

        val upcoming = Alarms.upcomingTriggers(alarm, millis("2027-01-01T00:00:00+08:00"), 4, zone)
        val dates = upcoming.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        assertTrue(forcedOn in dates)
        assertFalse(forcedOff in dates)

        val removed = decoded.withoutOverride(forcedOff)
        assertEquals(mapOf(forcedOn to true), ScheduleRule.decode(removed.encode()).overrides)
    }

    @Test
    fun `normalize keeps custom weekly repeat days and defaults template rule`() {
        val alarm = Alarm(hour = 25, minute = -3, label = "  x  ", repeatDays = setOf(DayOfWeek.MONDAY))
        val normalized = Alarms.normalize(alarm)
        assertEquals(23, normalized.hour)
        assertEquals(0, normalized.minute)
        assertEquals("x", normalized.label)
        assertEquals(ScheduleRule(), normalized.rule)
    }
}
