/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.config

import java.io.File

/** Wurzelordner und Ordner-Ebene eines Workspace (rein, ohne Android). */
object WorkspaceFolders {
    /** Ordner mit den Workspace-Dateien. */
    const val DIR = ".codeforge"

    /** Einstellungsdatei eines Ordners (wie `.vscode/settings.json` in VS Code). */
    const val FILE = "settings.json"

    /** Frühere Ordnerdatei; wird beim Lesen nach [FILE] übernommen. */
    const val LEGACY_FILE = "workspace.json"

    /**
     * Zusätzliche Wurzelordner aus `folders` (relativ zu [projectRoot] oder absolut), bereinigt: nur vorhandene Ordner,
     * ohne das Projekt selbst und ohne Doppelte.
     */
    fun resolve(projectRoot: String, folders: List<String>): List<File> {
        val root = File(projectRoot).absoluteFile.normalize()
        return folders.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { p -> (if (p.startsWith("/")) File(p) else File(root, p)).absoluteFile.normalize() }
            .filter { it.isDirectory && it != root }
            .distinct()
            .toList()
    }

    /**
     * Ordner-Workspace-Dateien für [path] innerhalb von [projectRoot], von außen nach innen (ohne die Projektdatei
     * selbst). Leer, wenn [path] nicht im Projekt liegt.
     */
    fun folderFiles(projectRoot: String, path: String): List<File> {
        val root = File(projectRoot).absoluteFile.normalize()
        val target = File(path).absoluteFile.normalize()
        if (!target.path.startsWith(root.path + File.separator)) return emptyList()
        val dirs = generateSequence(if (target.isDirectory) target else target.parentFile) { it.parentFile }
            .takeWhile { it != root && it.path.startsWith(root.path) }
            .toList()
            .asReversed()
        return dirs.mapNotNull { d -> File(d, "$DIR/$FILE").takeIf { it.isFile } ?: File(d, "$DIR/$LEGACY_FILE").takeIf { it.isFile } }
    }
}
