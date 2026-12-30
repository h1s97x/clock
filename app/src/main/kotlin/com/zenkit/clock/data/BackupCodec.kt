package com.zenkit.clock.data

import com.zenkit.clock.domain.time.Alarm
import com.zenkit.clock.domain.time.ClockSettings
import com.zenkit.clock.domain.time.CountdownTimer
import com.zenkit.clock.domain.time.CustomRingtone
import com.zenkit.clock.domain.time.TimerPreset
import java.time.ZoneId
import java.util.Base64

/** Full user-data snapshot covered by local backup files. */
data class BackupSnapshot(
    val alarms: List<Alarm> = emptyList(),
    val timers: List<CountdownTimer> = emptyList(),
    val presets: List<TimerPreset> = emptyList(),
    val worldZoneIds: List<String> = emptyList(),
    val worldBaseZoneId: String? = null,
    val settings: ClockSettings = ClockSettings(),
    val customRingtones: List<CustomRingtone> = emptyList(),
    val legacyCustomRingtoneUri: String? = null,
    val legacyCustomRingtoneName: String? = null,
    val systemRingtoneUri: String? = null,
    val systemRingtoneName: String? = null,
)

/**
 * Plain-text backup envelope that reuses the versioned record formats of [StateCodec].
 * Layout: magic line, `version=1`, then `[section]` blocks. Section bodies are StateCodec
 * output (one record per line); legacy single-slot ringtone strings are Base64 per line.
 * Decoding rejects missing magic/version/core sections, while malformed individual records
 * degrade gracefully like the normal persistence path.
 */
object BackupCodec {
    const val MAGIC = "ZENKIT_CLOCK_BACKUP"
    const val VERSION = "1"

    private const val SECTION_ALARMS = "alarms"
    private const val SECTION_TIMERS = "timers"
    private const val SECTION_PRESETS = "presets"
    private const val SECTION_WORLD = "world"
    private const val SECTION_BASE = "base"
    private const val SECTION_SETTINGS = "settings"
    private const val SECTION_RINGTONES = "ringtones"
    private const val SECTION_LEGACY = "legacy"

    private val CORE_SECTIONS = listOf(
        SECTION_ALARMS,
        SECTION_TIMERS,
        SECTION_WORLD,
        SECTION_SETTINGS,
    )

    fun encode(snapshot: BackupSnapshot): String = buildString {
        append(MAGIC).append('\n')
        append("version=").append(VERSION).append('\n')
        appendSection(SECTION_ALARMS, StateCodec.encodeAlarms(snapshot.alarms))
        appendSection(SECTION_TIMERS, StateCodec.encodeTimers(snapshot.timers))
        appendSection(SECTION_PRESETS, StateCodec.encodePresets(snapshot.presets))
        appendSection(SECTION_WORLD, StateCodec.encodeZoneIds(snapshot.worldZoneIds))
        appendSection(SECTION_BASE, snapshot.worldBaseZoneId.orEmpty())
        appendSection(SECTION_SETTINGS, StateCodec.encodeSettings(snapshot.settings))
        appendSection(SECTION_RINGTONES, StateCodec.encodeCustomRingtones(snapshot.customRingtones))
        appendSection(
            SECTION_LEGACY,
            listOf(
                "customUri=${encodeText(snapshot.legacyCustomRingtoneUri)}",
                "customName=${encodeText(snapshot.legacyCustomRingtoneName)}",
                "systemUri=${encodeText(snapshot.systemRingtoneUri)}",
                "systemName=${encodeText(snapshot.systemRingtoneName)}",
            ).joinToString("\n"),
        )
    }

    fun decode(raw: String?): BackupSnapshot? {
        if (raw.isNullOrBlank()) return null
        val lines = raw.removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
        if (lines.firstOrNull()?.trim() != MAGIC) return null

        var version: String? = null
        val sections = linkedMapOf<String, MutableList<String>>()
        var current: MutableList<String>? = null
        for (index in 1 until lines.size) {
            val line = lines[index]
            val header = sectionName(line)
            if (header != null) {
                current = sections.getOrPut(header) { mutableListOf() }
                continue
            }
            if (current == null) {
                if (line.startsWith("version=")) version = line.substringAfter('=').trim()
            } else {
                current += line
            }
        }
        if (version != VERSION) return null
        if (CORE_SECTIONS.any { it !in sections }) return null

        fun body(name: String): String = sections[name]?.joinToString("\n").orEmpty()
        val legacy = parseLegacy(sections[SECTION_LEGACY].orEmpty())
        return BackupSnapshot(
            alarms = StateCodec.decodeAlarms(body(SECTION_ALARMS)),
            timers = StateCodec.decodeTimers(body(SECTION_TIMERS)),
            presets = StateCodec.decodePresets(body(SECTION_PRESETS)),
            worldZoneIds = canonicalZones(StateCodec.decodeZoneIds(body(SECTION_WORLD))),
            worldBaseZoneId = canonicalZone(body(SECTION_BASE).trim()),
            settings = StateCodec.decodeSettings(body(SECTION_SETTINGS)),
            customRingtones = StateCodec.decodeCustomRingtones(body(SECTION_RINGTONES)),
            legacyCustomRingtoneUri = legacy["customUri"],
            legacyCustomRingtoneName = legacy["customName"],
            systemRingtoneUri = legacy["systemUri"],
            systemRingtoneName = legacy["systemName"],
        )
    }

    private fun StringBuilder.appendSection(name: String, body: String) {
        append('[').append(name).append(']').append('\n')
        if (body.isNotEmpty()) {
            append(body)
            if (!body.endsWith('\n')) append('\n')
        }
    }

    private fun sectionName(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) return null
        val name = trimmed.substring(1, trimmed.length - 1)
        return name.takeIf { it.isNotEmpty() && it.all { ch -> ch in 'a'..'z' || ch == '_' } }
    }

    private fun canonicalZone(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return runCatching { ZoneId.of(trimmed).id }.getOrNull()
    }

    private fun canonicalZones(ids: List<String>): List<String> =
        ids.mapNotNull { canonicalZone(it) }.distinct()

    private fun parseLegacy(lines: List<String>): Map<String, String?> = buildMap {
        for (line in lines) {
            val separator = line.indexOf('=')
            if (separator <= 0) continue
            val key = line.substring(0, separator).trim()
            val value = line.substring(separator + 1)
            put(key, decodeText(value))
        }
    }

    private fun encodeText(value: String?): String {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return Base64.getEncoder().encodeToString(trimmed.toByteArray(Charsets.UTF_8))
    }

    private fun decodeText(value: String?): String? {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return runCatching {
            String(Base64.getDecoder().decode(trimmed), Charsets.UTF_8).trim()
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }
}
