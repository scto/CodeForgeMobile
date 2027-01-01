package com.codeforge.core.data.repository

import com.codeforge.core.domain.editor.BookmarkFile
import com.codeforge.core.domain.repository.BookmarkRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Lesezeichen in `<projekt>/.codeforge/bookmarks.json` (siehe [BookmarkFile]). */
@Singleton
class BookmarkRepositoryImpl @Inject constructor() : BookmarkRepository {

    private val states = mutableMapOf<String, MutableStateFlow<Map<String, List<Int>>>>()
    private val writeLock = Mutex()

    override fun bookmarks(projectRoot: String): Flow<Map<String, List<Int>>> = state(projectRoot).asStateFlow()

    override suspend fun setBookmarks(projectRoot: String, path: String, lines: List<Int>) {
        val root = projectRoot.trimEnd('/')
        val normalized = lines.filter { it >= 0 }.distinct().sorted()
        val flow = state(root)
        if (flow.value[path].orEmpty() == normalized) return
        flow.update { current -> if (normalized.isEmpty()) current - path else current + (path to normalized) }
        writeLock.withLock { withContext(Dispatchers.IO) { write(root, flow.value) } }
    }

    private fun state(projectRoot: String): MutableStateFlow<Map<String, List<Int>>> {
        val root = projectRoot.trimEnd('/')
        return synchronized(states) { states.getOrPut(root) { MutableStateFlow(read(root)) } }
    }

    // Absolute Pfade im Speicher, relative in der Datei (Projekt bleibt verschiebbar).
    private fun read(root: String): Map<String, List<Int>> {
        val file = File(root, ".codeforge/${BookmarkFile.FILE_NAME}")
        val text = runCatching { file.takeIf { it.isFile }?.readText() }.getOrNull() ?: return emptyMap()
        return BookmarkFile.parse(text).mapKeys { (relative, _) -> "$root/$relative" }
    }

    private fun write(root: String, files: Map<String, List<Int>>) {
        val relative = files.mapNotNull { (path, lines) -> BookmarkFile.relativePath(root, path)?.let { it to lines } }.toMap()
        val file = File(root, ".codeforge/${BookmarkFile.FILE_NAME}")
        runCatching {
            if (relative.isEmpty()) {
                file.delete()
            } else {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(BookmarkFile.render(relative))
                if (!tmp.renameTo(file)) {
                    file.writeText(tmp.readText())
                    tmp.delete()
                }
            }
        }
    }
}
