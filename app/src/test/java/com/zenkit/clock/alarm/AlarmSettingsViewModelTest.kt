package com.zenkit.clock.alarm

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.testing.FakeAlarmScheduler
import com.zenkit.clock.testing.FakeTimeSource
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlarmSettingsViewModelTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun shanghai(text: String): Long =
        LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private class Fixture(
        nowMillis: Long,
        val store: InMemoryKeyValueStore = InMemoryKeyValueStore(),
        val zone: ZoneId,
    ) {
        val time = FakeTimeSource(nowMillis = nowMillis)
        val scheduler = FakeAlarmScheduler()

        fun viewModel() = AlarmViewModel(ClockRepository(store), time, scheduler, zone)
    }

    private fun fixture(now: String = "2026-09-30T09:00:00") = Fixture(shanghai(now), zone = zone)

    @Test
    fun `new alarm template is a seven o'clock one-shot following the default ringtone`() {
        val template = fixture().viewModel().newAlarmTemplate()
        assertEquals(7, template.hour)
        assertEquals(0, template.minute)
        assertTrue(template.enabled)
        assertTrue(template.repeatDays.isEmpty())
        assertEquals(AlarmRingtone.DEFAULT, template.ringtone)
    }

    @Test
    fun `holiday aware workday alarm skips National Day and schedules the upcoming reminder`() {
        val f = fixture("2026-09-30T09:00:00") // Wednesday morning
        val viewModel = f.viewModel()

        val saved = viewModel.saveAlarm(
            Alarm(
                hour = 8,
                minute = 0,
                label = "上班",
                repeatDays = Alarms.WORKDAYS,
                skipHolidays = true,
                ringtone = AlarmRingtone.BELL,
                vibrate = com.zenkit.clock.domain.time.VibrateMode.STRONG,
                snoozeIntervalMinutes = 10,
                snoozeMaxCount = 5,
            ),
        )

        val triggerAt = shanghai("2026-10-08T08:00:00")
        assertEquals(saved to triggerAt, f.scheduler.scheduled.single())
        // 即将响铃 reminder fires 15 minutes earlier.
        assertEquals(saved to (triggerAt - 15 * 60_000L), f.scheduler.upcomingScheduled.single())
        assertTrue(f.scheduler.upcomingCancelled.isEmpty())
        assertEquals(triggerAt, viewModel.nextTriggerAmongEnabled())
    }

    @Test
    fun `new saved v2 fields survive storage and drive scheduling after recreation`() {
        val f = fixture("2026-09-30T09:00:00")
        val original = f.viewModel()
        val saved = original.saveAlarm(
            Alarm(
                hour = 8,
                minute = 0,
                label = "上班",
                repeatDays = Alarms.WORKDAYS,
                skipHolidays = true,
                ringtone = AlarmRingtone.BELL,
                vibrate = com.zenkit.clock.domain.time.VibrateMode.STRONG,
                snoozeEnabled = true,
                snoozeIntervalMinutes = 10,
                snoozeMaxCount = 5,
            ),
        )

        val recreated = AlarmViewModel(ClockRepository(f.store), f.time, f.scheduler, zone)
        assertEquals(listOf(saved), recreated.alarms.value)
        assertEquals(shanghai("2026-10-08T08:00:00"), recreated.nextTriggerOf(saved))
    }

    @Test
    fun `one-shot alarm is scheduled on the next day even if it is a statutory holiday`() {
        val f = fixture("2026-09-30T09:00:00")
        val viewModel = f.viewModel()
        val saved = viewModel.saveAlarm(Alarm(hour = 8, minute = 0, skipHolidays = true))
        assertEquals(saved to shanghai("2026-10-01T08:00:00"), f.scheduler.scheduled.single())
    }

    @Test
    fun `disabling upcoming notifications cancels them for every enabled alarm`() {
        val f = fixture("2026-12-28T09:00:00")
        val viewModel = f.viewModel()
        val first = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))
        val second = viewModel.saveAlarm(Alarm(hour = 11, minute = 0))
        val disabled = viewModel.saveAlarm(Alarm(hour = 12, minute = 0, enabled = false))
        f.scheduler.upcomingScheduled.clear()
        f.scheduler.upcomingCancelled.clear()

        assertTrue(viewModel.settings.value.upcomingNotifyEnabled)
        viewModel.updateSettings(viewModel.settings.value.copy(upcomingNotifyEnabled = false))

        assertFalse(viewModel.settings.value.upcomingNotifyEnabled)
        assertTrue(f.scheduler.upcomingScheduled.isEmpty())
        assertEquals(setOf(first, second, disabled), f.scheduler.upcomingCancelled.toSet())
        // Regular alarm schedules were refreshed for all alarms (enabled scheduled, disabled cancelled).
        assertTrue(f.scheduler.scheduled.any { it.first == first })
        assertTrue(f.scheduler.scheduled.any { it.first == second })
        assertTrue(f.scheduler.cancelled.any { it == disabled })

        // Re-enabling brings the reminders back, and the change was persisted.
        f.scheduler.upcomingScheduled.clear()
        viewModel.updateSettings(viewModel.settings.value.copy(upcomingNotifyEnabled = true))
        assertEquals(setOf(first, second), f.scheduler.upcomingScheduled.map { it.first }.toSet())

        val recreated = AlarmViewModel(ClockRepository(f.store), f.time, f.scheduler, zone)
        assertTrue(recreated.settings.value.upcomingNotifyEnabled)
    }

    @Test
    fun `upcoming notification is not scheduled when it would fire in the past`() {
        val f = fixture("2026-12-28T09:50:00")
        val viewModel = f.viewModel()
        // Alarm at 10:00 is 10 minutes away: the 09:45 reminder moment has already passed.
        val saved = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))
        assertEquals(saved to shanghai("2026-12-28T10:00:00"), f.scheduler.scheduled.single())
        assertTrue(f.scheduler.upcomingScheduled.isEmpty())
        assertEquals(listOf(saved), f.scheduler.upcomingCancelled)
    }

    @Test
    fun `updateSettings persists all fields and ignores identical updates`() {
        val f = fixture("2026-12-28T09:00:00")
        val viewModel = f.viewModel()
        viewModel.saveAlarm(Alarm(hour = 10, minute = 0))
        f.scheduler.scheduled.clear()

        val next = ClockSettings(
            ringDurationMinutes = 10,
            dismissMode = DismissMode.VOLUME_KEY,
            defaultRingtone = AlarmRingtone.BREEZE,
            upcomingNotifyEnabled = false,
            fadeInEnabled = false,
        )
        viewModel.updateSettings(next)
        assertEquals(next, viewModel.settings.value)
        assertEquals(next, ClockRepository(f.store).loadSettings())

        // Identical settings are a no-op and do not reschedule anything.
        f.scheduler.scheduled.clear()
        f.scheduler.upcomingCancelled.clear()
        viewModel.updateSettings(next)
        assertTrue(f.scheduler.scheduled.isEmpty())
        assertTrue(f.scheduler.upcomingCancelled.isEmpty())
    }

    @Test
    fun `toggle off cancels pending snooze and toggle on clears it by rescheduling`() {
        val f = fixture("2026-12-28T09:00:00")
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))
        f.scheduler.scheduled.clear()
        f.scheduler.upcomingScheduled.clear()
        f.scheduler.upcomingCancelled.clear()

        viewModel.toggle(alarm, enabled = false)
        assertEquals(listOf(alarm.id), f.scheduler.snoozeCancelled)
        assertEquals(listOf(alarm.copy(enabled = false)), f.scheduler.cancelled)
        assertTrue(f.scheduler.scheduled.isEmpty())

        viewModel.toggle(alarm.copy(enabled = false), enabled = true)
        assertEquals(alarm to shanghai("2026-12-28T10:00:00"), f.scheduler.scheduled.single())
        assertEquals(alarm to (shanghai("2026-12-28T10:00:00") - 15 * 60_000L), f.scheduler.upcomingScheduled.single())
    }

    @Test
    fun `delete cancels both the alarm and any pending snooze`() {
        val f = fixture("2026-12-28T09:00:00")
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))

        viewModel.delete(alarm)
        assertEquals(listOf(alarm), f.scheduler.cancelled)
        assertEquals(listOf(alarm.id), f.scheduler.snoozeCancelled)
        assertTrue(viewModel.alarms.value.isEmpty())
    }

    @Test
    fun `nextTriggerAmongEnabled picks the earliest enabled alarm and ignores disabled ones`() {
        val f = fixture("2026-09-30T09:00:00")
        val viewModel = f.viewModel()
        viewModel.saveAlarm(Alarm(hour = 10, minute = 0, enabled = false)) // disabled, would be earliest
        viewModel.saveAlarm(Alarm(hour = 18, minute = 30)) // today 18:30
        viewModel.saveAlarm(
            Alarm(hour = 8, minute = 0, repeatDays = Alarms.WORKDAYS, skipHolidays = true),
        ) // 2026-10-08 08:00

        assertEquals(shanghai("2026-09-30T18:30:00"), viewModel.nextTriggerAmongEnabled())

        // Only the disabled alarm remains enabled=false -> no upcoming trigger.
        assertNull(AlarmViewModel(ClockRepository(InMemoryKeyValueStore()), f.time, f.scheduler, zone).nextTriggerAmongEnabled())
    }

    @Test
    fun `holiday data is exposed through ChinaHolidays for the view model default zone`() {
        // 2026-12-28 09:00 Shanghai is a regular Monday; 2027-01-01 is a Friday holiday.
        val now = Instant.parse("2026-12-31T01:00:00Z").toEpochMilli()
        val f = Fixture(now, zone = zone)
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(
            Alarm(hour = 8, minute = 0, repeatDays = Alarms.WORKDAYS, skipHolidays = true),
        )
        // 2027-01-01..03 is the New Year break, so the first working morning is Monday 2027-01-04.
        assertEquals(shanghai("2027-01-04T08:00:00"), viewModel.nextTriggerOf(alarm))
    }
}
