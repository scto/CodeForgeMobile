package com.codeforge.core.data.repository

import java.io.File
import java.util.Locale

/** Grenzen für Dateien, die als Text geöffnet werden (Editor, Plugins, Agent). */
object TextFileLimits {
    /** Größte Datei, die als Text geladen wird (10 MB). */
    const val MAX_TEXT_BYTES: Long = 10L * 1024 * 1024

    private const val PROBE_BYTES = 8 * 1024
    private const val BYTES_PER_MB = 1024.0 * 1024.0

    /** Größe in MB mit einer Nachkommastelle, z. B. „63.4“. */
    fun megabytes(bytes: Long): String = String.format(Locale.ROOT, "%.1f", bytes / BYTES_PER_MB)

    /** Binärdatei, wenn die ersten 8 KB ein NUL-Byte enthalten (wie `git` und `grep -I`). */
    fun looksBinary(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val buffer = ByteArray(PROBE_BYTES)
            val read = input.read(buffer)
            read > 0 && (0 until read).any { buffer[it] == 0.toByte() }
        }
    }.getOrDefault(false)
}
