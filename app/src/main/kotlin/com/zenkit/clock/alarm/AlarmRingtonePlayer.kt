package com.zenkit.clock.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import com.zenkit.clock.ClockApplication
import com.zenkit.clock.R
import com.zenkit.clock.domain.time.AlarmRingtone
import java.io.File

/**
 * Shared MediaPlayer factory for foreground-service and activity ring playback.
 * Resolution order:
 *  - SYSTEM: persisted system ringtone URI, then built-in morning tone;
 *  - CUSTOM: persisted SAF URI, then legacy app-private copy, then built-in morning tone;
 *  - built-in tones: bundled raw resources.
 */
object AlarmRingtonePlayer {
    fun create(context: Context, ringtone: AlarmRingtone, attributes: AudioAttributes): MediaPlayer? {
        val app = context.applicationContext as? ClockApplication
        val repository = app?.container?.repository
        return when (ringtone) {
            AlarmRingtone.SYSTEM -> {
                repository?.loadSystemRingtoneUri()?.let { uri ->
                    fromUri(context, uri, attributes)?.let { return it }
                }
                builtIn(context, R.raw.ring_morning, attributes)
            }

            AlarmRingtone.CUSTOM -> {
                repository?.loadCustomRingtoneUri()?.let { uri ->
                    fromUri(context, uri, attributes)?.let { return it }
                }
                val legacyFile = app?.container?.customRingtoneStore?.takeIf { it.exists() }?.file
                if (legacyFile != null) {
                    fromFile(legacyFile, attributes)?.let { return it }
                }
                builtIn(context, R.raw.ring_morning, attributes)
            }

            else -> {
                val resId = when (ringtone) {
                    AlarmRingtone.BREEZE -> R.raw.ring_breeze
                    AlarmRingtone.BELL -> R.raw.ring_bell
                    else -> R.raw.ring_morning
                }
                builtIn(context, resId, attributes)
            }
        }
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
