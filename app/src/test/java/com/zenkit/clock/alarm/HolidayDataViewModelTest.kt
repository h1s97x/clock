package com.zenkit.clock.alarm

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ChinaHolidays
import com.zenkit.clock.domain.time.HolidayDataFormat
import com.zenkit.clock.testing.FakeAlarmScheduler
import com.zenkit.clock.testing.FakeTimeSource
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HolidayDataViewModelTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val time = FakeTimeSource(
        nowMillis = millis("2026-12-28T09:00:00"),
    )
    private val scheduler = FakeAlarmScheduler()

    private fun millis(dateTime: String): Long =
        LocalDateTime.parse(dateTime).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun `importing holiday data persists it and reschedules alarms around new holidays`() {
        try {
            val store = InMemoryKeyValueStore()
            val repository = ClockRepository(store)
            val viewModel = AlarmViewModel(repository, time, scheduler, zone)
            val alarm = viewModel.saveAlarm(
                Alarm(hour = 8, minute = 0, repeatDays = Alarms.WORKDAYS, skipHolidays = true),
            )
            // Baseline: Monday 09:00, so the next workday ring is Tuesday 2026-12-29 08:00.
            assertEquals(millis("2026-12-29T08:00:00"), viewModel.nextTriggerOf(alarm))

            assertFalse(viewModel.importCustomHolidays("bad.txt", ByteArrayInputStream("bad".toByteArray())))
            assertNull(viewModel.holidayData.value.customName)

            val scheduledBefore = scheduler.scheduled.size
            val customText = "2026-12-29 休\n2026-12-30 班"
            assertTrue(
                viewModel.importCustomHolidays(
                    "2026补假.txt",
                    ByteArrayInputStream(customText.toByteArray(Charsets.UTF_8)),
                ),
            )

            // 2026-12-29 is now a holiday, so the alarm skips it and rings on Wednesday 08:00.
            assertEquals(millis("2026-12-30T08:00:00"), viewModel.nextTriggerOf(alarm))
            assertTrue(scheduler.scheduled.size > scheduledBefore)
            assertEquals(millis("2026-12-30T08:00:00"), scheduler.scheduled.last().second)
            val info = viewModel.holidayData.value
            assertEquals("2026补假", info.customName)
            assertEquals(1, info.offDayCount)
            assertEquals(1, info.makeupWorkdayCount)
            assertEquals(2026, info.startYear)
            assertEquals(2026, info.endYear)
            assertEquals("2026补假", repository.loadCustomHolidayName())

            // Recreating the view model (app restart) restores the imported data from storage.
            val recreated = AlarmViewModel(ClockRepository(store), time, FakeAlarmScheduler(), zone)
            assertEquals("2026补假", recreated.holidayData.value.customName)
            assertEquals(
                millis("2026-12-30T08:00:00"),
                recreated.nextTriggerOf(recreated.alarms.value.single()),
            )

            // Removing the imported data falls back to the bundled 2024-2027 calendar.
            recreated.removeCustomHolidays()
            assertNull(recreated.holidayData.value.customName)
            assertEquals(ChinaHolidays.years.first, recreated.holidayData.value.startYear)
            assertEquals(ChinaHolidays.years.last, recreated.holidayData.value.endYear)
            assertEquals(ChinaHolidays.builtin.offDayCount, recreated.holidayData.value.offDayCount)
            assertEquals(millis("2026-12-29T08:00:00"), recreated.nextTriggerOf(recreated.alarms.value.single()))
            assertNull(repository.loadCustomHolidayText())
            assertNotNull(recreated.holidayData.value)
        } finally {
            ChinaHolidays.setCustomCalendar(null)
        }
    }

    @Test
    fun `holiday import enforces the size limit before parsing and accepts a file at the exact limit`() {
        try {
            val store = InMemoryKeyValueStore()
            val repository = ClockRepository(store)
            val viewModel = AlarmViewModel(repository, time, scheduler, zone)

            val tooLong = "#" + "a".repeat(HolidayDataFormat.MAX_CHARS)
            assertFalse(viewModel.importCustomHolidays("big.txt", ByteArrayInputStream(tooLong.toByteArray(Charsets.UTF_8))))
            assertNull(repository.loadCustomHolidayText())
            assertNull(viewModel.holidayData.value.customName)

            val line = "2026-12-29 休\n"
            val exact = "#" + "a".repeat(HolidayDataFormat.MAX_CHARS - line.length - 2) + "\n" + line
            assertEquals(HolidayDataFormat.MAX_CHARS, exact.length)
            assertTrue(viewModel.importCustomHolidays("   ", ByteArrayInputStream(exact.toByteArray(Charsets.UTF_8))))
            assertEquals(HolidayDataFormat.DEFAULT_DISPLAY_NAME, viewModel.holidayData.value.customName)
            assertEquals(1, viewModel.holidayData.value.offDayCount)
            assertEquals(line, repository.loadCustomHolidayText()?.takeLast(line.length))
        } finally {
            ChinaHolidays.setCustomCalendar(null)
        }
    }

    @Test
    fun `holiday import rejects unreadable streams and keeps existing data and schedules`() {
        try {
            val viewModel = AlarmViewModel(ClockRepository(InMemoryKeyValueStore()), time, scheduler, zone)
            val alarm = viewModel.saveAlarm(
                Alarm(hour = 8, minute = 0, repeatDays = Alarms.WORKDAYS, skipHolidays = true),
            )
            val before = viewModel.nextTriggerOf(alarm)
            val scheduledBefore = scheduler.scheduled.size
            val failing = object : InputStream() {
                private var served = 0

                override fun read(): Int {
                    if (served >= 4) throw IOException("boom")
                    served++
                    return '2'.code
                }

                override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                    if (served >= 4) throw IOException("boom")
                    val count = minOf(length, 4 - served)
                    for (i in 0 until count) buffer[offset + i] = '2'.code.toByte()
                    served += count
                    return count
                }
            }

            assertFalse(viewModel.importCustomHolidays("io.txt", failing))
            assertNull(viewModel.holidayData.value.customName)
            assertEquals(before, viewModel.nextTriggerOf(alarm))
            assertEquals(scheduledBefore, scheduler.scheduled.size)
        } finally {
            ChinaHolidays.setCustomCalendar(null)
        }
    }

    @Test
    fun `invalid persisted holiday data is discarded on startup and the bundled calendar is used`() {
        try {
            val repository = ClockRepository(InMemoryKeyValueStore())
            repository.saveCustomHolidayData("not a holiday file", "坏文件")
            val viewModel = AlarmViewModel(repository, time, scheduler, zone)
            assertNull(viewModel.holidayData.value.customName)
            assertEquals(ChinaHolidays.builtin.offDayCount, viewModel.holidayData.value.offDayCount)
            assertEquals(ChinaHolidays.years.first, viewModel.holidayData.value.startYear)
            assertNull(repository.loadCustomHolidayText())
            assertNull(repository.loadCustomHolidayName())
        } finally {
            ChinaHolidays.setCustomCalendar(null)
        }
    }
}
