// Modul: :feature:welcome
package com.codeforge.feature.welcome

import com.codeforge.core.domain.model.RecentProject
import com.codeforge.core.domain.workspace.CfmWorkspaceFile
import java.io.File

/** Workspace-Dateien (`*.cfm-workspace`) auf dem Startbildschirm: finden, umbenennen, kopieren, löschen. */
internal object WelcomeWorkspaces {
    /** Ob [project] eine Workspace-Datei ist (sonst ein Ordner). */
    fun isWorkspace(project: RecentProject): Boolean = CfmWorkspaceFile.isWorkspaceFile(project.path)

    /** Eintrag für die Liste: Name aus dem Dateinamen, [RecentProject.moduleCount] = Zahl der Ordner. */
    fun entry(file: File, lastOpened: Long = file.lastModified()): RecentProject = RecentProject(
        id = file.absolutePath,
        name = CfmWorkspaceFile.nameOf(file),
        path = file.absolutePath,
        lastOpenedEpochMillis = lastOpened,
        moduleCount = runCatching { CfmWorkspaceFile.folders(file.readText(), file).size }.getOrDefault(0).coerceAtLeast(1),
    )

    /** Workspace-Dateien in [dir] (Vorgabeordner). */
    fun scan(dir: File): List<RecentProject> =
        dir.listFiles { f -> f.isFile && CfmWorkspaceFile.isWorkspaceFile(f.name) }.orEmpty().map { entry(it) }.sortedBy { it.name.lowercase() }

    /** Datei für [name] in [dir] (Endung wird ergänzt); `null` bei ungültigem Namen. */
    fun fileFor(dir: File, name: String): File? {
        val clean = name.trim().removeSuffix(CfmWorkspaceFile.EXTENSION)
        val valid = clean.isNotEmpty() && !clean.startsWith(".") && clean.none { it == '/' || it == '\\' }
        return if (valid) File(dir, clean + CfmWorkspaceFile.EXTENSION) else null
    }

    /** Benennt [file] in [name] um (gleicher Ordner); `null`, wenn der Name ungültig oder vergeben ist. */
    fun rename(file: File, name: String): File? {
        val target = fileFor(file.absoluteFile.parentFile ?: return null, name)?.takeUnless { it.exists() } ?: return null
        return target.takeIf { file.renameTo(it) }
    }

    /**
     * Kopiert [file] als [name] (gleicher Ordner); relative Ordner bleiben gültig, weil der Ordner gleich bleibt.
     * `null`, wenn der Name ungültig oder vergeben ist.
     */
    fun duplicate(file: File, name: String): File? {
        val target = fileFor(file.absoluteFile.parentFile ?: return null, name)?.takeUnless { it.exists() } ?: return null
        return runCatching { file.copyTo(target) }.getOrNull()
    }

    /** Freier Kopiename („name-kopie“, „name-kopie-2“ …). */
    fun copyName(file: File): String {
        val base = CfmWorkspaceFile.nameOf(file) + "-kopie"
        val dir = file.absoluteFile.parentFile ?: return base
        return generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base-$it" }
            .first { !File(dir, it + CfmWorkspaceFile.EXTENSION).exists() }
    }
}
