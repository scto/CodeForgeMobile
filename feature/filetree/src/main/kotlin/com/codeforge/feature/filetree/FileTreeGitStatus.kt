/**
 * Modul: :feature:filetree
 * @author Thomas Schmid
 */
package com.codeforge.feature.filetree

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.model.GitFileStatus
import com.codeforge.core.domain.model.GitStatusEntry
import java.io.File

/** Git-Status für den Dateibaum: Dateien (absolute Pfade) und Ordner, die Änderungen enthalten. */
@Immutable
data class FileTreeGitStatus(
    val files: Map<String, GitFileStatus> = emptyMap(),
    val dirsWithChanges: Set<String> = emptySet(),
    /** Wurzel des Repositories (leer ohne Repository). */
    val repoRoot: String = "",
    /** Absolute Pfade der Dateien, die im Index als ausführbar stehen. */
    val executable: Set<String> = emptySet(),
) {
    companion object {
        val EMPTY = FileTreeGitStatus()

        private fun priority(s: GitFileStatus) = when (s) {
            GitFileStatus.CONFLICTING -> 4
            GitFileStatus.MODIFIED -> 3
            GitFileStatus.ADDED -> 2
            GitFileStatus.UNTRACKED -> 1
            GitFileStatus.DELETED -> 0
        }

        /** Übersetzt die Statuseinträge (relativ zum Repo) in absolute Pfade; bei Mehrfacheinträgen gewinnt der wichtigste. */
        fun from(repoRoot: String, entries: List<GitStatusEntry>, executablePaths: Set<String> = emptySet()): FileTreeGitStatus {
            val files = LinkedHashMap<String, GitFileStatus>()
            val dirs = LinkedHashSet<String>()
            val root = File(repoRoot).path
            for (entry in entries) {
                if (entry.status == GitFileStatus.DELETED) continue // Datei existiert nicht mehr im Baum
                val abs = File(root, entry.path).path
                val old = files[abs]
                if (old == null || priority(entry.status) > priority(old)) files[abs] = entry.status
                var parent = File(abs).parentFile
                while (parent != null && parent.path.length > root.length && parent.path.startsWith(root)) {
                    dirs += parent.path
                    parent = parent.parentFile
                }
            }
            val executable = executablePaths.mapTo(HashSet()) { File(root, it).path }
            return FileTreeGitStatus(files, dirs, root, executable)
        }
    }
}

/** Git-Aktionen im Kontextmenü des Dateibaums für eine Datei bzw. einen Ordner. */
@Immutable
data class FileTreeGitContext(
    /** Pfad relativ zum Repository. */
    val relativePath: String,
    /** Datei ist (vermutlich) versioniert, also nicht „untracked“. */
    val tracked: Boolean,
    /** Datei hat Änderungen, die sich vormerken lassen. */
    val changed: Boolean,
    /** Steht im Index als ausführbar. */
    val executable: Boolean,
    val isDirectory: Boolean,
)

/** Git-Kontext für [path] oder `null`, wenn der Pfad nicht in einem Repository liegt. */
fun FileTreeGitStatus.contextFor(path: String, isDirectory: Boolean): FileTreeGitContext? {
    val file = File(path).path
    val rel = file.removePrefix(repoRoot + File.separator).replace(File.separatorChar, '/')
    val inRepo = repoRoot.isNotEmpty() && file.startsWith(repoRoot + File.separator)
    if (!inRepo || rel == ".git" || rel.startsWith(".git/")) return null
    val status = files[file]
    return FileTreeGitContext(
        relativePath = rel,
        tracked = status != GitFileStatus.UNTRACKED,
        changed = status != null || (isDirectory && file in dirsWithChanges),
        executable = file in executable,
        isDirectory = isDirectory,
    )
}
