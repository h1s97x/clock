package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.domain.time.TimerPreset
import com.zenkit.clock.domain.time.TimerPresets
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClockRepositoryV2Test {
    @Test
    fun `fresh repository exposes built-in timer presets and default settings`() {
        val repository = ClockRepository(InMemoryKeyValueStore())
        assertEquals(TimerPresets.DEFAULTS, repository.loadPresets())
        assertEquals(4, repository.loadPresets().size)
        assertEquals(listOf("刷牙", "蒸蛋", "面膜", "午睡"), repository.loadPresets().map { it.name })
        assertEquals(
            listOf(2 * 60_000L, 10 * 60_000L, 15 * 60_000L, 30 * 60_000L),
            repository.loadPresets().map { it.durationMillis },
        )
        assertEquals(ClockSettings(), repository.loadSettings())
    }

    @Test
    fun `explicitly emptied preset list stays empty after recreation`() {
        val store = InMemoryKeyValueStore()
        val repository = ClockRepository(store)
        repository.savePresets(emptyList())

        assertTrue(ClockRepository(store).loadPresets().isEmpty())
    }

    @Test
    fun `presets survive recreation`() {
        val store = InMemoryKeyValueStore()
        val presets = listOf(
            TimerPreset(id = 9, name = "喝水|提醒", durationMillis = 45_000L),
            TimerPreset(id = 10, name = "冥想", durationMillis = 5 * 60_000L),
        )
        ClockRepository(store).savePresets(presets)
        assertEquals(presets, ClockRepository(store).loadPresets())
    }

    @Test
    fun `settings survive recreation`() {
        val store = InMemoryKeyValueStore()
        val settings = ClockSettings(
            ringDurationMinutes = 3,
            dismissMode = DismissMode.VOLUME_KEY,
            defaultRingtone = AlarmRingtone.BREEZE,
            upcomingNotifyEnabled = false,
            fadeInEnabled = true,
        )
        ClockRepository(store).saveSettings(settings)
        assertEquals(settings, ClockRepository(store).loadSettings())
    }

    @Test
    fun `alarms keep v2 fields through the store`() {
        val store = InMemoryKeyValueStore()
        val alarm = Alarm(
            id = 4,
            hour = 6,
            minute = 20,
            label = "早班",
            repeatDays = com.zenkit.clock.domain.time.Alarms.WORKDAYS,
            enabled = true,
            skipHolidays = true,
            ringtone = AlarmRingtone.BELL,
            vibrate = com.zenkit.clock.domain.time.VibrateMode.STRONG,
            snoozeEnabled = true,
            snoozeIntervalMinutes = 15,
            snoozeMaxCount = 2,
        )
        ClockRepository(store).saveAlarms(listOf(alarm))
        assertEquals(listOf(alarm), ClockRepository(store).loadAlarms())
    }
}
