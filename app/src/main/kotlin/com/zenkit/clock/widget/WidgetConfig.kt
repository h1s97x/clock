package com.zenkit.clock.widget

import com.zenkit.clock.domain.time.ThemeMode

/** Visual style of the home screen clock widget. */
enum class WidgetClockStyle(val key: String) {
    DIGITAL("digital"),
    ANALOG("analog"),
    ;

    companion object {
        fun fromKey(key: String?): WidgetClockStyle = entries.firstOrNull { it.key == key } ?: DIGITAL
    }
}

/** Color theme of a widget; [FOLLOW_APP] tracks the in-app theme setting. */
enum class WidgetTheme(val key: String) {
    SYSTEM("system"),
    FOLLOW_APP("follow_app"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        fun fromKey(key: String?): WidgetTheme = entries.firstOrNull { it.key == key } ?: SYSTEM

        /** Resolves whether the widget should use its dark palette. */
        fun resolveDark(theme: WidgetTheme, systemDark: Boolean, appTheme: ThemeMode): Boolean = when (theme) {
            SYSTEM -> systemDark
            FOLLOW_APP -> when (appTheme) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LIGHT -> false
            DARK -> true
        }
    }
}

/** Per-widget configuration for the clock widget. */
data class ClockWidgetConfig(
    val style: WidgetClockStyle = WidgetClockStyle.DIGITAL,
    val theme: WidgetTheme = WidgetTheme.SYSTEM,
    /** Shows seconds in the digital style; analog hands stay minute-resolution. */
    val showSeconds: Boolean = false,
)

/** Versioned line codec for [ClockWidgetConfig], tolerant of missing or unknown fields. */
object ClockWidgetConfigCodec {
    private const val VERSION = "1"

    fun encode(config: ClockWidgetConfig): String =
        "$VERSION|${config.style.key}|${config.theme.key}|${if (config.showSeconds) "1" else "0"}"

    fun decode(raw: String?): ClockWidgetConfig {
        val fields = raw?.split('|') ?: return ClockWidgetConfig()
        if (fields.firstOrNull() != VERSION) return ClockWidgetConfig()
        return ClockWidgetConfig(
            style = WidgetClockStyle.fromKey(fields.getOrNull(1)),
            theme = WidgetTheme.fromKey(fields.getOrNull(2)),
            showSeconds = fields.getOrNull(3) == "1",
        )
    }
}
