package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.CustomRingtone
import com.zenkit.clock.domain.time.HolidayCalendar
import com.zenkit.clock.domain.time.HolidayDataFormat
import com.zenkit.clock.domain.time.StopwatchState
import com.zenkit.clock.domain.time.TimerPreset
import com.zenkit.clock.domain.time.TimerPresets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId

class ClockRepository(
    private val store: KeyValueStore,
) {
    private val _settings = MutableStateFlow(loadSettings())

    /** Observable settings snapshot so the activity theme follows changes without polling. */
    val settings: StateFlow<ClockSettings> = _settings.asStateFlow()

    fun loadWorldZoneIds(): List<String> {
        val raw = store.getString(KEY_WORLD_ZONES) ?: return DEFAULT_WORLD_ZONE_IDS
        return StateCodec.decodeZoneIds(raw)
            .mapNotNull { zoneId -> runCatching { ZoneId.of(zoneId).id }.getOrNull() }
            .distinct()
    }

    fun saveWorldZoneIds(ids: List<String>) {
        store.putString(KEY_WORLD_ZONES, StateCodec.encodeZoneIds(ids))
    }

    /** Optional user-selected base zone for the world clock; null means follow the system default. */
    fun loadWorldBaseZoneId(): String? {
        val raw = store.getString(KEY_WORLD_BASE_ZONE)?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return runCatching { ZoneId.of(raw).id }.getOrNull()
    }

    fun saveWorldBaseZoneId(zoneId: String?) {
        store.putString(KEY_WORLD_BASE_ZONE, zoneId?.trim().orEmpty())
    }

    fun loadStopwatch(): StopwatchState =
        StateCodec.decodeStopwatch(store.getString(KEY_STOPWATCH))

    fun saveStopwatch(state: StopwatchState) {
        store.putString(KEY_STOPWATCH, StateCodec.encodeStopwatch(state))
    }

    fun loadTimers(): List<CountdownTimer> =
        StateCodec.decodeTimers(store.getString(KEY_TIMERS))

    fun saveTimers(timers: List<CountdownTimer>) {
        store.putString(KEY_TIMERS, StateCodec.encodeTimers(timers))
    }

    fun loadAlarms(): List<Alarm> =
        StateCodec.decodeAlarms(store.getString(KEY_ALARMS))

    fun saveAlarms(alarms: List<Alarm>) {
        store.putString(KEY_ALARMS, StateCodec.encodeAlarms(alarms))
    }

    /** Built-in presets are returned only when nothing was stored yet; an explicitly emptied list stays empty. */
    fun loadPresets(): List<TimerPreset> {
        val raw = store.getString(KEY_PRESETS) ?: return TimerPresets.DEFAULTS
        return StateCodec.decodePresets(raw)
    }

    fun savePresets(presets: List<TimerPreset>) {
        store.putString(KEY_PRESETS, StateCodec.encodePresets(presets))
    }

    fun loadSettings(): ClockSettings =
        StateCodec.decodeSettings(store.getString(KEY_SETTINGS))

    fun saveSettings(settings: ClockSettings) {
        store.putString(KEY_SETTINGS, StateCodec.encodeSettings(settings))
        _settings.value = settings
    }

    /** Display name of the imported custom ringtone, or null when no name was recorded. */
    fun loadCustomRingtoneName(): String? =
        store.getString(KEY_CUSTOM_RINGTONE_NAME)?.trim()?.takeIf { it.isNotEmpty() }

    fun saveCustomRingtoneName(name: String?) {
        store.putString(KEY_CUSTOM_RINGTONE_NAME, name?.trim().orEmpty())
    }

    /** User-imported custom ringtone library (at most 8 entries, kept in StateCodec v1 lines). */
    fun loadCustomRingtones(): List<CustomRingtone> =
        StateCodec.decodeCustomRingtones(store.getString(KEY_CUSTOM_RINGTONES))

    fun saveCustomRingtones(ringtones: List<CustomRingtone>) {
        store.putString(KEY_CUSTOM_RINGTONES, StateCodec.encodeCustomRingtones(ringtones))
    }

    /** Persisted Storage Access Framework URI of the active single-slot custom ringtone, if any. */
    fun loadCustomRingtoneUri(): String? =
        store.getString(KEY_CUSTOM_RINGTONE_URI)?.trim()?.takeIf { it.isNotEmpty() }

    fun saveCustomRingtoneUri(uri: String?) {
        store.putString(KEY_CUSTOM_RINGTONE_URI, uri?.trim().orEmpty())
    }

    /** Persisted URI of the ringtone picked from the system ringtone list. */
    fun loadSystemRingtoneUri(): String? =
        store.getString(KEY_SYSTEM_RINGTONE_URI)?.trim()?.takeIf { it.isNotEmpty() }

    /** Display name of the selected system ringtone. */
    fun loadSystemRingtoneName(): String? =
        store.getString(KEY_SYSTEM_RINGTONE_NAME)?.trim()?.takeIf { it.isNotEmpty() }

    fun saveSystemRingtone(uri: String?, name: String?) {
        store.putString(KEY_SYSTEM_RINGTONE_URI, uri?.trim().orEmpty())
        store.putString(KEY_SYSTEM_RINGTONE_NAME, name?.trim().orEmpty())
    }

    /** Raw text of the user-imported holiday data file, or null/blank when using the bundled data. */
    fun loadCustomHolidayText(): String? =
        store.getString(KEY_CUSTOM_HOLIDAY_TEXT)?.takeIf { it.isNotBlank() }

    /**
     * Parses the persisted custom holiday file, clearing malformed records so they do not linger.
     * Returns null when no custom data is stored or the stored text is invalid.
     */
    fun loadCustomHolidayCalendar(): HolidayCalendar? {
        val stored = loadCustomHolidayText() ?: return null
        val parsed = HolidayDataFormat.parse(stored)
        if (parsed == null) clearCustomHolidayData()
        return parsed
    }

    /** Display name of the imported holiday data file, or null when no name was recorded. */
    fun loadCustomHolidayName(): String? =
        store.getString(KEY_CUSTOM_HOLIDAY_NAME)?.trim()?.takeIf { it.isNotEmpty() }

    fun saveCustomHolidayData(text: String, name: String) {
        store.putString(KEY_CUSTOM_HOLIDAY_TEXT, text)
        store.putString(KEY_CUSTOM_HOLIDAY_NAME, name.trim())
    }

    fun clearCustomHolidayData() {
        store.putString(KEY_CUSTOM_HOLIDAY_TEXT, "")
        store.putString(KEY_CUSTOM_HOLIDAY_NAME, "")
    }

    /** Serializes a complete local backup of alarms, timers, world clock, settings and ringtone metadata. */
    fun exportBackup(): String = BackupCodec.encode(
        BackupSnapshot(
            alarms = loadAlarms(),
            timers = loadTimers(),
            presets = loadPresets(),
            worldZoneIds = loadWorldZoneIds(),
            worldBaseZoneId = loadWorldBaseZoneId(),
            settings = loadSettings(),
            customRingtones = loadCustomRingtones(),
            legacyCustomRingtoneUri = loadCustomRingtoneUri(),
            legacyCustomRingtoneName = loadCustomRingtoneName(),
            systemRingtoneUri = loadSystemRingtoneUri(),
            systemRingtoneName = loadSystemRingtoneName(),
        ),
    )

    /**
     * Validates a backup and atomically replaces the covered keys. Returns false without writing
     * anything when the envelope is malformed or lacks required sections.
     */
    fun importBackup(raw: String): Boolean {
        val snapshot = BackupCodec.decode(raw) ?: return false
        val zones = snapshot.worldZoneIds
            .mapNotNull { zone -> runCatching { ZoneId.of(zone).id }.getOrNull() }
            .distinct()
        val baseZone = snapshot.worldBaseZoneId?.let { zone ->
            runCatching { ZoneId.of(zone).id }.getOrNull()
        }
        val values = linkedMapOf(
            KEY_ALARMS to StateCodec.encodeAlarms(snapshot.alarms),
            KEY_TIMERS to StateCodec.encodeTimers(snapshot.timers),
            KEY_PRESETS to StateCodec.encodePresets(snapshot.presets),
            KEY_WORLD_ZONES to StateCodec.encodeZoneIds(zones),
            KEY_WORLD_BASE_ZONE to baseZone.orEmpty(),
            KEY_SETTINGS to StateCodec.encodeSettings(snapshot.settings),
            KEY_CUSTOM_RINGTONES to StateCodec.encodeCustomRingtones(snapshot.customRingtones),
            KEY_CUSTOM_RINGTONE_URI to snapshot.legacyCustomRingtoneUri.orEmpty(),
            KEY_CUSTOM_RINGTONE_NAME to snapshot.legacyCustomRingtoneName.orEmpty(),
            KEY_SYSTEM_RINGTONE_URI to snapshot.systemRingtoneUri.orEmpty(),
            KEY_SYSTEM_RINGTONE_NAME to snapshot.systemRingtoneName.orEmpty(),
        )
        store.putAll(values)
        _settings.value = StateCodec.decodeSettings(values[KEY_SETTINGS])
        return true
    }

    companion object {
        const val KEY_CUSTOM_HOLIDAY_TEXT = "custom_holiday_text"
        const val KEY_CUSTOM_HOLIDAY_NAME = "custom_holiday_name"
        const val KEY_CUSTOM_RINGTONE_NAME = "custom_ringtone_name"
        const val KEY_CUSTOM_RINGTONE_URI = "custom_ringtone_uri"
        const val KEY_CUSTOM_RINGTONES = "custom_ringtones"
        const val KEY_SYSTEM_RINGTONE_URI = "system_ringtone_uri"
        const val KEY_SYSTEM_RINGTONE_NAME = "system_ringtone_name"
        const val KEY_WORLD_ZONES = "world_zone_ids"
        const val KEY_WORLD_BASE_ZONE = "world_base_zone"
        const val KEY_STOPWATCH = "stopwatch_state"
        const val KEY_TIMERS = "countdown_timers"
        const val KEY_ALARMS = "alarms"
        const val KEY_PRESETS = "timer_presets"
        const val KEY_SETTINGS = "clock_settings"

        val DEFAULT_WORLD_ZONE_IDS: List<String> = listOf(
            "America/New_York",
            "Europe/London",
            "Asia/Tokyo",
            "Australia/Sydney",
        )
    }
}
