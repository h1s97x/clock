package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CountdownState
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.CustomRingtone
import com.zenkit.clock.domain.time.DismissMode
import com.zenkit.clock.domain.time.FontScale
import com.zenkit.clock.domain.time.ScheduleRule
import com.zenkit.clock.domain.time.StopwatchState
import com.zenkit.clock.domain.time.ThemeMode
import com.zenkit.clock.domain.time.TimerPreset
import com.zenkit.clock.domain.time.VibrateMode
import com.zenkit.clock.domain.time.WakeMissionType
import java.time.DayOfWeek

/**
 * Pure Kotlin serializer for the small persisted state snapshots.
 * Format: one record per line, fields joined by '|'. Unknown or malformed values degrade gracefully.
 * Decoders accept previous format versions (v1 from the MVP) so upgrades keep user data.
 */
object StateCodec {
    private const val FIELD_SEP = "|"
    private const val LIST_SEP = "\n"
    private const val VERSION = "1"
    private const val TIMER_VERSION = "2"
    private const val ALARM_VERSION = "2"
    private const val ALARM_VERSION_V3 = "3"
    private const val ALARM_VERSION_V4 = "4"
    private const val ALARM_VERSION_V5 = "5"
    private const val CUSTOM_RINGTONE_VERSION = "1"
    private const val PRESET_VERSION = "1"
    private const val SETTINGS_VERSION = "1"

    fun encodeZoneIds(ids: List<String>): String = ids
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .joinToString(LIST_SEP)

    fun decodeZoneIds(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LIST_SEP)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    fun encodeStopwatch(state: StopwatchState): String = listOf(
        VERSION,
        state.status.name,
        state.startedAtElapsedMillis?.toString() ?: "",
        state.accumulatedBeforeStartMillis.coerceAtLeast(0).toString(),
        state.lapEndMillis.joinToString(",") { it.coerceAtLeast(0).toString() },
    ).joinToString(FIELD_SEP)

    fun decodeStopwatch(raw: String?): StopwatchState {
        if (raw.isNullOrBlank()) return StopwatchState()
        return runCatching {
            val fields = raw.split(FIELD_SEP)
            if (fields.size < 5 || fields[0] != VERSION) return StopwatchState()
            val status = StopwatchState.Status.valueOf(fields[1])
            val startedAt = fields[2].toLongOrNull()?.takeIf { it >= 0L }
            val accumulated = fields[3].toLongOrNull()?.coerceAtLeast(0) ?: 0L
            val laps = if (fields[4].isBlank()) {
                emptyList()
            } else {
                fields[4].split(",").mapNotNull { part ->
                    part.toLongOrNull()?.takeIf { it >= 0L }
                }.sorted()
            }
            val state = StopwatchState(
                startedAtElapsedMillis = startedAt,
                accumulatedBeforeStartMillis = accumulated,
                lapEndMillis = laps,
                status = status,
            )
            when (status) {
                StopwatchState.Status.IDLE -> StopwatchState()
                StopwatchState.Status.RUNNING ->
                    if (startedAt == null) state.copy(status = StopwatchState.Status.PAUSED) else state
                StopwatchState.Status.PAUSED -> state.copy(startedAtElapsedMillis = null)
            }
        }.getOrDefault(StopwatchState())
    }

    /** v2 timer line: `2|id|label|duration|endAt|pausedRemaining|status`. */
    fun encodeTimers(timers: List<CountdownTimer>): String = timers.joinToString(LIST_SEP) { timer ->
        listOf(
            TIMER_VERSION,
            timer.id.toString(),
            escape(timer.label),
            timer.state.durationMillis.coerceAtLeast(0).toString(),
            timer.state.endAtMillis?.toString() ?: "",
            timer.state.remainingWhenPausedMillis?.toString() ?: "",
            timer.state.status.name,
        ).joinToString(FIELD_SEP)
    }

    fun decodeTimers(raw: String?): List<CountdownTimer> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LIST_SEP).mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            runCatching {
                val fields = line.split(FIELD_SEP)
                val version = fields.firstOrNull() ?: return@mapNotNull null
                // v1 (MVP): `1|id|duration|endAt|pausedRemaining|status`; v2 inserts `label` after `id`.
                val offset: Int
                val label: String
                when (version) {
                    VERSION -> {
                        offset = 1 // optional fields start at index 2
                        label = ""
                    }
                    TIMER_VERSION -> {
                        offset = 2 // optional fields start at index 3, label lives at index 2
                        label = unescape(fields[2])
                    }
                    else -> return@mapNotNull null
                }
                if (fields.size < offset + 5) return@mapNotNull null
                val id = fields[1].toLongOrNull() ?: return@mapNotNull null
                val duration = fields[offset + 1].toLongOrNull()?.coerceAtLeast(0) ?: return@mapNotNull null
                val endAt = fields[offset + 2].toLongOrNull()
                val pausedRemaining = fields[offset + 3].toLongOrNull()?.coerceIn(0L, duration)
                val status = CountdownState.Status.valueOf(fields[offset + 4])
                val state = CountdownState(
                    durationMillis = duration,
                    endAtMillis = endAt,
                    remainingWhenPausedMillis = pausedRemaining,
                    status = status,
                )
                val normalized = when (status) {
                    CountdownState.Status.IDLE -> CountdownState(durationMillis = duration)
                    CountdownState.Status.RUNNING ->
                        if (endAt == null) {
                            CountdownState(
                                durationMillis = duration,
                                remainingWhenPausedMillis = duration,
                                status = CountdownState.Status.PAUSED,
                            )
                        } else {
                            state
                        }
                    CountdownState.Status.PAUSED -> CountdownState(
                        durationMillis = duration,
                        remainingWhenPausedMillis = pausedRemaining ?: duration,
                        status = CountdownState.Status.PAUSED,
                    )
                    CountdownState.Status.FINISHED -> CountdownState(
                        durationMillis = duration,
                        remainingWhenPausedMillis = 0L,
                        status = CountdownState.Status.FINISHED,
                    )
                }
                CountdownTimer(id = id, label = label, state = normalized)
            }.getOrNull()
        }.distinctBy { it.id }
    }

    /**
     * v5 alarm line: `5|id|hour|minute|label|mask|enabled|skipHolidays|ringtone|vibrate|snoozeEnabled|snoozeInterval|snoozeCount|rule|skipNextEpochDay|wakeMission|customRingtoneId`
     * v4/v3 lines (trailing rule, one-off skip and mission optional while decoding), v2 lines (`2|...` without rule) and
     * v1 MVP lines (`1|id|hour|minute|label|mask|enabled`) are still accepted; missing rule fields fall back
     * to the legacy weekly rule, missing wakeMission falls back to [WakeMissionType.NONE], missing
     * customRingtoneId falls back to null (legacy active custom slot).
     */
    fun encodeAlarms(alarms: List<Alarm>): String = alarms.joinToString(LIST_SEP) { alarm ->
        listOf(
            ALARM_VERSION_V5,
            alarm.id.toString(),
            alarm.hour.coerceIn(0, 23).toString(),
            alarm.minute.coerceIn(0, 59).toString(),
            escape(alarm.label),
            dayMask(alarm.repeatDays).toString(),
            if (alarm.enabled) "1" else "0",
            if (alarm.skipHolidays) "1" else "0",
            alarm.ringtone.key,
            alarm.vibrate.key,
            if (alarm.snoozeEnabled) "1" else "0",
            alarm.snoozeIntervalMinutes.coerceIn(1, 30).toString(),
            alarm.snoozeMaxCount.coerceIn(1, 10).toString(),
            alarm.rule.normalized().encode(),
            alarm.skipNextEpochDay?.toString().orEmpty(),
            alarm.wakeMission.key,
            alarm.customRingtoneId?.toString().orEmpty(),
        ).joinToString(FIELD_SEP)
    }

    fun decodeAlarms(raw: String?): List<Alarm> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LIST_SEP).mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            runCatching {
                val fields = line.split(FIELD_SEP)
                val version = fields.firstOrNull()
                val isRuleVersion = version == ALARM_VERSION_V3 || version == ALARM_VERSION_V4 ||
                    version == ALARM_VERSION_V5
                val supported = version == VERSION || version == ALARM_VERSION || isRuleVersion
                if (fields.size < 7 || !supported) return@mapNotNull null
                val id = fields[1].toLongOrNull() ?: return@mapNotNull null
                val hour = fields[2].toIntOrNull()?.coerceIn(0, 23) ?: return@mapNotNull null
                val minute = fields[3].toIntOrNull()?.coerceIn(0, 59) ?: return@mapNotNull null
                val label = unescape(fields[4])
                val mask = fields[5].toIntOrNull() ?: 0
                val enabled = fields[6] == "1"
                if (isRuleVersion && fields.size < 14) return@mapNotNull null
                if (version != VERSION && fields.size >= 13) {
                    val rule = if (isRuleVersion && fields.size >= 14) {
                        ScheduleRule.decode(fields[13])
                    } else {
                        ScheduleRule()
                    }
                    Alarm(
                        id = id,
                        hour = hour,
                        minute = minute,
                        label = label,
                        repeatDays = daysFromMask(mask),
                        enabled = enabled,
                        skipHolidays = fields[7] == "1",
                        ringtone = AlarmRingtone.fromKey(fields[8]),
                        vibrate = VibrateMode.fromKey(fields[9]),
                        snoozeEnabled = fields[10] == "1",
                        snoozeIntervalMinutes = fields[11].toIntOrNull()?.coerceIn(1, 30) ?: 5,
                        snoozeMaxCount = fields[12].toIntOrNull()?.coerceIn(1, 10) ?: 3,
                        rule = rule,
                        skipNextEpochDay = fields.getOrNull(14)?.toLongOrNull(),
                        wakeMission = if (isRuleVersion && version != ALARM_VERSION_V3) {
                            WakeMissionType.fromKey(fields.getOrNull(15))
                        } else {
                            WakeMissionType.NONE
                        },
                        customRingtoneId = if (version == ALARM_VERSION_V5) {
                            fields.getOrNull(16)?.toLongOrNull()
                        } else {
                            null
                        },
                    )
                } else {
                    Alarm(
                        id = id,
                        hour = hour,
                        minute = minute,
                        label = label,
                        repeatDays = daysFromMask(mask),
                        enabled = enabled,
                    )
                }
            }.getOrNull()
        }.distinctBy { it.id }
    }

    /** Timer preset line: `1|id|name|durationMillis`. */
    fun encodePresets(presets: List<TimerPreset>): String = presets.joinToString(LIST_SEP) { preset ->
        listOf(
            PRESET_VERSION,
            preset.id.toString(),
            escape(preset.name),
            preset.durationMillis.coerceAtLeast(0).toString(),
        ).joinToString(FIELD_SEP)
    }

    fun decodePresets(raw: String?): List<TimerPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LIST_SEP).mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            runCatching {
                val fields = line.split(FIELD_SEP)
                if (fields.size < 4 || fields[0] != PRESET_VERSION) return@mapNotNull null
                val id = fields[1].toLongOrNull() ?: return@mapNotNull null
                val name = unescape(fields[2]).trim()
                if (name.isEmpty()) return@mapNotNull null
                val duration = fields[3].toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                TimerPreset(id = id, name = name, durationMillis = duration)
            }.getOrNull()
        }.distinctBy { it.id }
    }

    /** Custom ringtone library line: `1|id|name|uri`. */
    fun encodeCustomRingtones(ringtones: List<CustomRingtone>): String = ringtones.joinToString(LIST_SEP) { tone ->
        listOf(
            CUSTOM_RINGTONE_VERSION,
            tone.id.toString(),
            escape(tone.name),
            escape(tone.uri),
        ).joinToString(FIELD_SEP)
    }

    fun decodeCustomRingtones(raw: String?): List<CustomRingtone> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(LIST_SEP).mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            runCatching {
                val fields = line.split(FIELD_SEP)
                if (fields.size < 4 || fields[0] != CUSTOM_RINGTONE_VERSION) return@mapNotNull null
                val id = fields[1].toLongOrNull()?.takeIf { it > 0L } ?: return@mapNotNull null
                val name = unescape(fields[2]).trim()
                val uri = unescape(fields[3]).trim()
                if (name.isEmpty() || uri.isEmpty()) return@mapNotNull null
                CustomRingtone(id = id, name = name, uri = uri)
            }.getOrNull()
        }.distinctBy { it.id }
    }

    /**
     * Settings line: `1|ringDurationMinutes|dismissKey|defaultRingtoneKey|upcomingNotify|fadeIn|
     * fadeInSeconds|themeKey|dynamicColor|pureBlack|fontScaleKey`.
     */
    fun encodeSettings(settings: ClockSettings): String = listOf(
        SETTINGS_VERSION,
        settings.ringDurationMinutes.toString(),
        settings.dismissMode.key,
        settings.defaultRingtone.key,
        if (settings.upcomingNotifyEnabled) "1" else "0",
        if (settings.fadeInEnabled) "1" else "0",
        settings.fadeInSeconds.coerceIn(0, 30).toString(),
        settings.themeMode.key,
        if (settings.dynamicColor) "1" else "0",
        if (settings.pureBlack) "1" else "0",
        settings.fontScale.key,
    ).joinToString(FIELD_SEP)

    fun decodeSettings(raw: String?): ClockSettings {
        if (raw.isNullOrBlank()) return ClockSettings()
        return runCatching {
            val fields = raw.split(FIELD_SEP)
            if (fields.size < 6 || fields[0] != SETTINGS_VERSION) return ClockSettings()
            val fadeInEnabled = fields[5] == "1"
            val defaultFadeSeconds = if (fadeInEnabled) ClockSettings().fadeInSeconds else 0
            ClockSettings(
                ringDurationMinutes = fields[1].toIntOrNull()
                    ?.takeIf { it in ClockSettings.RING_DURATION_OPTIONS }
                    ?: ClockSettings().ringDurationMinutes,
                dismissMode = DismissMode.fromKey(fields[2]),
                defaultRingtone = AlarmRingtone.fromKey(fields[3]),
                upcomingNotifyEnabled = fields[4] == "1",
                fadeInEnabled = fadeInEnabled,
                fadeInSeconds = fields.getOrNull(6)?.toIntOrNull()
                    ?.takeIf { it in ClockSettings.FADE_IN_OPTIONS }
                    ?: defaultFadeSeconds,
                themeMode = ThemeMode.fromKey(fields.getOrNull(7)),
                dynamicColor = fields.getOrNull(8) == "1",
                pureBlack = fields.getOrNull(9) == "1",
                fontScale = FontScale.fromKey(fields.getOrNull(10)),
            )
        }.getOrDefault(ClockSettings())
    }

    private fun dayMask(days: Set<DayOfWeek>): Int =
        days.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

    private fun daysFromMask(mask: Int): Set<DayOfWeek> =
        (1..7).filter { day -> mask and (1 shl (day - 1)) != 0 }
            .map { DayOfWeek.of(it) }
            .toSet()

    private fun escape(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '|' -> append("\\p")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun unescape(value: String): String = buildString(value.length) {
        var index = 0
        while (index < value.length) {
            val ch = value[index]
            if (ch == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    '\\' -> append('\\')
                    'p' -> append('|')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    else -> append(value[index + 1])
                }
                index += 2
            } else {
                append(ch)
                index += 1
            }
        }
    }
}
