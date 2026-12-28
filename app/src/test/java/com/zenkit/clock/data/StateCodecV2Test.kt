package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.domain.time.TimerPreset
import com.zenkit.clock.domain.time.VibrateMode
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StateCodecV2Test {
    @Test
    fun `v2 alarms round trip every new field`() {
        val alarms = listOf(
            Alarm(
                id = 11,
                hour = 6,
                minute = 45,
                label = "工作|日\\提醒",
                repeatDays = Alarms.WORKDAYS,
                enabled = true,
                skipHolidays = true,
                ringtone = AlarmRingtone.BELL,
                vibrate = VibrateMode.STRONG,
                snoozeEnabled = true,
                snoozeIntervalMinutes = 10,
                snoozeMaxCount = 5,
            ),
            Alarm(
                id = 12,
                hour = 23,
                minute = 5,
                label = "睡觉",
                repeatDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY),
                enabled = false,
                skipHolidays = false,
                ringtone = AlarmRingtone.BREEZE,
                vibrate = VibrateMode.OFF,
                snoozeEnabled = false,
                snoozeIntervalMinutes = 1,
                snoozeMaxCount = 1,
            ),
        )
        assertEquals(alarms, StateCodec.decodeAlarms(StateCodec.encodeAlarms(alarms)))
    }

    @Test
    fun `v1 alarms decode with v2 defaults`() {
        val decoded = StateCodec.decodeAlarms("1|7|6|30|晨跑|31|1")
        val alarm = decoded.single()
        assertEquals(7L, alarm.id)
        assertEquals(6, alarm.hour)
        assertEquals(30, alarm.minute)
        assertEquals("晨跑", alarm.label)
        assertEquals(Alarms.WORKDAYS, alarm.repeatDays)
        assertTrue(alarm.enabled)
        assertFalse(alarm.skipHolidays)
        assertEquals(AlarmRingtone.MORNING, alarm.ringtone)
        assertEquals(VibrateMode.DEFAULT, alarm.vibrate)
        assertTrue(alarm.snoozeEnabled)
        assertEquals(5, alarm.snoozeIntervalMinutes)
        assertEquals(3, alarm.snoozeMaxCount)
    }

    @Test
    fun `v2 alarms clamp out of range snooze values and unknown enum keys`() {
        val raw = "2|3|7|0|起床|0|1|1|unknown|weird|1|99|0"
        val alarm = StateCodec.decodeAlarms(raw).single()
        assertTrue(alarm.skipHolidays)
        assertEquals(AlarmRingtone.DEFAULT, alarm.ringtone)
        assertEquals(VibrateMode.DEFAULT, alarm.vibrate)
        assertTrue(alarm.snoozeEnabled)
        assertEquals(30, alarm.snoozeIntervalMinutes)
        assertEquals(1, alarm.snoozeMaxCount)
    }

    @Test
    fun `v2 timers keep labels with separators`() {
        val timers = listOf(
            CountdownTimer(
                id = 5,
                label = "面膜|蒸汽\\护理\n二档",
                state = CountdownState(
                    durationMillis = 15 * 60_000L,
                    endAtMillis = 99_000L,
                    status = CountdownState.Status.RUNNING,
                ),
            ),
            CountdownTimer(
                id = 6,
                label = "",
                state = CountdownState(
                    durationMillis = 60_000L,
                    remainingWhenPausedMillis = 30_000L,
                    status = CountdownState.Status.PAUSED,
                ),
            ),
        )
        assertEquals(timers, StateCodec.decodeTimers(StateCodec.encodeTimers(timers)))
        val encoded = StateCodec.encodeTimers(listOf(timers.first()))
        assertTrue(encoded.startsWith("2|5|"))
    }

    @Test
    fun `v1 timers decode with empty labels`() {
        val decoded = StateCodec.decodeTimers("1|8|120000|130000||RUNNING").single()
        assertEquals(8L, decoded.id)
        assertEquals("", decoded.label)
        assertEquals(CountdownState.Status.RUNNING, decoded.state.status)
        assertEquals(120_000L, decoded.state.durationMillis)
        assertEquals(130_000L, decoded.state.endAtMillis)
    }

    @Test
    fun `presets round trip and skip malformed lines`() {
        val presets = listOf(
            TimerPreset(id = 1, name = "刷牙", durationMillis = 120_000L),
            TimerPreset(id = 2, name = "面膜|蒸汽\\护理", durationMillis = 900_000L),
        )
        assertEquals(presets, StateCodec.decodePresets(StateCodec.encodePresets(presets)))

        val raw = listOf(
            "1|1|刷牙|120000",
            "1|2|零时长|0",
            "1|3|坏时长|abc",
            "2|4|旧版本|5000",
            "1|5||5000",
            "garbage",
            "1|6|可用的|60000",
        ).joinToString("\n")
        assertEquals(listOf(1L, 6L), StateCodec.decodePresets(raw).map { it.id })
        assertTrue(StateCodec.decodePresets(null).isEmpty())
        assertTrue(StateCodec.decodePresets("").isEmpty())
    }

    @Test
    fun `settings round trip all non-default values`() {
        val settings = ClockSettings(
            ringDurationMinutes = 10,
            dismissMode = DismissMode.VOLUME_KEY,
            defaultRingtone = AlarmRingtone.BELL,
            upcomingNotifyEnabled = false,
            fadeInEnabled = false,
        )
        assertEquals(settings, StateCodec.decodeSettings(StateCodec.encodeSettings(settings)))
    }

    @Test
    fun `settings fall back to defaults for malformed or invalid input`() {
        assertEquals(ClockSettings(), StateCodec.decodeSettings(null))
        assertEquals(ClockSettings(), StateCodec.decodeSettings(""))
        assertEquals(ClockSettings(), StateCodec.decodeSettings("nonsense"))
        assertEquals(ClockSettings(), StateCodec.decodeSettings("1|5|button|morning"))

        val degraded = StateCodec.decodeSettings("1|7|swipe|laser|1|0")
        assertEquals(ClockSettings().ringDurationMinutes, degraded.ringDurationMinutes)
        assertEquals(DismissMode.BUTTON, degraded.dismissMode)
        assertEquals(AlarmRingtone.DEFAULT, degraded.defaultRingtone)
        assertTrue(degraded.upcomingNotifyEnabled)
        assertFalse(degraded.fadeInEnabled)
    }
}
