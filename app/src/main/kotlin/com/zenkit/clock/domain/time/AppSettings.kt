package com.zenkit.clock.domain.time

/** How the ringing alarm can be dismissed. */
enum class DismissMode(val key: String) {
    BUTTON("button"),
    VOLUME_KEY("volume"),
    SHAKE("shake"),
    FLIP("flip"),
    ;

    companion object {
        fun fromKey(key: String?): DismissMode =
            entries.firstOrNull { it.key == key } ?: BUTTON
    }
}

/** App appearance mode: follow the system, or force light / dark. */
enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark"),
    ;

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class ClockSettings(
    /** How long the alarm keeps ringing before stopping on its own, in minutes. */
    val ringDurationMinutes: Int = 5,
    val dismissMode: DismissMode = DismissMode.BUTTON,
    val defaultRingtone: AlarmRingtone = AlarmRingtone.MORNING,
    /** Post a heads-up notification 15 minutes before an alarm rings. */
    val upcomingNotifyEnabled: Boolean = true,
    /** Gradually raise the alarm ringtone volume to the configured level. */
    val fadeInEnabled: Boolean = true,
    /** Fade-in ramp length in seconds; 0 disables the ramp (options in [FADE_IN_OPTIONS]). */
    val fadeInSeconds: Int = 15,
    /** Light / dark / follow system. */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Use Material You wallpaper colors on Android 12+. */
    val dynamicColor: Boolean = false,
    /** Use true black surfaces in dark mode (OLED friendly). */
    val pureBlack: Boolean = false,
) {
    companion object {
        val RING_DURATION_OPTIONS = listOf(1, 3, 5, 10)
        val FADE_IN_OPTIONS = listOf(0, 5, 15, 30)
        const val UPCOMING_NOTIFY_LEAD_MILLIS = 15 * 60 * 1000L
    }
}

/** A user-imported ringtone kept in the local library (persisted SAF URI or app-private copy). */
data class CustomRingtone(
    val id: Long,
    val name: String,
    val uri: String,
)

/** A named, saved countdown preset (e.g. 刷牙 2 分钟). */
data class TimerPreset(
    val id: Long,
    val name: String,
    val durationMillis: Long,
)

object TimerPresets {
    val DEFAULTS: List<TimerPreset> = listOf(
        TimerPreset(id = 1, name = "刷牙", durationMillis = 2 * 60_000L),
        TimerPreset(id = 2, name = "蒸蛋", durationMillis = 10 * 60_000L),
        TimerPreset(id = 3, name = "面膜", durationMillis = 15 * 60_000L),
        TimerPreset(id = 4, name = "午睡", durationMillis = 30 * 60_000L),
    )
}
