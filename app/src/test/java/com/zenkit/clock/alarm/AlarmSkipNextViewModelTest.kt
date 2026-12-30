package com.zenkit.clock.alarm

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.SchedulePattern
import com.zenkit.clock.domain.time.ScheduleRule
import com.zenkit.clock.testing.FakeAlarmScheduler
import com.zenkit.clock.testing.FakeTimeSource
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlarmSkipNextViewModelTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    // Monday 2026-12-28 09:00 in Shanghai.
    private val now = Instant.parse("2026-12-28T01:00:00Z").toEpochMilli()

    private fun millis(text: String): Long = Instant.parse(text).toEpochMilli()

    private fun epochDay(text: String): Long = LocalDate.parse(text).toEpochDay()

    private class Fixture(
        val store: InMemoryKeyValueStore = InMemoryKeyValueStore(),
        val time: FakeTimeSource = FakeTimeSource(nowMillis = Instant.parse("2026-12-28T01:00:00Z").toEpochMilli()),
        val scheduler: FakeAlarmScheduler = FakeAlarmScheduler(),
        val zone: ZoneId,
    ) {
        fun viewModel() = AlarmViewModel(ClockRepository(store), time, scheduler, zone)
    }

    private fun fixture() = Fixture(zone = zone)

    private fun workdaysAlarm() = Alarm(
        hour = 7,
        minute = 0,
        label = "上班",
        repeatDays = Alarms.WORKDAYS,
        ringtone = AlarmRingtone.BELL,
    )

    @Test
    fun `skip next moves the trigger to the following occurrence and reschedules`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(workdaysAlarm())
        f.scheduler.scheduled.clear()
        f.scheduler.upcomingScheduled.clear()

        val skipped = viewModel.skipNext(alarm)

        assertTrue(skipped)
        val updated = viewModel.alarms.value.single()
        assertEquals(epochDay("2026-12-29"), updated.skipNextEpochDay)
        // Tuesday 12/29 07:00 in Shanghai was skipped; next is Wednesday 12/30 07:00.
        val (scheduledAlarm, triggerAt) = f.scheduler.scheduled.single()
        assertEquals(updated, scheduledAlarm)
        assertEquals(millis("2026-12-29T23:00:00Z"), triggerAt)
        assertEquals(triggerAt, viewModel.nextTriggerOf(updated))
    }

    @Test
    fun `clear skip restores the original next trigger`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(workdaysAlarm())
        assertTrue(viewModel.skipNext(alarm))
        f.scheduler.scheduled.clear()

        assertTrue(viewModel.clearSkipNext(alarm))

        val restored = viewModel.alarms.value.single()
        assertNull(restored.skipNextEpochDay)
        assertEquals(millis("2026-12-28T23:00:00Z"), f.scheduler.scheduled.single().second)
        assertEquals(millis("2026-12-28T23:00:00Z"), viewModel.nextTriggerOf(restored))

        // Nothing left to clear: no state change and no reschedule.
        f.scheduler.scheduled.clear()
        assertFalse(viewModel.clearSkipNext(alarm))
        assertTrue(f.scheduler.scheduled.isEmpty())
    }

    @Test
    fun `skipping twice does not skip two occurrences and stays idempotent`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(workdaysAlarm())
        assertTrue(viewModel.skipNext(alarm))
        f.scheduler.scheduled.clear()

        assertFalse(viewModel.skipNext(alarm))

        assertEquals(epochDay("2026-12-29"), viewModel.alarms.value.single().skipNextEpochDay)
        assertTrue(f.scheduler.scheduled.isEmpty())
        assertEquals(millis("2026-12-29T23:00:00Z"), viewModel.nextTriggerOf(viewModel.alarms.value.single()))
    }

    @Test
    fun `one-shot disabled and unknown alarms cannot skip`() {
        val f = fixture()
        val viewModel = f.viewModel()

        val once = viewModel.saveAlarm(Alarm(hour = 7, minute = 0, label = "一次性"))
        assertFalse(viewModel.skipNext(once))
        assertNull(viewModel.alarms.value.single().skipNextEpochDay)

        val repeating = viewModel.saveAlarm(workdaysAlarm())
        viewModel.toggle(repeating, enabled = false)
        assertFalse(viewModel.skipNext(repeating.copy(enabled = true)))
        assertNull(viewModel.alarms.value.first { it.id == repeating.id }.skipNextEpochDay)

        assertFalse(viewModel.skipNext(Alarm(id = 404, hour = 7, minute = 0, repeatDays = Alarms.WORKDAYS)))
        assertFalse(viewModel.clearSkipNext(Alarm(id = 404, hour = 7, minute = 0)))

        val disabledOnce = Alarm(hour = 7, minute = 0, repeatDays = Alarms.WORKDAYS, enabled = false)
        val savedDisabled = viewModel.saveAlarm(disabledOnce)
        assertFalse(viewModel.skipNext(savedDisabled, now))
    }

    @Test
    fun `skipped date persists across reload and is consumed once the alarm fires`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(workdaysAlarm())
        assertTrue(viewModel.skipNext(alarm))

        val stored = ClockRepository(f.store).loadAlarms().single()
        assertEquals(epochDay("2026-12-29"), stored.skipNextEpochDay)

        val restarted = f.viewModel()
        assertEquals(stored, restarted.alarms.value.single())
        assertEquals(millis("2026-12-29T23:00:00Z"), restarted.nextTriggerOf(stored))

        // Simulate the background receiver: the skipped occurrence passes, the alarm rings on Wednesday.
        val afterFiring = Alarms.afterFired(stored)
        assertNull(afterFiring.skipNextEpochDay)
        assertTrue(afterFiring.enabled)
        ClockRepository(f.store).saveAlarms(listOf(afterFiring))
        restarted.reloadFromRepository()
        assertEquals(afterFiring, restarted.alarms.value.single())
    }

    @Test
    fun `stale skipped dates in the past can be replaced by a new skip`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(workdaysAlarm().copy(skipNextEpochDay = epochDay("2026-12-24")))
        f.scheduler.scheduled.clear()

        assertTrue(viewModel.skipNext(alarm))

        assertEquals(epochDay("2026-12-29"), viewModel.alarms.value.single().skipNextEpochDay)
        assertEquals(millis("2026-12-29T23:00:00Z"), f.scheduler.scheduled.single().second)
    }

    @Test
    fun `shift schedule alarms also support skipping the next occurrence`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val cycle = ScheduleRule(
            pattern = SchedulePattern.CYCLE,
            anchorEpochDay = epochDay("2026-12-28"),
            cycleLengthDays = 4,
            cycleWorkDays = 2,
        )
        val alarm = viewModel.saveAlarm(
            Alarm(hour = 7, minute = 0, label = "轮班", rule = cycle),
        )
        // Mon 12/28 07:00 already passed at 09:00, so next is Tue 12/29 07:00.
        assertEquals(millis("2026-12-28T23:00:00Z"), viewModel.nextTriggerOf(alarm))
        f.scheduler.scheduled.clear()

        assertTrue(viewModel.skipNext(alarm))

        assertEquals(epochDay("2026-12-29"), viewModel.alarms.value.single().skipNextEpochDay)
        // Cycle rest days are 12/30 and 12/31, so the following occurrence is Fri 2027-01-01 07:00.
        assertEquals(millis("2026-12-31T23:00:00Z"), f.scheduler.scheduled.single().second)
        assertTrue(Alarms.isRepeating(viewModel.alarms.value.single()))
    }

    @Test
    fun `saving an edited alarm clears its skip so the new schedule starts fresh`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(workdaysAlarm())
        assertTrue(viewModel.skipNext(alarm))
        val skipped = viewModel.alarms.value.single()

        // The edit page saves with skipNextEpochDay = null.
        val edited = viewModel.saveAlarm(skipped.copy(skipNextEpochDay = null, hour = 8))
        assertNull(edited.skipNextEpochDay)
        // 08:00 Shanghai on Tuesday 12/29 is still upcoming and is now the next trigger again.
        assertEquals(millis("2026-12-29T00:00:00Z"), viewModel.nextTriggerOf(edited))
        assertEquals(DayOfWeek.TUESDAY, Instant.ofEpochMilli(viewModel.nextTriggerOf(edited)!!).atZone(zone).dayOfWeek)
    }
}
