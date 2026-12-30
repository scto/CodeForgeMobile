package com.codeforge.core.data.repository

import org.eclipse.jgit.dircache.DirCacheEditor
import org.eclipse.jgit.dircache.DirCacheEntry
import org.eclipse.jgit.lib.ConfigConstants
import org.eclipse.jgit.lib.FileMode
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.util.FS
import java.io.File

/**
 * Ausführrechte (Git-Modus 100755) im Index und im Arbeitsverzeichnis.
 *
 * Auf Dateisystemen ohne Ausführrechte (gemeinsamer Speicher) muss `core.filemode = false` gelten, sonst speichert
 * `git add` ausführbare Dateien als 100644. Mit `false` übernimmt JGit den Modus aus dem Index; gesetzt wird er
 * dann ausdrücklich über [setExecutable] (wie `git update-index --chmod=+x`).
 */
internal object GitFileModes {

    private val SCRIPT_EXTENSIONS = setOf("sh", "bash", "zsh", "ksh", "command")
    private val SCRIPT_NAMES = setOf("gradlew", "mvnw", "configure", "bootstrap", "install", "autogen")
    private const val SHEBANG_PROBE_BYTES = 2

    /**
     * Setzt `core.filemode = false`, wenn [fs] keine Ausführrechte kennt, die Konfiguration aber noch `true` sagt
     * (z. B. Repos, die vor dieser Korrektur oder mit einem anderen Programm angelegt wurden).
     * @return `true`, wenn die Konfiguration geändert wurde.
     */
    fun ensureConfig(repo: Repository, fs: FS): Boolean {
        if (fs.supportsExecute()) return false
        val cfg = repo.config
        val current = cfg.getBoolean(ConfigConstants.CONFIG_CORE_SECTION, ConfigConstants.CONFIG_KEY_FILEMODE, true)
        if (!current) return false
        cfg.setBoolean(ConfigConstants.CONFIG_CORE_SECTION, null, ConfigConstants.CONFIG_KEY_FILEMODE, false)
        cfg.save()
        return true
    }

    /** Pfade, die im Index als ausführbar (100755) stehen. */
    fun executablePaths(repo: Repository): Set<String> {
        val dc = repo.readDirCache()
        val result = HashSet<String>()
        for (i in 0 until dc.entryCount) {
            val e = dc.getEntry(i)
            if (e.stage == DirCacheEntry.STAGE_0 && e.fileMode == FileMode.EXECUTABLE_FILE) result += e.pathString
        }
        return result
    }

    /**
     * Setzt oder entfernt den Ausführ-Modus der [paths] im Index und – wo das Dateisystem es kann – an der Datei.
     * Pfade, die nicht (ohne Konflikt) im Index stehen, werden übersprungen.
     * @return die geänderten Pfade.
     */
    fun setExecutable(repo: Repository, fs: FS, paths: Collection<String>, executable: Boolean): List<String> {
        val wanted = if (executable) FileMode.EXECUTABLE_FILE else FileMode.REGULAR_FILE
        val changed = ArrayList<String>()
        val dc = repo.lockDirCache()
        try {
            val editor = dc.editor()
            for (path in paths.distinct()) {
                val mode = dc.getEntry(path)?.takeIf { it.stage == DirCacheEntry.STAGE_0 }?.fileMode
                val toggleable = mode == FileMode.REGULAR_FILE || mode == FileMode.EXECUTABLE_FILE
                if (!toggleable || mode == wanted) continue
                editor.add(object : DirCacheEditor.PathEdit(path) {
                    override fun apply(ent: DirCacheEntry) {
                        ent.fileMode = wanted
                    }
                })
                changed += path
            }
            editor.commit()
        } finally {
            dc.unlock()
        }
        if (fs.supportsExecute()) {
            for (path in paths) File(repo.workTree, path).takeIf { it.isFile }?.let { fs.setExecute(it, executable) }
        }
        return changed
    }

    /**
     * Stellt die Ausführrechte des Arbeitsverzeichnisses nach dem Index wieder her (z. B. nach dem Kopieren eines
     * Projekts oder dem Entpacken eines Archivs). Auf Dateisystemen ohne Ausführrechte passiert nichts.
     * @return Zahl der Dateien, die ausführbar gemacht wurden.
     */
    fun restore(repo: Repository, fs: FS): Int {
        if (!fs.supportsExecute()) return 0
        var count = 0
        for (path in executablePaths(repo)) {
            val file = File(repo.workTree, path)
            if (file.isFile && !fs.canExecute(file) && fs.setExecute(file, true)) count++
        }
        return count
    }

    /**
     * Ob [file] wie ein Skript aussieht, das ausführbar sein sollte: `gradlew` & Co., Shell-Endungen oder eine
     * Shebang-Zeile (`#!`).
     */
    fun looksExecutable(file: File): Boolean {
        if (!file.isFile) return false
        val name = file.name
        if (name in SCRIPT_NAMES || name.substringAfterLast('.', "").lowercase() in SCRIPT_EXTENSIONS) return true
        return runCatching {
            file.inputStream().use { input ->
                val head = ByteArray(SHEBANG_PROBE_BYTES)
                input.read(head) == SHEBANG_PROBE_BYTES && head[0] == '#'.code.toByte() && head[1] == '!'.code.toByte()
            }
        }.getOrDefault(false)
    }

    /**
     * Markiert neu in den Index aufgenommene Skripte als ausführbar, wenn das Dateisystem den Modus nicht liefern
     * kann (gemeinsamer Speicher). Auf normalen Dateisystemen entscheidet das echte Ausführrecht.
     * @return die markierten Pfade.
     */
    fun markNewScripts(repo: Repository, fs: FS, newPaths: Collection<String>): List<String> {
        if (fs.supportsExecute() || newPaths.isEmpty()) return emptyList()
        val candidates = newPaths.filter { looksExecutable(File(repo.workTree, it)) }
        return if (candidates.isEmpty()) emptyList() else setExecutable(repo, fs, candidates, executable = true)
    }

    /** Pfade, die im Index bisher nicht (auf Stufe 0) vorhanden sind. */
    fun notInIndex(repo: Repository, paths: Collection<String>): List<String> {
        val dc = repo.readDirCache()
        return paths.filter { dc.getEntry(it) == null }
    }
}
