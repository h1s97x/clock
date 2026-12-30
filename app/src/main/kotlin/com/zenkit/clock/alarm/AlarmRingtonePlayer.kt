package com.zenkit.clock.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.AlarmRingtone
import com.zenkit.clock.domain.time.CustomRingtone
import java.io.File

/**
 * Shared MediaPlayer factory for foreground-service and activity ring playback.
 * Resolution order:
 *  - SYSTEM: persisted system ringtone URI, then built-in morning tone;
 *  - CUSTOM: matching library entry ([customRingtoneId]), then legacy persisted SAF URI / app-private copy,
 *    then built-in morning tone;
 *  - RANDOM: picks one candidate (three built-in tones plus every valid library tone) on each start;
 *  - built-in tones: bundled raw resources.
 */
object AlarmRingtonePlayer {
    private val BUILT_IN_CANDIDATES = listOf(
        AlarmRingtone.MORNING,
        AlarmRingtone.BREEZE,
        AlarmRingtone.BELL,
    )

    fun create(
        context: Context,
        ringtone: AlarmRingtone,
        customRingtoneId: Long? = null,
        attributes: AudioAttributes,
    ): MediaPlayer? {
        val app = context.applicationContext as? ClockApplication
        val repository = app?.container?.repository
        return when (ringtone) {
            AlarmRingtone.SYSTEM -> {
                repository?.loadSystemRingtoneUri()?.let { uri ->
                    fromUri(context, uri, attributes)?.let { return it }
                }
                builtIn(context, R.raw.ring_morning, attributes)
            }

            AlarmRingtone.CUSTOM -> customPlayer(context, app, customRingtoneId, attributes)
                ?: builtIn(context, R.raw.ring_morning, attributes)

            AlarmRingtone.RANDOM -> randomPlayer(context, app, attributes)
                ?: builtIn(context, R.raw.ring_morning, attributes)

            else -> builtIn(context, builtInResId(ringtone), attributes)
        }
    }

    private fun customPlayer(
        context: Context,
        app: ClockApplication?,
        customRingtoneId: Long?,
        attributes: AudioAttributes,
    ): MediaPlayer? {
        val repository = app?.container?.repository
        if (customRingtoneId != null) {
            val entry = repository?.loadCustomRingtones()?.firstOrNull { it.id == customRingtoneId }
            if (entry != null) {
                fromEntry(context, app, entry, attributes)?.let { return it }
            }
        }
        repository?.loadCustomRingtoneUri()?.let { uri ->
            fromUri(context, uri, attributes)?.let { return it }
        }
        val legacyFile = app?.container?.customRingtoneStore?.takeIf { it.exists() }?.file
        if (legacyFile != null) {
            fromFile(legacyFile, attributes)?.let { return it }
        }
        repository?.loadCustomRingtones()?.firstOrNull()?.let { entry ->
            fromEntry(context, app, entry, attributes)?.let { return it }
        }
        return null
    }

    private fun randomPlayer(
        context: Context,
        app: ClockApplication?,
        attributes: AudioAttributes,
    ): MediaPlayer? {
        val library = app?.container?.repository?.loadCustomRingtones().orEmpty()
        val builtIn = BUILT_IN_CANDIDATES.random()
        if (library.isEmpty() || kotlin.random.Random.nextInt(BUILT_IN_CANDIDATES.size + library.size) < BUILT_IN_CANDIDATES.size) {
            return builtIn(context, builtInResId(builtIn), attributes)
        }
        val entry = library.random()
        return fromEntry(context, app, entry, attributes)
            ?: builtIn(context, builtInResId(builtIn), attributes)
    }

    private fun fromEntry(
        context: Context,
        app: ClockApplication?,
        entry: CustomRingtone,
        attributes: AudioAttributes,
    ): MediaPlayer? {
        if (entry.uri.startsWith(CustomRingtoneStore.PRIVATE_URI_PREFIX)) {
            val file = app?.container?.customRingtoneStore?.fileFor(entry.id) ?: return null
            if (!file.isFile || file.length() <= 0L) return null
            return fromFile(file, attributes)
        }
        return fromUri(context, entry.uri, attributes)
    }

    private fun builtInResId(ringtone: AlarmRingtone): Int = when (ringtone) {
        AlarmRingtone.BREEZE -> R.raw.ring_breeze
        AlarmRingtone.BELL -> R.raw.ring_bell
        else -> R.raw.ring_morning
    }

    private fun fromUri(context: Context, uri: String, attributes: AudioAttributes): MediaPlayer? {
        val player = MediaPlayer()
        return runCatching {
            player.setAudioAttributes(attributes)
            player.setDataSource(context, Uri.parse(uri))
            player.prepare()
            player
        }.getOrElse {
            runCatching { player.release() }
            null
        }
    }

    private fun fromFile(file: File, attributes: AudioAttributes): MediaPlayer? {
        val player = MediaPlayer()
        return runCatching {
            player.setAudioAttributes(attributes)
            player.setDataSource(file.absolutePath)
            player.prepare()
            player
        }.getOrElse {
            runCatching { player.release() }
            null
        }
    }

    private fun builtIn(context: Context, resId: Int, attributes: AudioAttributes): MediaPlayer? =
        runCatching { MediaPlayer.create(context, resId, attributes, 0) }.getOrNull()
}
