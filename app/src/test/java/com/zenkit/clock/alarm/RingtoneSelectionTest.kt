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
import java.nio.file.Files
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RingtoneSelectionTest {
    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val time = FakeTimeSource(nowMillis = 1_790_000_000_000L)
    private val scheduler = FakeAlarmScheduler()
    private val systemUri = "content://media/internal/audio/media/42"

    private fun tempDir(): File = Files.createTempDirectory("clock-ringtone-uri").toFile()

    @Test
    fun `system ringtone key round trips through codec and ring alert resolves system default`() {
        assertEquals(AlarmRingtone.SYSTEM, AlarmRingtone.fromKey("system"))
        val settings = ClockSettings(defaultRingtone = AlarmRingtone.SYSTEM)
        val decodedSettings = StateCodec.decodeSettings(StateCodec.encodeSettings(settings))
        assertEquals(AlarmRingtone.SYSTEM, decodedSettings.defaultRingtone)

        val systemAlarm = Alarm(id = 1, hour = 7, minute = 0, ringtone = AlarmRingtone.SYSTEM)
        val decodedAlarms = StateCodec.decodeAlarms(StateCodec.encodeAlarms(listOf(systemAlarm)))
        assertEquals(AlarmRingtone.SYSTEM, decodedAlarms.single().ringtone)

        val followingAlarm = Alarm(id = 2, hour = 8, minute = 0, ringtone = AlarmRingtone.DEFAULT)
        assertEquals(AlarmRingtone.SYSTEM, RingAlert.fromAlarm(followingAlarm, settings).ringtone)
        assertEquals(AlarmRingtone.SYSTEM, RingAlert.fromAlarm(systemAlarm, ClockSettings()).ringtone)
    }

    @Test
    fun `selecting a system ringtone persists uri and name across view model recreation`() {
        val store = InMemoryKeyValueStore()
        val repository = ClockRepository(store)
        val viewModel = AlarmViewModel(repository, time, scheduler, zone)
        assertNull(viewModel.systemRingtoneUri.value)
        assertNull(viewModel.systemRingtoneName.value)

        assertTrue(viewModel.selectSystemRingtone(systemUri, "  清晨闹钟  "))
        assertEquals(systemUri, viewModel.systemRingtoneUri.value)
        assertEquals("清晨闹钟", viewModel.systemRingtoneName.value)
        assertEquals(systemUri, repository.loadSystemRingtoneUri())
        assertEquals("清晨闹钟", repository.loadSystemRingtoneName())

        val recreated = AlarmViewModel(ClockRepository(store), time, scheduler, zone)
        assertEquals(systemUri, recreated.systemRingtoneUri.value)
        assertEquals("清晨闹钟", recreated.systemRingtoneName.value)
    }

    @Test
    fun `selecting a system ringtone rejects blank or unavailable uris and falls back to a default name`() {
        val viewModel = AlarmViewModel(ClockRepository(InMemoryKeyValueStore()), time, scheduler, zone)

        assertFalse(viewModel.selectSystemRingtone("   ", "清晨"))
        assertNull(viewModel.systemRingtoneUri.value)

        assertTrue(viewModel.selectSystemRingtone(systemUri, "   "))
        assertEquals(AlarmRingtone.SYSTEM, AlarmRingtone.fromKey("system"))
        assertEquals("系统铃声", viewModel.systemRingtoneName.value)

        val rejecting = AlarmViewModel(
            ClockRepository(InMemoryKeyValueStore()),
            time,
            scheduler,
            zone,
            uriAvailable = { false },
        )
        assertFalse(rejecting.selectSystemRingtone(systemUri, "清晨"))
        assertNull(rejecting.systemRingtoneUri.value)
    }

    @Test
    fun `removing the system ringtone clears storage and resets settings and alarms`() {
        val repository = ClockRepository(InMemoryKeyValueStore())
        val viewModel = AlarmViewModel(repository, time, scheduler, zone)
        assertTrue(viewModel.selectSystemRingtone(systemUri, "清晨"))
        viewModel.updateSettings(viewModel.settings.value.copy(defaultRingtone = AlarmRingtone.SYSTEM))
        val saved = viewModel.saveAlarm(Alarm(hour = 7, minute = 30, ringtone = AlarmRingtone.SYSTEM))

        viewModel.removeSystemRingtone()

        assertNull(viewModel.systemRingtoneUri.value)
        assertNull(viewModel.systemRingtoneName.value)
        assertNull(repository.loadSystemRingtoneUri())
        assertNull(repository.loadSystemRingtoneName())
        assertEquals(AlarmRingtone.MORNING, viewModel.settings.value.defaultRingtone)
        assertEquals(AlarmRingtone.DEFAULT, viewModel.alarms.value.single { it.id == saved.id }.ringtone)
        assertEquals(AlarmRingtone.MORNING, repository.loadSettings().defaultRingtone)
        assertEquals(AlarmRingtone.DEFAULT, repository.loadAlarms().single().ringtone)
    }

    @Test
    fun `stored system and custom uri references are sanitized when the uri is no longer readable`() {
        val repository = ClockRepository(InMemoryKeyValueStore())
        repository.saveSettings(ClockSettings(defaultRingtone = AlarmRingtone.SYSTEM))
        repository.saveAlarms(
            listOf(
                Alarm(id = 1, hour = 8, minute = 0, ringtone = AlarmRingtone.SYSTEM),
                Alarm(id = 2, hour = 9, minute = 0, ringtone = AlarmRingtone.CUSTOM),
            ),
        )
        repository.saveSystemRingtone(systemUri, "清晨")
        repository.saveCustomRingtoneUri("content://docs/audio/7")
        repository.saveCustomRingtoneName("晨曲")

        val viewModel = AlarmViewModel(
            repository,
            time,
            scheduler,
            zone,
            uriAvailable = { false },
        )

        assertNull(viewModel.systemRingtoneUri.value)
        assertNull(viewModel.systemRingtoneName.value)
        assertNull(viewModel.customRingtoneUri.value)
        assertNull(viewModel.customRingtoneName.value)
        assertNull(repository.loadSystemRingtoneUri())
        assertNull(repository.loadCustomRingtoneUri())
        assertEquals(AlarmRingtone.MORNING, viewModel.settings.value.defaultRingtone)
        assertEquals(listOf(AlarmRingtone.DEFAULT, AlarmRingtone.DEFAULT), viewModel.alarms.value.map { it.ringtone })
    }

    @Test
    fun `persisted custom ringtone uri round trips and supersedes the legacy private copy`() {
        val dir = tempDir()
        try {
            val store = InMemoryKeyValueStore()
            val repository = ClockRepository(store)
            val legacy = CustomRingtoneStore(File(dir, "ringtones"))
            val viewModel = AlarmViewModel(repository, time, scheduler, zone, customRingtoneStore = legacy)
            assertTrue(viewModel.importCustomRingtone("旧铃声.mp3", ByteArrayInputStream(byteArrayOf(1, 2))))
            assertTrue(legacy.exists())

            val customUri = "content://com.android.providers.media.documents/document/audio%3A9"
            assertTrue(viewModel.setCustomRingtoneUri(customUri, "晨曲.mp3"))

            assertEquals(customUri, viewModel.customRingtoneUri.value)
            assertEquals("晨曲", viewModel.customRingtoneName.value)
            assertEquals(customUri, repository.loadCustomRingtoneUri())
            assertEquals("晨曲", repository.loadCustomRingtoneName())
            assertFalse(legacy.exists())

            val recreated = AlarmViewModel(
                ClockRepository(store),
                time,
                scheduler,
                zone,
                customRingtoneStore = CustomRingtoneStore(File(dir, "ringtones")),
            )
            assertEquals(customUri, recreated.customRingtoneUri.value)
            assertEquals("晨曲", recreated.customRingtoneName.value)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `setCustomRingtoneUri rejects blank or unavailable uris and importing a legacy copy clears the uri`() {
        val dir = tempDir()
        try {
            val repository = ClockRepository(InMemoryKeyValueStore())
            val store = CustomRingtoneStore(File(dir, "ringtones"))
            val viewModel = AlarmViewModel(repository, time, scheduler, zone, customRingtoneStore = store)

            assertFalse(viewModel.setCustomRingtoneUri("   ", "晨曲"))
            assertNull(viewModel.customRingtoneUri.value)

            val customUri = "content://docs/audio/1"
            assertTrue(viewModel.setCustomRingtoneUri(customUri, "晨曲"))
            assertTrue(viewModel.importCustomRingtone("新铃声.mp3", ByteArrayInputStream(byteArrayOf(3, 4))))
            assertNull(viewModel.customRingtoneUri.value)
            assertNull(repository.loadCustomRingtoneUri())
            assertEquals("新铃声", viewModel.customRingtoneName.value)

            val rejecting = AlarmViewModel(
                ClockRepository(InMemoryKeyValueStore()),
                time,
                scheduler,
                zone,
                customRingtoneStore = store,
                uriAvailable = { false },
            )
            assertFalse(rejecting.setCustomRingtoneUri(customUri, "晨曲"))
            assertNull(rejecting.customRingtoneUri.value)
        } finally {
            dir.deleteRecursively()
        }
    }
}
