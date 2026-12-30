package com.zenkit.clock.alarm

import java.io.File
import java.io.InputStream

/**
 * Single-slot storage for a user-imported alarm ringtone.
 * The audio is copied into app-private storage so no storage permission is needed and the picked
 * document (SAF URI) can be released right after import.
 */
class CustomRingtoneStore(val directory: File) {
    val file: File
        get() = File(directory, FILE_NAME)

    /** True when a non-empty imported file is present. */
    fun exists(): Boolean = file.isFile && file.length() > 0L

    /** Per-entry private audio file for the custom ringtone library. */
    fun fileFor(id: Long): File = File(directory, "${LIBRARY_PREFIX}$id")

    /** True when a non-empty private copy exists for [id]. */
    fun existsFor(id: Long): Boolean = fileFor(id).let { it.isFile && it.length() > 0L }

    /**
     * Copies [input] into a temporary file and atomically replaces the stored ringtone.
     * Returns false (keeping any previous file intact) when the copy fails or yields an empty file.
     */
    fun save(input: InputStream): Boolean = saveTo(file, input)

    /** Copies [input] into the library slot for [id] using the same atomic replace protocol. */
    fun saveWithId(id: Long, input: InputStream): Boolean = saveTo(fileFor(id), input)

    /** Removes the private copy for [id] together with any leftover temp/backup files. */
    fun delete(id: Long) {
        deleteTarget(fileFor(id))
    }

    private fun saveTo(target: File, input: InputStream): Boolean {
        if (!directory.exists() && !directory.mkdirs()) return false
        val temp = File(directory, "${target.name}.tmp")
        val backup = File(directory, "${target.name}.bak")
        val copied = runCatching {
            temp.delete()
            input.use { source -> temp.outputStream().use { sink -> source.copyTo(sink) } }
            temp.length() > 0L
        }.getOrDefault(false)
        if (!copied) {
            temp.delete()
            return false
        }
        backup.delete()
        // Move the previous file aside first so a failed rename cannot lose the user's ringtone.
        if (target.exists() && !target.renameTo(backup)) {
            temp.delete()
            return false
        }
        if (!temp.renameTo(target)) {
            temp.delete()
            if (backup.exists()) backup.renameTo(target)
            return false
        }
        backup.delete()
        return true
    }

    /** Removes the active single-slot ringtone (and any leftover temporary files). */
    fun clear() {
        deleteTarget(file)
    }

    private fun deleteTarget(target: File) {
        runCatching {
            target.delete()
            File(directory, "${target.name}.tmp").delete()
            File(directory, "${target.name}.bak").delete()
        }
    }

    companion object {
        const val FILE_NAME = "custom_ringtone"
        const val LIBRARY_PREFIX = "custom_ringtone_"
        const val PRIVATE_URI_PREFIX = "private://"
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
