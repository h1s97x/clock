package com.zenkit.clock.alarm

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.data.StateCodec
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CustomRingtone
import com.zenkit.clock.domain.time.RingAlert
import com.zenkit.clock.domain.time.VibrateMode
import com.zenkit.clock.testing.FakeAlarmScheduler
import com.zenkit.clock.testing.FakeTimeSource
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomRingtoneLibraryTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val time = FakeTimeSource(nowMillis = 1_790_000_000_000L)
    private val scheduler = FakeAlarmScheduler()

    private fun tempDir(): File = Files.createTempDirectory("clock-ringtone-lib").toFile()

    @Test
    fun `v5 alarms round trip custom ringtone id and v4 decodes to null`() {
        val alarm = Alarm(
            id = 9,
            hour = 6,
            minute = 45,
            ringtone = AlarmRingtone.CUSTOM,
            customRingtoneId = 3L,
            vibrate = VibrateMode.RAPID,
        )
        val encoded = StateCodec.encodeAlarms(listOf(alarm))
        assertTrue(encoded.startsWith("5|"))
        assertTrue(encoded.contains("|custom|rapid|"))
        assertTrue(encoded.endsWith("|none|3"))
        assertEquals(listOf(alarm), StateCodec.decodeAlarms(encoded))

        val v4 = "4|2|6|45|x|0|1|0|custom|default|1|5|3|weekly;0;0;0;4;2;||none|"
        val legacy = StateCodec.decodeAlarms(v4).single()
        assertEquals(AlarmRingtone.CUSTOM, legacy.ringtone)
        assertNull(legacy.customRingtoneId)
    }

    @Test
    fun `custom ringtone library codec round trips names and uris and skips malformed lines`() {
        val entries = listOf(
            CustomRingtone(1L, "晨曲|钢琴", "content://com.android.providers.downloads.documents/document/1"),
            CustomRingtone(2L, "闹钟", "private://2"),
        )
        assertEquals(entries, StateCodec.decodeCustomRingtones(StateCodec.encodeCustomRingtones(entries)))
        val raw = listOf(
            "1|1|可用|private://1",
            "1|2||private://2",
            "1|3|缺地址|",
            "1|x|坏|private://4",
            "1|4|重复|private://4",
            "1|4|重复二|private://5",
        ).joinToString("\n")
        assertEquals(listOf(1L, 4L), StateCodec.decodeCustomRingtones(raw).map { it.id })
    }

    @Test
    fun `settings codec keeps fade seconds and old lines use legacy duration`() {
        val settings = ClockSettings(
            ringDurationMinutes = 10,
            dismissMode = com.zenkit.clock.domain.time.DismissMode.VOLUME_KEY,
            defaultRingtone = AlarmRingtone.RANDOM,
            upcomingNotifyEnabled = false,
            fadeInEnabled = true,
            fadeInSeconds = 5,
        )
        assertEquals(settings, StateCodec.decodeSettings(StateCodec.encodeSettings(settings)))
        assertEquals(30, StateCodec.decodeSettings("1|5|button|morning|1|1|30").fadeInSeconds)
        assertEquals(15, StateCodec.decodeSettings("1|5|button|morning|1|1").fadeInSeconds)
        assertEquals(0, StateCodec.decodeSettings("1|5|button|morning|1|0").fadeInSeconds)
        assertEquals(15, StateCodec.decodeSettings("1|5|button|morning|1|1|99").fadeInSeconds)
    }

    @Test
    fun `ring alert forwards custom ringtone id through snooze`() {
        val settings = ClockSettings(defaultRingtone = AlarmRingtone.RANDOM)
        val alarm = Alarm(
            id = 4,
            hour = 7,
            minute = 0,
            ringtone = AlarmRingtone.CUSTOM,
            customRingtoneId = 2L,
            wakeMission = com.zenkit.clock.domain.time.WakeMissionType.TYPING,
        )
        val alert = RingAlert.fromAlarm(alarm, settings)
        assertEquals(2L, alert.customRingtoneId)
        assertEquals(AlarmRingtone.CUSTOM, alert.ringtone)
        assertEquals(2L, alert.afterSnooze().customRingtoneId)
        val following = RingAlert.fromAlarm(alarm.copy(ringtone = AlarmRingtone.DEFAULT), settings)
        assertEquals(AlarmRingtone.RANDOM, following.ringtone)
        assertEquals(2L, following.customRingtoneId)
    }

    @Test
    fun `library imports multiple private tones and caps at eight`() {
        val dir = tempDir()
        try {
            val repository = ClockRepository(InMemoryKeyValueStore())
            val store = CustomRingtoneStore(File(dir, "ringtones"))
            val viewModel = AlarmViewModel(repository, time, scheduler, zone, customRingtoneStore = store)
            repeat(9) { index ->
                assertTrue(
                    viewModel.importCustomRingtone("铃声${index + 1}.mp3", ByteArrayInputStream(byteArrayOf((index + 1).toByte()))),
                )
            }
            val library = viewModel.customRingtones.value
            assertEquals(8, library.size)
            assertEquals((1L..8L).toList(), library.map { it.id })
            assertEquals("铃声1", library.first().name)
            assertEquals("private://1", library.first().uri)
            assertContentEquals(byteArrayOf(1), store.fileFor(1L).readBytes())
            assertEquals(library, repository.loadCustomRingtones())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `removing one library tone resets only alarms pointing at it`() {
        val dir = tempDir()
        try {
            val repository = ClockRepository(InMemoryKeyValueStore())
            val store = CustomRingtoneStore(File(dir, "ringtones"))
            val viewModel = AlarmViewModel(repository, time, scheduler, zone, customRingtoneStore = store)
            assertTrue(viewModel.importCustomRingtone("一", ByteArrayInputStream(byteArrayOf(1))))
            assertTrue(viewModel.importCustomRingtone("二", ByteArrayInputStream(byteArrayOf(2))))
            val firstId = viewModel.customRingtones.value[0].id
            val secondId = viewModel.customRingtones.value[1].id
            val firstAlarm = viewModel.saveAlarm(
                Alarm(hour = 7, minute = 0, ringtone = AlarmRingtone.CUSTOM, customRingtoneId = firstId),
            )
            val secondAlarm = viewModel.saveAlarm(
                Alarm(hour = 8, minute = 0, ringtone = AlarmRingtone.CUSTOM, customRingtoneId = secondId),
            )
            viewModel.removeCustomRingtone(firstId)
            assertEquals(listOf(secondId), viewModel.customRingtones.value.map { it.id })
            assertFalse(store.existsFor(firstId))
            assertTrue(store.existsFor(secondId))
            val firstSaved = viewModel.alarms.value.single { it.id == firstAlarm.id }
            val secondSaved = viewModel.alarms.value.single { it.id == secondAlarm.id }
            assertEquals(AlarmRingtone.DEFAULT, firstSaved.ringtone)
            assertNull(firstSaved.customRingtoneId)
            assertEquals(AlarmRingtone.CUSTOM, secondSaved.ringtone)
            assertEquals(secondId, secondSaved.customRingtoneId)

            viewModel.removeCustomRingtone(secondId)
            assertTrue(viewModel.customRingtones.value.isEmpty())
            assertNull(viewModel.customRingtoneName.value)
            assertEquals(AlarmRingtone.DEFAULT, viewModel.alarms.value.single { it.id == secondAlarm.id }.ringtone)
            val recreated = AlarmViewModel(
                ClockRepository(repository.let { InMemoryKeyValueStore() }),
                time,
                scheduler,
                zone,
                customRingtoneStore = store,
            )
            assertTrue(recreated.customRingtones.value.isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `missing private files are dropped when the view model loads`() {
        val dir = tempDir()
        try {
            val store = CustomRingtoneStore(File(dir, "ringtones"))
            val keyStore = InMemoryKeyValueStore()
            val repository = ClockRepository(keyStore)
            repository.saveCustomRingtones(
                listOf(
                    CustomRingtone(1L, "在", "private://1"),
                    CustomRingtone(2L, "缺", "private://2"),
                    CustomRingtone(3L, "外部", "content://missing.example/3"),
                ),
            )
            assertTrue(store.saveWithId(1L, ByteArrayInputStream(byteArrayOf(1))))
            val viewModel = AlarmViewModel(
                ClockRepository(keyStore),
                time,
                scheduler,
                zone,
                customRingtoneStore = store,
                uriAvailable = { uri -> !uri.contains("missing") },
            )
            assertEquals(listOf(1L), viewModel.customRingtones.value.map { it.id })
            assertEquals(listOf(1L), repository.loadCustomRingtones().map { it.id })
        } finally {
            dir.deleteRecursively()
        }
    }
}
