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

    /** Workspace-Datei (Projekt und Ordner-Ebene). */
    const val FILE = "workspace.json"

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
        return dirs.map { File(it, "$DIR/$FILE") }.filter { it.isFile }
    }
}
