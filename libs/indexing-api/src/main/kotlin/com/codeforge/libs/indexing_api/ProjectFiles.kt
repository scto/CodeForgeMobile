/**
 * Modul: :libs:indexing-api
 * @author Thomas Schmid
 */
package com.codeforge.libs.indexing_api

import java.io.File

/**
 * Gemeinsamer Zugang der Scanner (Java→Kotlin, XML→Compose, Layouts, Projekt-Info) zu den Projektdateien:
 * mit [ProjectVfs] aus dem Index (kein eigener Ordner-Durchlauf) und dem Inhalts-Cache, ohne VFS wie bisher
 * direkt von der Platte (Tests, Werkzeuge).
 */
object ProjectFiles {

    /**
     * Alle Dateien unterhalb der Projektwurzel [root], ohne Ordner aus [excludedDirs]. [root] muss die
     * Projektwurzel sein (das VFS indexiert sonst einen zweiten „Projekt“-Ordner).
     */
    suspend fun list(root: File, vfs: ProjectVfs?, excludedDirs: Set<String>): Sequence<File> {
        val indexed = vfs?.files(root.path).orEmpty()
        if (indexed.isEmpty()) {
            return root.walkTopDown().onEnter { it == root || it.name !in excludedDirs }.filter { it.isFile }
        }
        val base = root.absoluteFile.normalize().path + File.separator
        return indexed.asSequence()
            .filter { it.path.startsWith(base) }
            .filter { file -> file.path.substring(base.length).split(File.separatorChar).dropLast(1).none { it in excludedDirs } }
            .map { File(it.path) }
    }

    /** Text von [file] (VFS-Cache bzw. ungespeicherter Editor-Puffer, sonst Platte) oder `null`. */
    fun readText(file: File, vfs: ProjectVfs?): String? =
        vfs?.readText(file.path) ?: runCatching { file.readText() }.getOrNull()

    /** Anzahl nicht leerer Zeilen (0 bei Lesefehlern). */
    fun nonBlankLines(file: File, vfs: ProjectVfs?): Int =
        readText(file, vfs)?.lineSequence()?.count { it.isNotBlank() } ?: 0
}
