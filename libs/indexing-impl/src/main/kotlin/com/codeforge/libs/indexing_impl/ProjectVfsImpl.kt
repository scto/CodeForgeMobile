/**
 * Modul: :libs:indexing-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.indexing_impl

import com.codeforge.libs.indexing_api.BufferSource
import com.codeforge.libs.indexing_api.IndexChange
import com.codeforge.libs.indexing_api.IndexedFile
import com.codeforge.libs.indexing_api.ProjectIndex
import com.codeforge.libs.indexing_api.ProjectIndexer
import com.codeforge.libs.indexing_api.ProjectVfs
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Standard-VFS über dem [ProjectIndexer]. Der Inhalts-Cache ist ein LRU mit Zeichenbudget [maxCachedChars];
 * ein Eintrag gilt, solange Größe und Änderungszeit der Datei gleich sind. Binärdateien werden als
 * „kein Text“ gemerkt, damit sie nicht wiederholt gelesen werden.
 */
@Singleton
class ProjectVfsImpl internal constructor(
    private val indexer: ProjectIndexer,
    private val maxCachedChars: Long,
) : ProjectVfs {

    // text == null: Datei ist kein Text (binär, kein UTF-8) – ebenfalls gecacht.
    private class Entry(val size: Long, val modified: Long, val text: String?)

    private val cache = LinkedHashMap<String, Entry>(INITIAL_CAPACITY, LOAD_FACTOR, true)
    private var cachedChars = 0L
    private val sources = CopyOnWriteArrayList<BufferSource>()

    @Inject constructor(indexer: ProjectIndexer) : this(indexer, DEFAULT_CACHE_CHARS)

    override suspend fun files(rootPath: String): List<IndexedFile> = index(rootPath).getOrNull()?.files.orEmpty()

    override suspend fun index(rootPath: String): Result<ProjectIndex> = indexer.index(rootPath)

    override fun cachedFiles(rootPath: String): List<IndexedFile>? = indexer.cached(rootPath)?.files

    override fun readText(path: String, maxBytes: Long): String? {
        val file = File(path)
        return unsaved(path) ?: file.takeIf { it.isFile }?.let { cachedOrRead(it.path, it.length(), it.lastModified(), maxBytes) }
    }

    override fun readText(file: IndexedFile, maxBytes: Long): String? {
        unsaved(file.path)?.let { return it }
        return cachedOrRead(file.path, file.sizeBytes, file.lastModified, maxBytes)
    }

    override fun hasUnsavedBuffer(path: String): Boolean = unsaved(path) != null

    override fun registerBufferSource(source: BufferSource): AutoCloseable {
        sources += source
        return AutoCloseable { sources -= source }
    }

    override fun changes(rootPath: String): Flow<IndexChange> = indexer.changes(rootPath)

    /** Anzahl gecachter Zeichen (Tests, Diagnose). */
    internal fun cachedCharCount(): Long = synchronized(cache) { cachedChars }

    private fun unsaved(path: String): String? {
        if (sources.isEmpty()) return null
        val normalized = File(path).absoluteFile.normalize().path
        return sources.firstNotNullOfOrNull { runCatching { it.unsavedText(normalized) }.getOrNull() }
    }

    private fun cachedOrRead(path: String, size: Long, modified: Long, maxBytes: Long): String? {
        if (size > maxBytes) return null
        val hit = synchronized(cache) { cache[path]?.takeIf { it.size == size && it.modified == modified } }
        if (hit != null) return hit.text
        val text = decode(File(path))
        remember(path, Entry(size, modified, text))
        return text
    }

    private fun remember(path: String, entry: Entry) {
        val length = entry.text?.length?.toLong() ?: 0L
        if (length > maxCachedChars / 2) return // Riesendateien verdrängen nicht den ganzen Cache.
        synchronized(cache) {
            cache.put(path, entry)?.let { cachedChars -= it.text?.length ?: 0 }
            cachedChars += length
            val entries = cache.entries.iterator()
            while (cachedChars > maxCachedChars && entries.hasNext()) {
                val oldest = entries.next()
                cachedChars -= oldest.value.text?.length ?: 0
                entries.remove()
            }
        }
    }

    private companion object {
        // ~24 Mio. Zeichen ≈ 48 MB (UTF-16) – reicht für die Quellen großer Projekte.
        const val DEFAULT_CACHE_CHARS = 24_000_000L
        const val INITIAL_CAPACITY = 1024
        const val LOAD_FACTOR = 0.75f
        const val BINARY_PROBE_BYTES = 8_000

        fun decode(file: File): String? {
            val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
            val probe = minOf(bytes.size, BINARY_PROBE_BYTES)
            for (i in 0 until probe) if (bytes[i] == 0.toByte()) return null
            return try {
                StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
            } catch (_: CharacterCodingException) {
                null
            }
        }
    }
}
