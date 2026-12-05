/**
 * Modul: :feature:search
 * @author Thomas Schmid
 */
package com.codeforge.feature.search

import com.codeforge.libs.code_tools.search.SearchFileSource
import com.codeforge.libs.indexing_api.IndexedFile
import com.codeforge.libs.indexing_api.IndexedFileKind
import com.codeforge.libs.indexing_api.ProjectIndex
import com.codeforge.libs.indexing_api.ProjectVfs
import com.codeforge.libs.indexing_api.moduleFor
import java.io.File

/**
 * Suche über das VFS: Dateiliste aus dem Index (ohne Ordner-Durchlauf), eingeschränkt auf [module] und [kind];
 * Inhalte aus dem Cache bzw. aus ungespeicherten Editor-Puffern.
 */
internal class VfsSearchSource(
    private val vfs: ProjectVfs,
    private val index: ProjectIndex,
    private val module: String?,
    private val kind: SearchKind,
) : SearchFileSource {

    private val byPath: Map<String, IndexedFile> by lazy { index.files.associateBy { it.path } }

    override fun files(root: File): List<File> = filter(index, module, kind).map { File(it.path) }

    override fun readText(file: File, maxBytes: Long): String? =
        byPath[file.path]?.let { vfs.readText(it, maxBytes) } ?: vfs.readText(file.path, maxBytes)

    companion object {
        private val GRADLE_KINDS = setOf(
            IndexedFileKind.GRADLE_BUILD,
            IndexedFileKind.GRADLE_SETTINGS,
            IndexedFileKind.GRADLE_SCRIPT,
            IndexedFileKind.VERSION_CATALOG,
            IndexedFileKind.GRADLE_PROPERTIES,
        )

        /** Dateien des Index, die zu Modul und Art passen (reine Logik, testbar). */
        fun filter(index: ProjectIndex, module: String?, kind: SearchKind): List<IndexedFile> {
            val target = module?.let { path -> index.modules.firstOrNull { it.gradlePath == path } }
            return index.files.filter { file ->
                matchesKind(file, kind) && (target == null || index.moduleFor(file.path) == target)
            }
        }

        private fun matchesKind(file: IndexedFile, kind: SearchKind): Boolean = when (kind) {
            SearchKind.ALL -> true
            SearchKind.KOTLIN -> file.kind == IndexedFileKind.KOTLIN_SOURCE
            SearchKind.JAVA -> file.kind == IndexedFileKind.JAVA_SOURCE
            SearchKind.XML -> file.name.endsWith(".xml")
            SearchKind.GRADLE -> file.kind in GRADLE_KINDS
        }
    }
}
