package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CustomRingtone
import com.zenkit.clock.domain.time.TimerPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClockRepositoryBackupTest {
    private class BatchRecordingStore : KeyValueStore {
        val values = mutableMapOf<String, String>()
        var putAllCalls = 0
        var putStringCalls = 0

        override fun getString(key: String): String? = values[key]

        override fun putString(key: String, value: String) {
            putStringCalls += 1
            values[key] = value
        }

        override fun putAll(values: Map<String, String>) {
            putAllCalls += 1
            this.values.putAll(values)
        }
    }

    @Test
    fun `export then import replaces all covered data in one batch`() {
        val store = BatchRecordingStore()
        val repository = ClockRepository(store)
        repository.saveAlarms(
            listOf(Alarm(id = 1, hour = 7, minute = 15, label = "上班", ringtone = AlarmRingtone.BELL)),
        )
        repository.saveTimers(emptyList())
        repository.savePresets(listOf(TimerPreset(id = 2, name = "午睡", durationMillis = 1_800_000L)))
        repository.saveWorldZoneIds(listOf("Asia/Tokyo", "Europe/London"))
        repository.saveWorldBaseZoneId("Asia/Shanghai")
        repository.saveSettings(ClockSettings(ringDurationMinutes = 10, defaultRingtone = AlarmRingtone.RANDOM))
        repository.saveCustomRingtones(listOf(CustomRingtone(id = 1, name = "闹钟", uri = "content://demo/1")))
        repository.saveCustomRingtoneUri("content://demo/legacy")
        repository.saveCustomRingtoneName("旧铃声")
        repository.saveSystemRingtone("content://demo/sys", "系统")
        val backup = repository.exportBackup()

        repository.saveAlarms(emptyList())
        repository.savePresets(emptyList())
        repository.saveWorldZoneIds(listOf("America/New_York"))
        repository.saveWorldBaseZoneId(null)
        repository.saveSettings(ClockSettings())
        repository.saveCustomRingtones(emptyList())
        repository.saveCustomRingtoneUri(null)
        repository.saveSystemRingtone(null, null)

        assertTrue(repository.importBackup(backup))
        assertEquals(1, store.putAllCalls)
        assertEquals(
            listOf(Alarm(id = 1, hour = 7, minute = 15, label = "上班", ringtone = AlarmRingtone.BELL)),
            repository.loadAlarms(),
        )
        assertEquals(listOf("Asia/Tokyo", "Europe/London"), repository.loadWorldZoneIds())
        assertEquals("Asia/Shanghai", repository.loadWorldBaseZoneId())
        assertEquals(10, repository.loadSettings().ringDurationMinutes)
        assertEquals(AlarmRingtone.RANDOM, repository.loadSettings().defaultRingtone)
        assertEquals(listOf(CustomRingtone(id = 1, name = "闹钟", uri = "content://demo/1")), repository.loadCustomRingtones())
        assertEquals("content://demo/legacy", repository.loadCustomRingtoneUri())
        assertEquals("旧铃声", repository.loadCustomRingtoneName())
        assertEquals("content://demo/sys", repository.loadSystemRingtoneUri())
        assertEquals("系统", repository.loadSystemRingtoneName())
    }

    @Test
    fun `invalid backup returns false without touching stored data`() {
        val store = BatchRecordingStore()
        val repository = ClockRepository(store)
        repository.saveAlarms(listOf(Alarm(id = 5, hour = 8, minute = 0, label = "保留")))
        val before = store.values.toMap()

        assertFalse(repository.importBackup("broken"))
        assertFalse(repository.importBackup(BackupCodec.MAGIC + "\nversion=1\n[alarms]\n"))
        assertEquals(before, store.values)
        assertEquals(0, store.putAllCalls)
        assertEquals(5L, repository.loadAlarms().single().id)
    }

    @Test
    fun `import canonicalizes zones and drops unknown base zone`() {
        val repository = ClockRepository(InMemoryKeyValueStore())
        val raw = BackupCodec.encode(
            BackupSnapshot(
                worldZoneIds = listOf("Asia/Tokyo", "Unknown/Zone"),
                worldBaseZoneId = "Bogus/Zone",
            ),
        )
        assertTrue(repository.importBackup(raw))
        assertEquals(listOf("Asia/Tokyo"), repository.loadWorldZoneIds())
        assertEquals(null, repository.loadWorldBaseZoneId())
        assertTrue(storeIsCleanAfterEmptyBackup(repository))
    }

    private fun storeIsCleanAfterEmptyBackup(repository: ClockRepository): Boolean {
        val empty = BackupCodec.encode(BackupSnapshot())
        return repository.importBackup(empty) && repository.loadAlarms().isEmpty() && repository.loadTimers().isEmpty()
    }
}
