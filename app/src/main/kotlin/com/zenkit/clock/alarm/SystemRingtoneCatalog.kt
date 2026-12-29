package com.zenkit.clock.alarm

import android.content.Context
import android.media.RingtoneManager
import java.text.Collator
import java.util.Locale

data class SystemRingtone(
    val uri: String,
    val title: String,
)

/**
 * Lists every selectable sound from the device's system ringtone database.
 * Each ringtone type (alarm, incoming call, notification) is queried independently so a missing
 * type on some ROMs does not hide the others.
 */
object SystemRingtoneCatalog {
    val TYPES: List<Int> = listOf(
        RingtoneManager.TYPE_ALARM,
        RingtoneManager.TYPE_RINGTONE,
        RingtoneManager.TYPE_NOTIFICATION,
    )

    fun load(context: Context): List<SystemRingtone> {
        val collected = ArrayList<SystemRingtone>()
        TYPES.forEach { type ->
            runCatching {
                val manager = RingtoneManager(context).apply { setType(type) }
                val cursor = manager.cursor ?: return@runCatching
                cursor.use { c ->
                    for (index in 0 until c.count) {
                        val uri = manager.getRingtoneUri(index) ?: continue
                        val title = runCatching {
                            RingtoneManager.getRingtone(context, uri)?.getTitle(context)
                        }.getOrNull()?.trim().orEmpty()
                        if (title.isNotEmpty()) collected += SystemRingtone(uri.toString(), title)
                    }
                }
            }
        }
        return merge(collected)
    }

    /** Pure merge: trims, drops blanks, de-duplicates by URI and sorts by title. */
    internal fun merge(items: List<SystemRingtone>): List<SystemRingtone> {
        val collator = Collator.getInstance(Locale.CHINA)
        return items
            .map { SystemRingtone(it.uri.trim(), it.title.trim()) }
            .filter { it.uri.isNotEmpty() && it.title.isNotEmpty() }
            .distinctBy { it.uri }
            .sortedWith { a, b ->
                val byTitle = collator.compare(a.title, b.title)
                if (byTitle != 0) byTitle else a.uri.compareTo(b.uri)
            }
    }
}
