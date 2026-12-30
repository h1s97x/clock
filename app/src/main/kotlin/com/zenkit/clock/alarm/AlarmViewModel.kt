package com.zenkit.clock.alarm

import androidx.lifecycle.ViewModel
import com.zenkit.clock.data.ClockRepository
import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.Alarms
import com.zenkit.clock.domain.time.ChinaHolidays
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CustomRingtone
import com.zenkit.clock.domain.time.HolidayCalendar
import com.zenkit.clock.domain.time.HolidayDataFormat
import com.zenkit.clock.domain.time.HolidayDataInfo
import com.zenkit.clock.domain.time.StoredIds
import com.zenkit.clock.domain.time.TimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.InputStream
import java.time.Instant
import java.time.ZoneId

class AlarmViewModel(
    private val repository: ClockRepository,
    private val timeSource: TimeSource,
    private val scheduler: AlarmScheduler,
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val calendarProvider: () -> HolidayCalendar = { ChinaHolidays.calendar },
    private val customRingtoneStore: CustomRingtoneStore? = null,
    /** Validates a persisted content URI; defaults to always readable for tests / JVM. */
    private val uriAvailable: (String) -> Boolean = { true },
) : ViewModel() {
    private val _alarms = MutableStateFlow(repository.loadAlarms())
    val alarms: StateFlow<List<Alarm>> = _alarms.asStateFlow()

    private val _settings = MutableStateFlow(repository.loadSettings())
    val settings: StateFlow<ClockSettings> = _settings.asStateFlow()

    private val _customRingtoneUri = MutableStateFlow(currentCustomRingtoneUri())

    /** Persisted SAF URI of the picked custom ringtone, or null when using legacy private storage / none. */
    val customRingtoneUri: StateFlow<String?> = _customRingtoneUri.asStateFlow()

    private val _customRingtoneName = MutableStateFlow(currentCustomRingtoneName())

    /** Display name of the imported custom ringtone, or null when no custom ringtone is available. */
    val customRingtoneName: StateFlow<String?> = _customRingtoneName.asStateFlow()

    private val _customRingtones = MutableStateFlow(
        normalizeCustomRingtoneLibrary(repository.loadCustomRingtones()),
    )

    /** Multi-tone custom ringtone library (capped at [MAX_CUSTOM_RINGTONES]). */
    val customRingtones: StateFlow<List<CustomRingtone>> = _customRingtones.asStateFlow()

    private val _systemRingtoneUri = MutableStateFlow(currentSystemRingtoneUri())

    /** URI of the selected system ringtone, or null when none is selected / still available. */
    val systemRingtoneUri: StateFlow<String?> = _systemRingtoneUri.asStateFlow()

    private val _systemRingtoneName = MutableStateFlow(currentSystemRingtoneName())

    /** Display name of the selected system ringtone, or null when none is available. */
    val systemRingtoneName: StateFlow<String?> = _systemRingtoneName.asStateFlow()

    private val _holidayData = MutableStateFlow(HolidayDataInfo.from(ChinaHolidays.builtin, null))
    val holidayData: StateFlow<HolidayDataInfo> = _holidayData.asStateFlow()

    init {
        syncHolidayDataFromRepository()
        normalizeMissingCustomRingtone()
        normalizeMissingCustomRingtoneIds()
        normalizeMissingSystemRingtone()
    }

    private fun normalizeCustomRingtoneLibrary(entries: List<CustomRingtone>): List<CustomRingtone> {
        val store = customRingtoneStore
        val filtered = entries.filter { entry ->
            if (entry.uri.startsWith(CustomRingtoneStore.PRIVATE_URI_PREFIX)) {
                store != null && store.existsFor(entry.id)
            } else {
                uriAvailable(entry.uri)
            }
        }.take(MAX_CUSTOM_RINGTONES)
        if (filtered != entries) repository.saveCustomRingtones(filtered)
        return filtered
    }

    private fun normalizeMissingCustomRingtoneIds() {
        val ids = _customRingtones.value.map { it.id }.toSet()
        if (_alarms.value.none { it.ringtone == AlarmRingtone.CUSTOM && it.customRingtoneId != null && it.customRingtoneId !in ids }) {
            return
        }
        update(
            _alarms.value.map {
                if (it.ringtone == AlarmRingtone.CUSTOM && it.customRingtoneId != null && it.customRingtoneId !in ids) {
                    it.copy(ringtone = AlarmRingtone.DEFAULT, customRingtoneId = null)
                } else {
                    it
                }
            },
        )
    }

    /** Restores the imported holiday override (if any) so alarm triggers match the persisted data. */
    private fun syncHolidayDataFromRepository() {
        val parsed = repository.loadCustomHolidayCalendar()
        ChinaHolidays.setCustomCalendar(parsed)
        val customName = if (parsed != null) {
            repository.loadCustomHolidayName() ?: HolidayDataFormat.DEFAULT_DISPLAY_NAME
        } else {
            null
        }
        _holidayData.value = HolidayDataInfo.from(calendarProvider(), customName)
    }

    private fun currentCustomRingtoneUri(): String? {
        val uri = repository.loadCustomRingtoneUri() ?: return null
        return uri.takeIf { uriAvailable(it) }
    }

    private fun currentCustomRingtoneName(): String? {
        if (currentCustomRingtoneUri() != null) {
            return repository.loadCustomRingtoneName() ?: CustomRingtoneStore.DEFAULT_DISPLAY_NAME
        }
        val store = customRingtoneStore ?: return null
        if (!store.exists()) return null
        return repository.loadCustomRingtoneName() ?: CustomRingtoneStore.DEFAULT_DISPLAY_NAME
    }

    private fun currentSystemRingtoneUri(): String? {
        val uri = repository.loadSystemRingtoneUri() ?: return null
        return uri.takeIf { uriAvailable(it) }
    }

    private fun currentSystemRingtoneName(): String? {
        if (currentSystemRingtoneUri() == null) return null
        return repository.loadSystemRingtoneName() ?: DEFAULT_SYSTEM_RINGTONE_NAME
    }

    /** Drops references to the custom ringtone when its file / persisted URI is gone. */
    private fun normalizeMissingCustomRingtone() {
        if (_customRingtoneName.value != null || _customRingtones.value.isNotEmpty()) return
        if (repository.loadCustomRingtoneUri() != null) {
            repository.saveCustomRingtoneUri(null)
            _customRingtoneUri.value = null
        }
        resetCustomRingtoneReferences()
    }

    /** Drops references to a system ringtone whose URI is no longer readable (e.g. sound removed). */
    private fun normalizeMissingSystemRingtone() {
        if (_systemRingtoneName.value != null) return
        if (repository.loadSystemRingtoneUri() != null) {
            repository.saveSystemRingtone(null, null)
            _systemRingtoneUri.value = null
        }
        resetSystemRingtoneReferences()
    }

    private fun resetCustomRingtoneReferences() {
        if (_settings.value.defaultRingtone == AlarmRingtone.CUSTOM) {
            val next = _settings.value.copy(defaultRingtone = AlarmRingtone.MORNING)
            _settings.value = next
            repository.saveSettings(next)
        }
        if (_alarms.value.any { it.ringtone == AlarmRingtone.CUSTOM }) {
            update(
                _alarms.value.map {
                    if (it.ringtone == AlarmRingtone.CUSTOM) {
                        it.copy(ringtone = AlarmRingtone.DEFAULT, customRingtoneId = null)
                    } else {
                        it
                    }
                },
            )
        }
    }

    private fun resetSystemRingtoneReferences() {
        if (_settings.value.defaultRingtone == AlarmRingtone.SYSTEM) {
            val next = _settings.value.copy(defaultRingtone = AlarmRingtone.MORNING)
            _settings.value = next
            repository.saveSettings(next)
        }
        if (_alarms.value.any { it.ringtone == AlarmRingtone.SYSTEM }) {
            update(
                _alarms.value.map {
                    if (it.ringtone == AlarmRingtone.SYSTEM) it.copy(ringtone = AlarmRingtone.DEFAULT) else it
                },
            )
        }
    }

    /** Inserts a new alarm when id == 0, otherwise updates the existing one, then (re)schedules it. */
    fun saveAlarm(alarm: Alarm): Alarm {
        val normalized = Alarms.normalize(alarm)
        val isNew = normalized.id == 0L
        // Updating an alarm that no longer exists must not schedule a phantom entry.
        if (!isNew && _alarms.value.none { it.id == normalized.id }) return normalized
        val saved = if (isNew) {
            normalized.copy(id = StoredIds.nextAvailable(_alarms.value.map { it.id }))
        } else {
            normalized
        }
        val updated = if (isNew) {
            _alarms.value + saved
        } else {
            _alarms.value.map { if (it.id == saved.id) saved else it }
        }
        update(updated)
        // A pending snooze keeps a snapshot of the old ring settings; editing the alarm drops it.
        if (!isNew) scheduler.cancelSnooze(saved.id)
        applySchedule(saved)
        return saved
    }

    /**
     * Reloads stored alarms after background components changed them (e.g. a one-shot alarm
     * disabled itself when it rang) so the list does not keep showing a stale snapshot.
     */
    fun reloadFromRepository() {
        val stored = repository.loadAlarms()
        if (stored != _alarms.value) _alarms.value = stored
    }

    /** Reloads all alarm-side state after a backup restore and re-arms every restored alarm. */
    fun reloadAllFromRepository() {
        _settings.value = repository.loadSettings()
        _alarms.value = repository.loadAlarms()
        _customRingtones.value = normalizeCustomRingtoneLibrary(repository.loadCustomRingtones())
        _customRingtoneUri.value = currentCustomRingtoneUri()
        _customRingtoneName.value = currentCustomRingtoneName()
        _systemRingtoneUri.value = currentSystemRingtoneUri()
        _systemRingtoneName.value = currentSystemRingtoneName()
        syncHolidayDataFromRepository()
        normalizeMissingCustomRingtone()
        normalizeMissingCustomRingtoneIds()
        normalizeMissingSystemRingtone()
        _alarms.value.forEach { applySchedule(it) }
    }

    fun toggle(alarm: Alarm, enabled: Boolean) {
        val existing = _alarms.value.firstOrNull { it.id == alarm.id } ?: return
        val updated = existing.copy(enabled = enabled)
        update(_alarms.value.map { if (it.id == updated.id) updated else it })
        if (!enabled) scheduler.cancelSnooze(updated.id)
        applySchedule(updated)
    }

    fun delete(alarm: Alarm) {
        scheduler.cancel(alarm)
        scheduler.cancelSnooze(alarm.id)
        if (_alarms.value.none { it.id == alarm.id }) return
        update(_alarms.value.filterNot { it.id == alarm.id })
    }

    /**
     * Skips the next upcoming occurrence of an enabled repeating alarm once and reschedules the
     * following one. Returns false for one-shot, disabled, unknown or already-skipped alarms.
     */
    fun skipNext(alarm: Alarm, nowMillis: Long = timeSource.nowMillis()): Boolean {
        val existing = _alarms.value.firstOrNull { it.id == alarm.id } ?: return false
        if (!existing.enabled || !Alarms.isRepeating(existing)) return false
        val todayEpochDay = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().toEpochDay()
        if (existing.skipNextEpochDay?.let { it >= todayEpochDay } == true) return false
        val next = nextTriggerOf(existing, nowMillis) ?: return false
        val nextEpochDay = Instant.ofEpochMilli(next).atZone(zoneId).toLocalDate().toEpochDay()
        val updated = existing.copy(skipNextEpochDay = nextEpochDay)
        update(_alarms.value.map { if (it.id == updated.id) updated else it })
        applySchedule(updated)
        return true
    }

    /** Restores the skipped next occurrence of [alarm] (if any) and reschedules it. */
    fun clearSkipNext(alarm: Alarm): Boolean {
        val existing = _alarms.value.firstOrNull { it.id == alarm.id } ?: return false
        if (existing.skipNextEpochDay == null) return false
        val updated = existing.copy(skipNextEpochDay = null)
        update(_alarms.value.map { if (it.id == updated.id) updated else it })
        applySchedule(updated)
        return true
    }

    fun updateSettings(next: ClockSettings) {
        if (next == _settings.value) return
        _settings.value = next
        repository.saveSettings(next)
        // Default ringtone and upcoming-notification switches affect every enabled alarm.
        _alarms.value.forEach { applySchedule(it) }
    }

    /** Defaults for a brand new alarm (follows the settings default ringtone). */
    fun newAlarmTemplate(): Alarm = Alarm(
        hour = 7,
        minute = 0,
        ringtone = AlarmRingtone.DEFAULT,
        enabled = true,
    )

    /**
     * Copies the picked audio stream into app-private storage and records [displayName] for pickers.
     * Returns false when the copy fails or the custom ringtone store is not available.
     */
    fun importCustomRingtone(displayName: String, input: InputStream): Boolean {
        val store = customRingtoneStore ?: return false
        if (!store.save(input)) return false
        val name = CustomRingtoneStore.displayNameFrom(displayName)
        repository.saveCustomRingtoneUri(null)
        repository.saveCustomRingtoneName(name)
        _customRingtoneUri.value = null
        _customRingtoneName.value = name
        appendPrivateLibraryEntry(store, name)
        return true
    }

    /** Copies the just-saved legacy private file into a numbered library slot when capacity allows. */
    private fun appendPrivateLibraryEntry(store: CustomRingtoneStore, name: String) {
        if (_customRingtones.value.size >= MAX_CUSTOM_RINGTONES) return
        val id = StoredIds.nextAvailable(_customRingtones.value.map { it.id })
        val copied = runCatching {
            store.file.inputStream().use { source -> store.saveWithId(id, source) }
        }.getOrDefault(false)
        if (!copied) return
        updateCustomRingtones(
            _customRingtones.value + CustomRingtone(
                id = id,
                name = name,
                uri = CustomRingtoneStore.PRIVATE_URI_PREFIX + id,
            ),
        )
    }

    /**
     * Stores a persisted document URI (after [android.content.ContentResolver.takePersistableUriPermission])
     * as the active custom ringtone, superseding any legacy app-private copy.
     */
    fun setCustomRingtoneUri(uri: String, displayName: String): Boolean {
        val trimmed = uri.trim()
        if (trimmed.isEmpty() || !uriAvailable(trimmed)) return false
        val name = CustomRingtoneStore.displayNameFrom(displayName)
        repository.saveCustomRingtoneUri(trimmed)
        repository.saveCustomRingtoneName(name)
        customRingtoneStore?.clear()
        _customRingtoneUri.value = trimmed
        _customRingtoneName.value = name
        if (_customRingtones.value.size < MAX_CUSTOM_RINGTONES &&
            _customRingtones.value.none { it.uri == trimmed }
        ) {
            val id = StoredIds.nextAvailable(_customRingtones.value.map { it.id })
            updateCustomRingtones(
                _customRingtones.value + CustomRingtone(id = id, name = name, uri = trimmed),
            )
        }
        return true
    }

    private fun updateCustomRingtones(entries: List<CustomRingtone>) {
        _customRingtones.value = entries
        repository.saveCustomRingtones(entries)
    }

    private fun clearLegacyCustomRingtone() {
        customRingtoneStore?.clear()
        repository.saveCustomRingtoneName(null)
        repository.saveCustomRingtoneUri(null)
        _customRingtoneName.value = null
        _customRingtoneUri.value = null
    }

    /** Removes one library ringtone, its private copy and alarm references pointing at it. */
    fun removeCustomRingtone(id: Long) {
        val entries = _customRingtones.value
        val target = entries.firstOrNull { it.id == id } ?: return
        if (target.uri.startsWith(CustomRingtoneStore.PRIVATE_URI_PREFIX)) {
            customRingtoneStore?.delete(id)
        }
        val remaining = entries.filterNot { it.id == id }
        updateCustomRingtones(remaining)
        if (_alarms.value.any { it.ringtone == AlarmRingtone.CUSTOM && it.customRingtoneId == id }) {
            update(
                _alarms.value.map {
                    if (it.ringtone == AlarmRingtone.CUSTOM && it.customRingtoneId == id) {
                        it.copy(ringtone = AlarmRingtone.DEFAULT, customRingtoneId = null)
                    } else {
                        it
                    }
                },
            )
        }
        if (remaining.isEmpty()) {
            clearLegacyCustomRingtone()
            resetCustomRingtoneReferences()
        }
    }

    /** Removes every custom ringtone (library, private copies and active slot) and resets references. */
    fun removeCustomRingtone() {
        _customRingtones.value
            .filter { it.uri.startsWith(CustomRingtoneStore.PRIVATE_URI_PREFIX) }
            .forEach { customRingtoneStore?.delete(it.id) }
        updateCustomRingtones(emptyList())
        clearLegacyCustomRingtone()
        resetCustomRingtoneReferences()
    }

    /** Records a system ringtone chosen from [SystemRingtoneCatalog] and persists its URI + name. */
    fun selectSystemRingtone(uri: String, displayName: String): Boolean {
        val trimmed = uri.trim()
        if (trimmed.isEmpty() || !uriAvailable(trimmed)) return false
        val name = displayName.trim().take(40).ifEmpty { DEFAULT_SYSTEM_RINGTONE_NAME }
        repository.saveSystemRingtone(trimmed, name)
        _systemRingtoneUri.value = trimmed
        _systemRingtoneName.value = name
        return true
    }

    /** Clears the selected system ringtone and points references back to built-in ringtones. */
    fun removeSystemRingtone() {
        repository.saveSystemRingtone(null, null)
        _systemRingtoneUri.value = null
        _systemRingtoneName.value = null
        resetSystemRingtoneReferences()
    }

    fun nextTriggerOf(alarm: Alarm, nowMillis: Long = timeSource.nowMillis()): Long? =
        Alarms.nextTriggerMillis(alarm, nowMillis, zoneId, calendarProvider())

    /** Next trigger among all enabled alarms, or null when no alarm is active. */
    fun nextTriggerAmongEnabled(nowMillis: Long = timeSource.nowMillis()): Long? =
        _alarms.value.filter { it.enabled }
            .mapNotNull { nextTriggerOf(it, nowMillis) }
            .minOrNull()

    /**
     * Replaces the statutory holiday data with an imported plain-text file (see [HolidayDataFormat]),
     * persists it and reschedules every alarm. Returns false when reading or validation fails.
     */
    fun importCustomHolidays(displayName: String, input: InputStream): Boolean {
        val text = readLimitedText(input, HolidayDataFormat.MAX_CHARS) ?: return false
        val parsed = HolidayDataFormat.parse(text) ?: return false
        val name = HolidayDataFormat.displayNameFrom(displayName)
        repository.saveCustomHolidayData(text, name)
        ChinaHolidays.setCustomCalendar(parsed)
        _holidayData.value = HolidayDataInfo.from(parsed, name)
        _alarms.value.forEach { applySchedule(it) }
        return true
    }

    /** Drops imported holiday data, falls back to the bundled 2024–2027 calendar and reschedules alarms. */
    fun removeCustomHolidays() {
        repository.clearCustomHolidayData()
        ChinaHolidays.setCustomCalendar(null)
        _holidayData.value = HolidayDataInfo.from(ChinaHolidays.builtin, null)
        _alarms.value.forEach { applySchedule(it) }
    }

    private fun readLimitedText(input: InputStream, maxChars: Int): String? =
        runCatching {
            input.bufferedReader(Charsets.UTF_8).use { reader ->
                val builder = StringBuilder()
                val buffer = CharArray(4096)
                while (true) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    if (builder.length + read > maxChars) return@use null
                    builder.append(buffer, 0, read)
                }
                builder.toString()
            }
        }.getOrNull()

    private fun applySchedule(alarm: Alarm) {
        AlarmPlanner.apply(
            scheduler = scheduler,
            alarm = alarm,
            settings = _settings.value,
            nowMillis = timeSource.nowMillis(),
            zoneId = zoneId,
            calendar = calendarProvider(),
        )
    }

    private fun update(alarms: List<Alarm>) {
        _alarms.value = alarms
        repository.saveAlarms(alarms)
    }

    private companion object {
        const val DEFAULT_SYSTEM_RINGTONE_NAME = "系统铃声"
        const val MAX_CUSTOM_RINGTONES = 8
    }
}
