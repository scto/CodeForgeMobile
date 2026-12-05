/**
 * Modul: :libs:indexing-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.indexing_impl

import com.codeforge.libs.indexing_api.IndexChange
import com.codeforge.libs.indexing_api.IndexedFileKind
import com.codeforge.libs.indexing_api.ProjectIndex
import java.io.File

/**
 * Übernimmt Änderungen an einzelnen Pfaden in einen bestehenden [ProjectIndex] (blockierend, testbar):
 * Dateien werden neu gelesen, Ordner neu gescannt, Gelöschtes entfernt. Module, Kataloge und Repositories
 * werden nur neu abgeleitet, wenn Build-, Settings- oder Katalogdateien betroffen sind.
 */
object IncrementalIndexUpdate {

    private val STRUCTURAL_KINDS = setOf(
        IndexedFileKind.GRADLE_BUILD,
        IndexedFileKind.GRADLE_SETTINGS,
        IndexedFileKind.VERSION_CATALOG
    )

    /** Ergebnis: neuer Index und die Änderung (leer, wenn sich nichts geändert hat). */
    data class Result(val index: ProjectIndex, val change: IndexChange)

    /** Wendet [changedPaths] auf [index] an. */
    fun apply(index: ProjectIndex, changedPaths: Collection<String>, nowMillis: Long = System.currentTimeMillis()): Result {
        val root = File(index.rootPath)
        val oldByPath = index.files.associateBy { it.path }
        val files = LinkedHashMap(oldByPath)
        val affectedOld = HashSet<String>()
        val freshPaths = HashSet<String>()

        for (raw in normalized(root, changedPaths)) {
            val prefix = raw + File.separator
            val keys = files.keys.iterator()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key == raw || key.startsWith(prefix)) {
                    affectedOld += key
                    keys.remove()
                }
            }
            val file = File(raw)
            val fresh = if (file.isDirectory) ProjectScanner.scanSubtree(root, file) else listOfNotNull(ProjectScanner.entry(root, file))
            fresh.forEach { entry ->
                files[entry.path] = entry
                freshPaths += entry.path
            }
        }

        val added = freshPaths.filter { it !in oldByPath }.sorted()
        val removed = affectedOld.filter { it !in freshPaths }.sorted()
        val modified = freshPaths.filter { path ->
            val old = oldByPath[path] ?: return@filter false
            val new = files.getValue(path)
            old.lastModified != new.lastModified || old.sizeBytes != new.sizeBytes
        }.sorted()
        val kinds = (added + modified).map { files.getValue(it).kind } + removed.map { oldByPath.getValue(it).kind }
        val structural = kinds.any { it in STRUCTURAL_KINDS }
        val change = IndexChange(index.rootPath, added, modified, removed, structural)
        if (change.isEmpty) return Result(index, change)

        val list = files.values.sortedBy { it.relativePath }
        val updated = if (structural) {
            ProjectIndexBuilder.derive(root, list, nowMillis)
        } else {
            index.copy(files = list, indexedAtMillis = nowMillis)
        }
        return Result(updated, change)
    }

    private fun normalized(root: File, paths: Collection<String>): List<String> =
        paths.map { File(it).absoluteFile.normalize() }
            .filter { !ProjectScanner.isIgnored(root, it) }
            .map { it.path }
            .distinct()
            // Ordner vor ihren Unterpfaden genügt einmal.
            .let { all -> all.filter { p -> all.all { other -> other == p || !p.startsWith(other + File.separator) } } }
}
