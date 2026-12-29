package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.domain.time.StopwatchState
import com.zenkit.clock.domain.time.TimerPreset
import com.zenkit.clock.domain.time.VibrateMode
import java.time.DayOfWeek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StateCodecEdgeCaseTest {
    @Test
    fun `zone ids trim entries and tolerate CRLF lines`() {
        val encoded = StateCodec.encodeZoneIds(listOf(" Asia/Tokyo ", "", "  ", "Europe/Paris", "Asia/Tokyo"))
        assertEquals("Asia/Tokyo\nEurope/Paris", encoded)
        assertEquals(listOf("Asia/Tokyo", "Europe/Paris"), StateCodec.decodeZoneIds(" Asia/Tokyo \r\n Europe/Paris \r\n"))
        assertTrue(StateCodec.decodeZoneIds(" \n \r\n ").isEmpty())
    }

    @Test
    fun `stopwatch encode clamps negative values and decode drops invalid laps`() {
        val encoded = StateCodec.encodeStopwatch(
            StopwatchState(
                accumulatedBeforeStartMillis = -5,
                lapEndMillis = listOf(-10, 20),
                status = StopwatchState.Status.PAUSED,
            ),
        )
        assertEquals("1|PAUSED||0|0,20", encoded)

        val decoded = StateCodec.decodeStopwatch("1|RUNNING|500|100|300,abc,-5,200")
        assertEquals(StopwatchState.Status.RUNNING, decoded.status)
        assertEquals(500L, decoded.startedAtElapsedMillis)
        assertEquals(100L, decoded.accumulatedBeforeStartMillis)
        assertEquals(listOf(200L, 300L), decoded.lapEndMillis)
    }

    @Test
    fun `stopwatch decode normalises idle paused and broken records`() {
        assertEquals(StopwatchState(), StateCodec.decodeStopwatch("1|IDLE|500|100|200"))
        val paused = StateCodec.decodeStopwatch("1|PAUSED|999|100|")
        assertEquals(StopwatchState.Status.PAUSED, paused.status)
        assertEquals(null, paused.startedAtElapsedMillis)
        assertEquals(100L, paused.accumulatedBeforeStartMillis)
        assertTrue(paused.lapEndMillis.isEmpty())

        assertEquals(StopwatchState(), StateCodec.decodeStopwatch("1|UNKNOWN|1|0|"))
        assertEquals(StopwatchState(), StateCodec.decodeStopwatch("2|PAUSED||1|"))
        assertEquals(StopwatchState(), StateCodec.decodeStopwatch("1|PAUSED||1"))
        assertEquals(StopwatchState(), StateCodec.decodeStopwatch("   "))
    }

    @Test
    fun `stopwatch decode treats a negative start timestamp as missing and pauses`() {
        val decoded = StateCodec.decodeStopwatch("1|RUNNING|-5|100|200")
        assertEquals(StopwatchState.Status.PAUSED, decoded.status)
        assertEquals(null, decoded.startedAtElapsedMillis)
        assertEquals(100L, decoded.accumulatedBeforeStartMillis)
        assertEquals(listOf(200L), decoded.lapEndMillis)
    }

    @Test
    fun `timer decoding keeps the first duplicate id and skips short or unknown lines`() {
        val raw = listOf(
            "2|1|甲|5000|||IDLE",
            "2|1|乙|6000|||IDLE",
            "3|2|未来版本|5000|||IDLE",
            "2|3|缺字段|5000||IDLE",
            "1|4|1000",
            "2|5|可用|6000|||IDLE",
        ).joinToString("\n")
        val timers = StateCodec.decodeTimers(raw)
        assertEquals(listOf(1L, 5L), timers.map { it.id })
        assertEquals("甲", timers.first().label)
        assertEquals(5_000L, timers.first().state.durationMillis)
    }

    @Test
    fun `timer decoding clamps durations and normalises every status`() {
        val raw = listOf(
            "2|1|负数|-5|||IDLE",
            "2|2|暂停|10000|99999||PAUSED",
            "2|3|暂停负|10000||-3|PAUSED",
            "2|4|运行无截止|8000|||RUNNING",
            "2|5|运行|8000|90000||RUNNING",
            "2|6|完成|8000|99999|5000|FINISHED",
            "2|7|空闲带值|8000|99999|5000|IDLE",
        ).joinToString("\n")
        val byId = StateCodec.decodeTimers(raw).associateBy { it.id }
        assertEquals(CountdownState(durationMillis = 0), byId.getValue(1).state)

        val paused = byId.getValue(2).state
        assertEquals(CountdownState.Status.PAUSED, paused.status)
        assertEquals(10_000L, paused.remainingWhenPausedMillis)
        assertEquals(null, paused.endAtMillis)
        assertEquals(0L, byId.getValue(3).state.remainingWhenPausedMillis)

        assertEquals(CountdownState.Status.PAUSED, byId.getValue(4).state.status)
        assertEquals(8_000L, byId.getValue(4).state.remainingWhenPausedMillis)
        assertEquals(null, byId.getValue(4).state.endAtMillis)

        val running = byId.getValue(5).state
        assertEquals(CountdownState.Status.RUNNING, running.status)
        assertEquals(90_000L, running.endAtMillis)

        val finished = byId.getValue(6).state
        assertEquals(CountdownState.Status.FINISHED, finished.status)
        assertEquals(null, finished.endAtMillis)
        assertEquals(0L, finished.remainingWhenPausedMillis)

        assertEquals(CountdownState(durationMillis = 8_000), byId.getValue(7).state)
    }

    @Test
    fun `alarm decoding keeps the first duplicate id handles masks and skips bad versions`() {
        val raw = listOf(
            "1|1|6|0|第一|0|1",
            "1|1|7|0|重复|0|1",
            "1|2|6|0|全部|127|1",
            "1|3|6|0|无位|128|1",
            "2|4|6|0|x|1|1|1|bell|off|0|1|2",
            "3|5|6|0|x|0|1",
            "2|6|bad|0|x|0|1|1|bell|off|0|1|2",
        ).joinToString("\n")
        val alarms = StateCodec.decodeAlarms(raw)
        assertEquals(listOf(1L, 2L, 3L, 4L), alarms.map { it.id })
        assertEquals("第一", alarms.first().label)
        assertEquals(DayOfWeek.entries.toSet(), alarms.first { it.id == 2L }.repeatDays)
        assertTrue(alarms.first { it.id == 3L }.repeatDays.isEmpty())

        val full = alarms.first { it.id == 4L }
        assertEquals(DayOfWeek.MONDAY, full.repeatDays.single())
        assertTrue(full.skipHolidays)
        assertEquals(AlarmRingtone.BELL, full.ringtone)
        assertEquals(VibrateMode.OFF, full.vibrate)
        assertEquals(false, full.snoozeEnabled)
        assertEquals(1, full.snoozeIntervalMinutes)
        assertEquals(2, full.snoozeMaxCount)
    }

    @Test
    fun `v2 alarm with missing trailing fields falls back to v1 defaults and bad snooze strings use defaults`() {
        val short = StateCodec.decodeAlarms("2|4|6|0|x|0|1|1|custom|strong|0|1").single()
        assertEquals(Alarm(hour = 6, minute = 0, label = "x"), short.copy(id = 0))

        val badSnooze = StateCodec.decodeAlarms("2|5|6|0|x|0|1|0|bell|off|0|abc|zzz").single()
        assertEquals(5, badSnooze.snoozeIntervalMinutes)
        assertEquals(3, badSnooze.snoozeMaxCount)
    }

    @Test
    fun `labels with separators newlines backslashes and unknown escapes round trip safely`() {
        val alarm = Alarm(id = 1, hour = 7, minute = 30, label = "a\\b|c\nd\re")
        val encoded = StateCodec.encodeAlarms(listOf(alarm))
        assertTrue(encoded.contains("\\p"))
        assertTrue(encoded.contains("\\n"))
        assertTrue(encoded.contains("\\r"))
        assertEquals(alarm, StateCodec.decodeAlarms(encoded).single())

        assertEquals("aqb", StateCodec.decodeAlarms("2|1|7|30|a\\qb|0|1|0|morning|default|1|5|3").single().label)
        assertEquals("end\\", StateCodec.decodeAlarms(StateCodec.encodeAlarms(listOf(alarm.copy(label = "end\\")))).single().label)

        val preset = TimerPreset(id = 1, name = "  x|y\n\\  ", durationMillis = 1_000)
        val decodedPreset = StateCodec.decodePresets(StateCodec.encodePresets(listOf(preset))).single()
        assertEquals("x|y\n\\", decodedPreset.name)
    }

    @Test
    fun `presets keep the first duplicate id and skip bad lines`() {
        val raw = listOf(
            "1|1|甲|1000",
            "1|1|乙|2000",
            "1|2|零时长|0",
            "1|3|负时长|-5",
            "1|4|   |1000",
            "1|5|缺字段",
            "garbage",
            "1|6|可用|60000",
        ).joinToString("\n")
        val presets = StateCodec.decodePresets(raw)
        assertEquals(listOf(1L, 6L), presets.map { it.id })
        assertEquals("甲", presets.first().name)
    }

    @Test
    fun `settings accept every supported ring duration and reject wrong versions or empty fields`() {
        ClockSettings.RING_DURATION_OPTIONS.forEach { minutes ->
            val settings = ClockSettings(ringDurationMinutes = minutes)
            assertEquals(settings, StateCodec.decodeSettings(StateCodec.encodeSettings(settings)))
        }
        assertEquals(
            ClockSettings(),
            StateCodec.decodeSettings(StateCodec.encodeSettings(ClockSettings(ringDurationMinutes = 999))),
        )
        assertEquals(ClockSettings(), StateCodec.decodeSettings("2|5|button|morning|1|1"))
        assertEquals(ClockSettings(), StateCodec.decodeSettings("1|5|button|morning|1"))

        DismissMode.entries.forEach { mode ->
            val settings = ClockSettings(dismissMode = mode)
            assertEquals(mode, StateCodec.decodeSettings(StateCodec.encodeSettings(settings)).dismissMode)
        }
        AlarmRingtone.entries.forEach { ringtone ->
            val settings = ClockSettings(defaultRingtone = ringtone)
            assertEquals(ringtone, StateCodec.decodeSettings(StateCodec.encodeSettings(settings)).defaultRingtone)
        }
        val flags = StateCodec.decodeSettings("1|1|button|morning|0|1")
        assertEquals(false, flags.upcomingNotifyEnabled)
        assertEquals(true, flags.fadeInEnabled)
    }
}
