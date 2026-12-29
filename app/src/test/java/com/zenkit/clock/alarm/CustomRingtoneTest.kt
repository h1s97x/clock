package com.zenkit.clock.alarm

import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.data.InMemoryKeyValueStore
import com.zenkit.clock.data.StateCodec
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.RingAlert
import com.zenkit.clock.testing.FakeAlarmScheduler
import com.zenkit.clock.testing.FakeTimeSource
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomRingtoneTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val time = FakeTimeSource(nowMillis = 1_790_000_000_000L)
    private val scheduler = FakeAlarmScheduler()

    private fun tempDir(): File = Files.createTempDirectory("clock-ringtone").toFile()

    @Test
    fun `custom ringtone store saves replaces and clears the imported audio`() {
        val dir = tempDir()
        try {
            val store = CustomRingtoneStore(File(dir, "ringtones"))
            assertFalse(store.exists())
            assertTrue(store.save(ByteArrayInputStream(byteArrayOf(1, 2, 3))))
            assertTrue(store.exists())
            assertContentEquals(byteArrayOf(1, 2, 3), store.file.readBytes())

            assertTrue(store.save(ByteArrayInputStream(byteArrayOf(9, 8))))
            assertContentEquals(byteArrayOf(9, 8), store.file.readBytes())

            // An empty pick must not wipe a previously imported ringtone.
            assertFalse(store.save(ByteArrayInputStream(ByteArray(0))))
            assertTrue(store.exists())
            assertContentEquals(byteArrayOf(9, 8), store.file.readBytes())

            store.clear()
            assertFalse(store.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `custom ringtone store keeps the previous file and cleans temp files when saving fails`() {
        val dir = tempDir()
        try {
            val store = CustomRingtoneStore(File(dir, "ringtones"))
            assertTrue(store.save(ByteArrayInputStream(byteArrayOf(1, 2, 3))))
            val failing = object : InputStream() {
                private var reads = 0
                override fun read(): Int = if (reads++ < 2) 4 else throw IOException("boom")
            }
            assertFalse(store.save(failing))
            assertContentEquals(byteArrayOf(1, 2, 3), store.file.readBytes())
            assertFalse(File(store.file.parentFile, "custom_ringtone.tmp").exists())
            assertFalse(File(store.file.parentFile, "custom_ringtone.bak").exists())

            assertTrue(store.save(ByteArrayInputStream(byteArrayOf(9))))
            assertContentEquals(byteArrayOf(9), store.file.readBytes())
            assertFalse(File(store.file.parentFile, "custom_ringtone.bak").exists())
            store.clear()
            assertFalse(store.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `display name strips paths and extensions with a Chinese fallback`() {
        assertEquals("晨曲", CustomRingtoneStore.displayNameFrom("晨曲.mp3"))
        assertEquals("my alarm", CustomRingtoneStore.displayNameFrom("/Music/my alarm.m4a"))
        assertEquals("无扩展名", CustomRingtoneStore.displayNameFrom("无扩展名"))
        assertEquals("自定义铃声", CustomRingtoneStore.displayNameFrom(null))
        assertEquals("自定义铃声", CustomRingtoneStore.displayNameFrom("   "))
        assertEquals("自定义铃声", CustomRingtoneStore.displayNameFrom(".mp3"))
        assertEquals(40, CustomRingtoneStore.displayNameFrom("a".repeat(60)).length)
    }

    @Test
    fun `importing a custom ringtone persists the name and audio across view model recreation`() {
        val dir = tempDir()
        try {
            val keyStore = InMemoryKeyValueStore()
            val repository = ClockRepository(keyStore)
            val viewModel = AlarmViewModel(
                repository,
                time,
                scheduler,
                zone,
                customRingtoneStore = CustomRingtoneStore(File(dir, "ringtones")),
            )
            assertNull(viewModel.customRingtoneName.value)

            assertFalse(viewModel.importCustomRingtone("晨曲.mp3", ByteArrayInputStream(ByteArray(0))))
            assertNull(viewModel.customRingtoneName.value)

            assertTrue(viewModel.importCustomRingtone("晨曲.mp3", ByteArrayInputStream(byteArrayOf(4, 5, 6))))
            assertEquals("晨曲", viewModel.customRingtoneName.value)

            val recreated = AlarmViewModel(
                ClockRepository(keyStore),
                time,
                scheduler,
                zone,
                customRingtoneStore = CustomRingtoneStore(File(dir, "ringtones")),
            )
            assertEquals("晨曲", recreated.customRingtoneName.value)
            val file = CustomRingtoneStore(File(dir, "ringtones")).file
            assertContentEquals(byteArrayOf(4, 5, 6), file.readBytes())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `import fails when the custom ringtone store is not available`() {
        val viewModel = AlarmViewModel(ClockRepository(InMemoryKeyValueStore()), time, scheduler, zone)
        assertFalse(viewModel.importCustomRingtone("晨曲.mp3", ByteArrayInputStream(byteArrayOf(1))))
        assertNull(viewModel.customRingtoneName.value)
    }

    @Test
    fun `removing the custom ringtone resets settings and alarms that referenced it`() {
        val dir = tempDir()
        try {
            val repository = ClockRepository(InMemoryKeyValueStore())
            val store = CustomRingtoneStore(File(dir, "ringtones"))
            val viewModel = AlarmViewModel(repository, time, scheduler, zone, customRingtoneStore = store)
            assertTrue(viewModel.importCustomRingtone("晨曲.mp3", ByteArrayInputStream(byteArrayOf(7, 7))))
            viewModel.updateSettings(viewModel.settings.value.copy(defaultRingtone = AlarmRingtone.CUSTOM))
            val saved = viewModel.saveAlarm(Alarm(hour = 7, minute = 30, ringtone = AlarmRingtone.CUSTOM))

            viewModel.removeCustomRingtone()

            assertNull(viewModel.customRingtoneName.value)
            assertFalse(store.exists())
            assertEquals(AlarmRingtone.MORNING, viewModel.settings.value.defaultRingtone)
            assertEquals(AlarmRingtone.DEFAULT, viewModel.alarms.value.single { it.id == saved.id }.ringtone)
            assertEquals(AlarmRingtone.MORNING, repository.loadSettings().defaultRingtone)
            assertEquals(AlarmRingtone.DEFAULT, repository.loadAlarms().single().ringtone)
            assertNull(repository.loadCustomRingtoneName())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `stored custom ringtone references are sanitized when the audio file is missing`() {
        val dir = tempDir()
        try {
            val repository = ClockRepository(InMemoryKeyValueStore())
            repository.saveSettings(ClockSettings(defaultRingtone = AlarmRingtone.CUSTOM))
            repository.saveAlarms(listOf(Alarm(id = 1, hour = 8, minute = 0, ringtone = AlarmRingtone.CUSTOM)))

            val viewModel = AlarmViewModel(
                repository,
                time,
                scheduler,
                zone,
                customRingtoneStore = CustomRingtoneStore(File(dir, "missing")),
            )

            assertNull(viewModel.customRingtoneName.value)
            assertEquals(AlarmRingtone.MORNING, viewModel.settings.value.defaultRingtone)
            assertEquals(AlarmRingtone.DEFAULT, viewModel.alarms.value.single().ringtone)
            assertEquals(AlarmRingtone.MORNING, repository.loadSettings().defaultRingtone)
            assertEquals(AlarmRingtone.DEFAULT, repository.loadAlarms().single().ringtone)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `custom ringtone key round trips through codec and ring alert resolves default`() {
        assertEquals(AlarmRingtone.CUSTOM, AlarmRingtone.fromKey("custom"))
        val settings = ClockSettings(defaultRingtone = AlarmRingtone.CUSTOM)
        val decodedSettings = StateCodec.decodeSettings(StateCodec.encodeSettings(settings))
        assertEquals(AlarmRingtone.CUSTOM, decodedSettings.defaultRingtone)

        val customAlarm = Alarm(id = 1, hour = 7, minute = 0, ringtone = AlarmRingtone.CUSTOM)
        val decodedAlarms = StateCodec.decodeAlarms(StateCodec.encodeAlarms(listOf(customAlarm)))
        assertEquals(AlarmRingtone.CUSTOM, decodedAlarms.single().ringtone)

        val followingAlarm = Alarm(id = 2, hour = 8, minute = 0, ringtone = AlarmRingtone.DEFAULT)
        assertEquals(AlarmRingtone.CUSTOM, RingAlert.fromAlarm(followingAlarm, settings).ringtone)
        assertEquals(AlarmRingtone.CUSTOM, RingAlert.fromAlarm(customAlarm, ClockSettings()).ringtone)
    }
}
