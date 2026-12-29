package com.zenkit.clock.alarm

import java.io.File
import java.io.InputStream

/**
 * Single-slot storage for a user-imported alarm ringtone.
 * The audio is copied into app-private storage so no storage permission is needed and the picked
 * document (SAF URI) can be released right after import.
 */
class CustomRingtoneStore(private val directory: File) {
    val file: File
        get() = File(directory, FILE_NAME)

    /** True when a non-empty imported file is present. */
    fun exists(): Boolean = file.isFile && file.length() > 0L

    /**
     * Copies [input] into a temporary file and atomically replaces the stored ringtone.
     * Returns false (keeping any previous file intact) when the copy fails or yields an empty file.
     */
    fun save(input: InputStream): Boolean {
        if (!directory.exists() && !directory.mkdirs()) return false
        val temp = File(directory, "$FILE_NAME.tmp")
        val copied = runCatching {
            temp.delete()
            input.use { source -> temp.outputStream().use { sink -> source.copyTo(sink) } }
            temp.length() > 0L
        }.getOrDefault(false)
        if (!copied) {
            temp.delete()
            return false
        }
        val replaced = runCatching {
            if (file.exists()) file.delete()
            temp.renameTo(file)
        }.getOrDefault(false)
        temp.delete()
        return replaced
    }

    /** Removes the imported ringtone (and any leftover temporary file). */
    fun clear() {
        runCatching {
            file.delete()
            File(directory, "$FILE_NAME.tmp").delete()
        }
    }

    companion object {
        const val FILE_NAME = "custom_ringtone"
        const val DEFAULT_DISPLAY_NAME = "自定义铃声"
        private const val MAX_DISPLAY_NAME_LENGTH = 40

        /** Derives a short display name from a picked document's file name (drops path and extension). */
        fun displayNameFrom(fileName: String?): String {
            val base = fileName
                ?.substringAfterLast('/')
                ?.substringAfterLast('\\')
                ?.trim()
                ?.let { name -> if (name.contains('.')) name.substringBeforeLast('.') else name }
                ?.trim()
                .orEmpty()
            return base.take(MAX_DISPLAY_NAME_LENGTH).ifEmpty { DEFAULT_DISPLAY_NAME }
        }
    }
}
