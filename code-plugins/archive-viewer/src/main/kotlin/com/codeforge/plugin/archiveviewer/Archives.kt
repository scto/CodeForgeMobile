/**
 * Modul: :code-plugins:archive-viewer
 *
 * ZIP-artige Archive (ZIP, JAR, APK, AAR, AAB, VSIX, WAR) und TAR (auch .tar.gz/.tgz) sowie einzelne .gz lesen und
 * entpacken – reine Logik mit java.util.zip (ArchivesTest).
 */
package com.codeforge.plugin.archiveviewer

import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.ZipFile

/** Ein Eintrag im Archiv. */
data class ArchiveEntry(val name: String, val size: Long, val compressed: Long, val time: Long, val directory: Boolean)

/** Archivart. */
enum class ArchiveKind { ZIP, TAR, TAR_GZ, GZ }

object Archives {
    private val ZIP_EXT = setOf("zip", "jar", "apk", "aar", "aab", "vsix", "war", "ear", "xapk", "apks", "nupkg", "whl", "epub", "cbz", "docx", "xlsx", "pptx", "odt", "ods")
    private const val TAR_BLOCK = 512
    private const val NAME_LEN = 100
    private const val SIZE_OFFSET = 124
    private const val SIZE_LEN = 12
    private const val MTIME_OFFSET = 136
    private const val TYPE_OFFSET = 156
    private const val PREFIX_OFFSET = 345
    private const val PREFIX_LEN = 155
    private const val OCTAL = 8
    private const val MILLIS = 1000L
    const val MAX_TEXT = 1_048_576

    /** Art aus dem Dateinamen; `null` = kein unterstütztes Archiv. */
    fun kindOf(name: String): ArchiveKind? {
        val n = name.lowercase()
        return when {
            n.endsWith(".tar.gz") || n.endsWith(".tgz") -> ArchiveKind.TAR_GZ
            n.endsWith(".tar") -> ArchiveKind.TAR
            n.endsWith(".gz") -> ArchiveKind.GZ
            n.substringAfterLast('.') in ZIP_EXT -> ArchiveKind.ZIP
            else -> null
        }
    }

    /** Alle Einträge (Ordner eingeschlossen), nach Name sortiert. */
    fun list(file: File): List<ArchiveEntry> = when (kindOf(file.name) ?: throw IOException("Kein Archiv")) {
        ArchiveKind.ZIP -> ZipFile(file).use { z ->
            z.entries().asSequence().map { ArchiveEntry(it.name, it.size, it.compressedSize, it.time, it.isDirectory) }.toList()
        }
        ArchiveKind.TAR -> FileInputStream(file).use { tarEntries(BufferedInputStream(it)) }
        ArchiveKind.TAR_GZ -> GZIPInputStream(FileInputStream(file)).use { tarEntries(BufferedInputStream(it)) }
        ArchiveKind.GZ -> listOf(ArchiveEntry(file.name.removeSuffix(".gz").removeSuffix(".GZ"), -1, file.length(), file.lastModified(), false))
    }.sortedBy { it.name }

    /** Inhalt eines Eintrags (höchstens [max] Bytes). */
    fun read(file: File, name: String, max: Int = MAX_TEXT): ByteArray {
        var result: ByteArray? = null
        forEachEntry(file) { entry, input ->
            if (entry.name == name) {
                result = readLimited(input, max)
                false
            } else {
                true
            }
        }
        return result ?: throw IOException("Eintrag nicht gefunden: $name")
    }

    /**
     * Entpackt [names] (leer = alles) nach [target]. Pfade, die aus [target] hinausführen („..“, absolut), werden
     * übersprungen (Zip-Slip). Liefert die Anzahl geschriebener Dateien.
     */
    fun extract(file: File, target: File, names: Set<String> = emptySet()): Int {
        val root = target.canonicalFile
        var count = 0
        forEachEntry(file) { entry, input ->
            if (names.isNotEmpty() && entry.name !in names) return@forEachEntry true
            val out = File(root, entry.name).canonicalFile
            if (!out.path.startsWith(root.path + File.separator)) return@forEachEntry true
            if (entry.directory) {
                out.mkdirs()
            } else {
                out.parentFile?.mkdirs()
                out.outputStream().use { input.copyTo(it) }
                count++
            }
            true
        }
        return count
    }

    /** Ob die Bytes wie Text aussehen (keine NUL-Bytes, gültiges UTF-8 überwiegend). */
    fun looksLikeText(bytes: ByteArray): Boolean {
        val sample = bytes.copyOf(minOf(bytes.size, SNIFF))
        if (sample.any { it.toInt() == 0 }) return false
        val text = sample.toString(Charsets.UTF_8)
        return text.count { it == '�' } * BINARY_RATIO < text.length.coerceAtLeast(1)
    }

    private const val SNIFF = 8192
    private const val BINARY_RATIO = 50

    // Ruft [action] je Eintrag mit dem passenden Strom; `false` beendet die Schleife.
    private fun forEachEntry(file: File, action: (ArchiveEntry, InputStream) -> Boolean) {
        when (kindOf(file.name) ?: throw IOException("Kein Archiv")) {
            ArchiveKind.ZIP -> ZipFile(file).use { z ->
                for (e in z.entries()) {
                    val entry = ArchiveEntry(e.name, e.size, e.compressedSize, e.time, e.isDirectory)
                    val go = if (e.isDirectory) action(entry, java.io.ByteArrayInputStream(ByteArray(0))) else z.getInputStream(e).use { action(entry, it) }
                    if (!go) return
                }
            }
            ArchiveKind.TAR -> FileInputStream(file).use { tarWalk(BufferedInputStream(it), action) }
            ArchiveKind.TAR_GZ -> GZIPInputStream(FileInputStream(file)).use { tarWalk(BufferedInputStream(it), action) }
            ArchiveKind.GZ -> GZIPInputStream(FileInputStream(file)).use { action(list(file).single(), it) }
        }
    }

    private fun tarEntries(input: InputStream): List<ArchiveEntry> {
        val out = mutableListOf<ArchiveEntry>()
        tarWalk(input) { e, _ -> out += e; true }
        return out
    }

    // USTAR/GNU-TAR: 512-Byte-Kopf, Inhalt auf 512 aufgerundet, Ende bei zwei Null-Blöcken.
    private fun tarWalk(input: InputStream, action: (ArchiveEntry, InputStream) -> Boolean) {
        val header = ByteArray(TAR_BLOCK)
        var longName: String? = null
        while (readFully(input, header)) {
            if (header.all { it.toInt() == 0 }) break
            val size = octal(header, SIZE_OFFSET, SIZE_LEN)
            val type = header[TYPE_OFFSET].toInt().toChar()
            val body = BoundedInputStream(input, size)
            if (type == 'L') {
                longName = readLimited(body, size.toInt()).toString(Charsets.UTF_8).trimEnd('\u0000')
                skipRest(body, size)
                continue
            }
            val prefix = cString(header, PREFIX_OFFSET, PREFIX_LEN)
            val name = longName ?: listOf(prefix, cString(header, 0, NAME_LEN)).filter { it.isNotEmpty() }.joinToString("/")
            longName = null
            val entry = ArchiveEntry(name, size, size, octal(header, MTIME_OFFSET, SIZE_LEN) * MILLIS, type == '5' || name.endsWith("/"))
            val go = if (type == '0' || type == '\u0000' || type == '5') action(entry, body) else true
            skipRest(body, size)
            if (!go) return
        }
    }

    private fun skipRest(body: BoundedInputStream, size: Long) {
        body.drain()
        val pad = (TAR_BLOCK - size % TAR_BLOCK) % TAR_BLOCK
        skipFully(body.parent, pad)
    }

    private fun readFully(input: InputStream, buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) {
            val n = input.read(buf, off, buf.size - off)
            if (n < 0) return false
            off += n
        }
        return true
    }

    private fun readLimited(input: InputStream, max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(BUFFER)
        while (out.size() < max) {
            val n = input.read(buf, 0, minOf(buf.size, max - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun cString(b: ByteArray, off: Int, len: Int): String {
        var end = off
        while (end < off + len && b[end].toInt() != 0) end++
        return String(b, off, end - off, Charsets.UTF_8)
    }

    private fun octal(b: ByteArray, off: Int, len: Int): Long =
        cString(b, off, len).trim().ifEmpty { "0" }.toLongOrNull(OCTAL) ?: 0

    /** „812 B“, „24 KB“, „1,3 MB“. */
    fun size(bytes: Long): String = when {
        bytes < 0 -> "?"
        bytes < KB -> "$bytes B"
        bytes < KB * KB -> "${bytes / KB} KB"
        else -> String.format(java.util.Locale.GERMANY, "%.1f MB", bytes / (KB * KB).toDouble())
    }

    private const val KB = 1024L
    private const val BUFFER = 8192

    /** Überspringt genau [n] Bytes (ohne skipNBytes, das es erst ab Android 14 gibt). */
    fun skipFully(input: InputStream, n: Long) {
        var left = n
        while (left > 0) {
            val skipped = input.skip(left)
            if (skipped > 0) {
                left -= skipped
            } else if (input.read() >= 0) {
                left--
            } else {
                return
            }
        }
    }
}

/** Liest höchstens [limit] Bytes aus [parent]. */
class BoundedInputStream(val parent: InputStream, private val limit: Long) : InputStream() {
    private var left = limit

    override fun read(): Int {
        if (left <= 0) return -1
        val b = parent.read()
        if (b >= 0) left--
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (left <= 0) return -1
        val n = parent.read(b, off, minOf(len.toLong(), left).toInt())
        if (n > 0) left -= n
        return n
    }

    /** Überspringt den Rest. */
    fun drain() {
        if (left > 0) Archives.skipFully(parent, left)
        left = 0
    }

    override fun close() = Unit
}
