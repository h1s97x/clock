package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.CustomRingtone
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.domain.time.SchedulePattern
import com.zenkit.clock.domain.time.ScheduleRule
import com.zenkit.clock.domain.time.ThemeMode
import com.zenkit.clock.domain.time.TimerPreset
import com.zenkit.clock.domain.time.VibrateMode
import com.zenkit.clock.domain.time.WakeMissionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackupCodecTest {
    private fun sampleSnapshot(): BackupSnapshot = BackupSnapshot(
        alarms = listOf(
            Alarm(
                id = 4,
                hour = 6,
                minute = 30,
                label = "晨跑|测试\n带换行",
                repeatDays = Alarms.WORKDAYS,
                enabled = true,
                skipHolidays = true,
                ringtone = AlarmRingtone.CUSTOM,
                vibrate = VibrateMode.RAPID,
                snoozeEnabled = true,
                snoozeIntervalMinutes = 10,
                snoozeMaxCount = 5,
                rule = ScheduleRule(
                    pattern = SchedulePattern.CYCLE,
                    anchorEpochDay = 20_000L,
                    cycleLengthDays = 4,
                    cycleWorkDays = 2,
                ),
                skipNextEpochDay = 20_005L,
                wakeMission = WakeMissionType.MATH_HARD,
                customRingtoneId = 9L,
            ),
        ),
        timers = listOf(
            CountdownTimer(
                id = 2,
                label = "蒸蛋|十分钟",
                state = CountdownState(
                    durationMillis = 600_000L,
                    endAtMillis = 1_800_000_000_000L,
                    status = CountdownState.Status.RUNNING,
                ),
            ),
        ),
        presets = listOf(TimerPreset(id = 3, name = "面膜", durationMillis = 900_000L)),
        worldZoneIds = listOf("Asia/Tokyo", "America/New_York"),
        worldBaseZoneId = "Asia/Shanghai",
        settings = ClockSettings(
            ringDurationMinutes = 10,
            dismissMode = DismissMode.SHAKE,
            defaultRingtone = AlarmRingtone.RANDOM,
            upcomingNotifyEnabled = false,
            fadeInEnabled = true,
            fadeInSeconds = 30,
            themeMode = ThemeMode.DARK,
            dynamicColor = true,
            pureBlack = true,
        ),
        customRingtones = listOf(CustomRingtone(id = 9, name = "我的|铃声", uri = "content://docs/ringtone%201")),
        legacyCustomRingtoneUri = "content://docs/legacy",
        legacyCustomRingtoneName = "旧铃声",
        systemRingtoneUri = "content://settings/ringtone",
        systemRingtoneName = "系统铃声",
    )

    @Test
    fun `backup envelope round trips every covered data type`() {
        val snapshot = sampleSnapshot()
        val raw = BackupCodec.encode(snapshot)
        assertTrue(raw.startsWith(BackupCodec.MAGIC))
        assertTrue(raw.contains("version=1"))
        assertTrue(raw.contains("[alarms]"))
        assertTrue(raw.contains("[world]"))
        assertEquals(snapshot, BackupCodec.decode(raw))
    }

    @Test
    fun `decode accepts BOM and CRLF line endings`() {
        val raw = "\uFEFF" + BackupCodec.encode(sampleSnapshot()).replace("\n", "\r\n")
        assertEquals(sampleSnapshot(), BackupCodec.decode(raw))
    }

    @Test
    fun `decode rejects missing envelope version or core sections`() {
        assertNull(BackupCodec.decode(null))
        assertNull(BackupCodec.decode(""))
        assertNull(BackupCodec.decode("not a backup"))
        assertNull(BackupCodec.decode(BackupCodec.encode(sampleSnapshot()).replace("version=1", "version=99")))

        val withoutSettings = BackupCodec.encode(sampleSnapshot())
            .substringBefore("[settings]") + "[about]\nignored"
        assertNull(BackupCodec.decode(withoutSettings))
    }

    @Test
    fun `invalid zones and malformed records degrade gracefully without failing the envelope`() {
        val raw = listOf(
            BackupCodec.MAGIC,
            "version=1",
            "[alarms]",
            "5|1|7|0|有效|0|1|0|morning|default|1|5|3|weekly;0;0;0;0;0;|none|",
            "bad alarm line",
            "[timers]",
            "bad timer line",
            "[world]",
            "Mars/Olympus",
            "Asia/Tokyo",
            "Asia/Tokyo",
            "[base]",
            "Nowhere/City",
            "[settings]",
            "1|5|button|morning|1|1|15",
            "[ringtones]",
            "1|2|坏行",
        ).joinToString("\n")
        val decoded = assertNotNull(BackupCodec.decode(raw))
        assertEquals(listOf(1L), decoded.alarms.map { it.id })
        assertTrue(decoded.timers.isEmpty())
        assertEquals(listOf("Asia/Tokyo"), decoded.worldZoneIds)
        assertNull(decoded.worldBaseZoneId)
        assertTrue(decoded.customRingtones.isEmpty())
    }
}
