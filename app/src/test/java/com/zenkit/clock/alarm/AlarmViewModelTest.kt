package com.zenkit.clock.alarm

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.testing.FakeAlarmScheduler
import com.zenkit.clock.testing.FakeTimeSource
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AlarmViewModelTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    // Monday 2026-12-28 09:00 in Shanghai
    private fun mondayMorning() = Instant.parse("2026-12-28T01:00:00Z").toEpochMilli()

    private fun millis(text: String): Long = Instant.parse(text).toEpochMilli()

    private class Fixture(
        val store: InMemoryKeyValueStore = InMemoryKeyValueStore(),
        val time: FakeTimeSource = FakeTimeSource(nowMillis = Instant.parse("2026-12-28T01:00:00Z").toEpochMilli()),
        val scheduler: FakeAlarmScheduler = FakeAlarmScheduler(),
        val zone: ZoneId,
    ) {
        fun viewModel() = AlarmViewModel(ClockRepository(store), time, scheduler, zone)
    }

    private fun fixture() = Fixture(zone = zone)

    @Test
    fun `saving a new alarm assigns id normalizes fields and schedules next trigger`() {
        val f = fixture()
        val viewModel = f.viewModel()

        val saved = viewModel.saveAlarm(Alarm(hour = 30, minute = 15, label = "  开会  "))

        assertEquals(1L, saved.id)
        assertEquals(23, saved.hour)
        assertEquals(15, saved.minute)
        assertEquals("开会", saved.label)
        assertTrue(saved.enabled)
        assertEquals(listOf(saved), viewModel.alarms.value)

        val (scheduledAlarm, triggerAt) = f.scheduler.scheduled.single()
        assertEquals(saved, scheduledAlarm)
        // 23:15 Shanghai on the same day (now is 09:00).
        assertEquals(millis("2026-12-28T15:15:00Z"), triggerAt)
        assertTrue(f.scheduler.cancelled.isEmpty())
    }

    @Test
    fun `new ids increment for each new alarm`() {
        val f = fixture()
        val viewModel = f.viewModel()

        val first = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))
        val second = viewModel.saveAlarm(Alarm(hour = 11, minute = 0))
        assertEquals(1L, first.id)
        assertEquals(2L, second.id)
        assertEquals(listOf(first, second), viewModel.alarms.value)
        assertEquals(2, f.scheduler.scheduled.size)
    }

    @Test
    fun `saving a disabled alarm cancels instead of scheduling`() {
        val f = fixture()
        val viewModel = f.viewModel()

        val saved = viewModel.saveAlarm(Alarm(hour = 7, minute = 0, enabled = false))

        assertTrue(f.scheduler.scheduled.isEmpty())
        assertEquals(listOf(saved), f.scheduler.cancelled)
    }

    @Test
    fun `updating an existing alarm replaces it and reschedules`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val created = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))
        f.scheduler.scheduled.clear()

        val updated = viewModel.saveAlarm(created.copy(hour = 10, minute = 30, label = "站会"))

        assertEquals(created.id, updated.id)
        assertEquals(1, viewModel.alarms.value.size)
        assertEquals("站会", viewModel.alarms.value.single().label)
        assertEquals(updated to millis("2026-12-28T02:30:00Z"), f.scheduler.scheduled.single())
    }

    @Test
    fun `toggle switches scheduling on and off`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(Alarm(hour = 12, minute = 0))
        f.scheduler.scheduled.clear()
        f.scheduler.cancelled.clear()

        viewModel.toggle(alarm, enabled = false)
        assertFalse(viewModel.alarms.value.single().enabled)
        assertEquals(listOf(alarm.copy(enabled = false)), f.scheduler.cancelled)
        assertTrue(f.scheduler.scheduled.isEmpty())

        viewModel.toggle(alarm.copy(enabled = false), enabled = true)
        assertTrue(viewModel.alarms.value.single().enabled)
        assertEquals(millis("2026-12-28T04:00:00Z"), f.scheduler.scheduled.single().second)
    }

    @Test
    fun `toggle on unknown alarm is ignored`() {
        val f = fixture()
        val viewModel = f.viewModel()
        viewModel.toggle(Alarm(id = 42, hour = 8, minute = 0), enabled = true)
        assertTrue(viewModel.alarms.value.isEmpty())
        assertTrue(f.scheduler.scheduled.isEmpty())
        assertTrue(f.scheduler.cancelled.isEmpty())
    }

    @Test
    fun `repeating alarm schedules next matching weekday`() {
        val f = fixture()
        val viewModel = f.viewModel()

        val alarm = viewModel.saveAlarm(
            Alarm(hour = 8, minute = 0, repeatDays = setOf(DayOfWeek.WEDNESDAY)),
        )

        // Now is Monday 09:00; next Wednesday 08:00 in Shanghai.
        assertEquals(millis("2026-12-30T00:00:00Z"), f.scheduler.scheduled.single().second)
        assertEquals(millis("2026-12-30T00:00:00Z"), viewModel.nextTriggerOf(alarm))
    }

    @Test
    fun `saving an unknown alarm id is ignored without updating or scheduling`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val existing = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))
        f.scheduler.scheduled.clear()
        f.scheduler.cancelled.clear()

        val result = viewModel.saveAlarm(Alarm(id = 42, hour = 11, minute = 30))

        assertEquals(42L, result.id)
        assertEquals(listOf(existing), viewModel.alarms.value)
        assertTrue(f.scheduler.scheduled.isEmpty())
        assertTrue(f.scheduler.cancelled.isEmpty())
        assertEquals(listOf(existing), ClockRepository(f.store).loadAlarms())
    }

    @Test
    fun `delete cancels alarm and removes it`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))

        viewModel.delete(alarm)

        assertTrue(viewModel.alarms.value.isEmpty())
        assertEquals(listOf(alarm), f.scheduler.cancelled)

        // Deleting again still cancels but does not crash.
        viewModel.delete(alarm)
        assertTrue(viewModel.alarms.value.isEmpty())
    }

    @Test
    fun `alarms persist and next id continues after recreation`() {
        val store = InMemoryKeyValueStore()
        val f = Fixture(store = store, zone = zone)
        val original = f.viewModel()
        val first = original.saveAlarm(Alarm(hour = 7, minute = 30, label = "起床", repeatDays = setOf(DayOfWeek.MONDAY)))
        original.saveAlarm(Alarm(hour = 22, minute = 0, enabled = false))

        val recreated = AlarmViewModel(ClockRepository(store), f.time, f.scheduler, zone)
        assertEquals(2, recreated.alarms.value.size)
        assertEquals(first, recreated.alarms.value.first())

        val third = recreated.saveAlarm(Alarm(hour = 6, minute = 0))
        assertEquals(3L, third.id)
    }

    @Test
    fun `nextTriggerOf returns null for disabled alarm`() {
        val f = fixture()
        val viewModel = f.viewModel()
        assertNull(viewModel.nextTriggerOf(Alarm(hour = 7, minute = 0, enabled = false)))
        // Time passes, an alarm earlier today should roll to tomorrow.
        f.time.nowMillis = mondayMorning() + 3 * 3_600_000L // 12:00 Shanghai
        assertEquals(millis("2026-12-28T23:00:00Z"), viewModel.nextTriggerOf(Alarm(hour = 7, minute = 0)))
    }

    @Test
    fun `toggle uses the stored alarm so a stale snapshot cannot overwrite later edits`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val original = viewModel.saveAlarm(Alarm(hour = 10, minute = 0, label = "旧名"))
        viewModel.saveAlarm(original.copy(hour = 11, label = "新名"))
        f.scheduler.scheduled.clear()
        f.scheduler.cancelled.clear()

        viewModel.toggle(original, enabled = false)

        val stored = viewModel.alarms.value.single()
        assertEquals("新名", stored.label)
        assertEquals(11, stored.hour)
        assertFalse(stored.enabled)
        assertEquals(listOf(stored), f.scheduler.cancelled)
    }

    @Test
    fun `reload picks up background alarm changes and keeps ids increasing`() {
        val store = InMemoryKeyValueStore()
        val f = Fixture(store = store, zone = zone)
        val viewModel = f.viewModel()
        val alarm = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))
        // Simulate a receiver firing the one-shot alarm and persisting it disabled.
        ClockRepository(store).saveAlarms(listOf(alarm.copy(enabled = false)))
        f.scheduler.cancelled.clear()

        viewModel.reloadFromRepository()

        assertFalse(viewModel.alarms.value.single().enabled)
        val next = viewModel.saveAlarm(Alarm(hour = 11, minute = 0))
        assertEquals(alarm.id + 1L, next.id)
        assertTrue(f.scheduler.cancelled.isEmpty())
    }

    @Test
    fun `updating an existing alarm cancels any pending snooze snapshot`() {
        val f = fixture()
        val viewModel = f.viewModel()
        val created = viewModel.saveAlarm(Alarm(hour = 10, minute = 0))
        f.scheduler.snoozeCancelled.clear()

        // Editing a snoozed alarm drops the stale snapshot before rescheduling.
        viewModel.saveAlarm(created.copy(hour = 10, minute = 45, label = "改时间"))
        assertEquals(listOf(created.id), f.scheduler.snoozeCancelled)
        assertEquals(1, viewModel.alarms.value.size)

        // Saving a brand new alarm must not cancel snoozes of unrelated alarms.
        f.scheduler.snoozeCancelled.clear()
        viewModel.saveAlarm(Alarm(hour = 11, minute = 0))
        assertTrue(f.scheduler.snoozeCancelled.isEmpty())
    }

    @Test
    fun `stored max long id does not overflow new alarm ids`() {
        val store = InMemoryKeyValueStore()
        ClockRepository(store).saveAlarms(
            listOf(
                Alarm(id = 1L, hour = 8, minute = 0, enabled = false),
                Alarm(id = Long.MAX_VALUE, hour = 9, minute = 0, enabled = false),
            ),
        )
        val f = Fixture(store = store, zone = zone)
        val viewModel = f.viewModel()

        val saved = viewModel.saveAlarm(Alarm(hour = 10, minute = 0, enabled = false))

        assertEquals(2L, saved.id)
        assertEquals(setOf(1L, 2L, Long.MAX_VALUE), viewModel.alarms.value.map { it.id }.toSet())
    }
}
