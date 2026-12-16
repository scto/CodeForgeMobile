/**
 * Modul: :code-plugins:local-history
 *
 * Ablage der Stände: `<basis>/<relativer Pfad>/<Zeitstempel in ms>.txt`. Gleicher Inhalt wie der letzte Stand wird
 * nicht erneut gespeichert; je Datei bleiben höchstens [HistoryLimits.maxEntries] Stände, keiner älter als
 * [HistoryLimits.maxAgeDays] Tage. Reines java.io – Unit-Tests mit einem temporären Ordner.
 */
package com.codeforge.plugin.localhistory

import java.io.File

/** Ein gespeicherter Stand einer Datei. */
data class HistoryEntry(val relativePath: String, val timestamp: Long, val size: Long, val file: File)

/** Grenzen der Historie. */
data class HistoryLimits(val maxEntries: Int = 50, val maxAgeDays: Int = 30, val maxFileBytes: Long = 1_048_576)

class HistoryStore(private val base: File) {

    /** Speichert [text] als neuen Stand von [relativePath]; `null`, wenn nichts gespeichert wurde. */
    fun record(relativePath: String, text: String, now: Long, limits: HistoryLimits): HistoryEntry? {
        val dir = dirOf(relativePath) ?: return null
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (bytes.size > limits.maxFileBytes) return null
        val latest = entries(relativePath).firstOrNull()
        if (latest != null && latest.size == bytes.size.toLong() && latest.file.readBytes().contentEquals(bytes)) return null
        dir.mkdirs()
        var stamp = now
        while (File(dir, "$stamp$SUFFIX").exists()) stamp++
        val file = File(dir, "$stamp$SUFFIX").apply { writeBytes(bytes) }
        prune(relativePath, now, limits)
        return HistoryEntry(relativePath, stamp, bytes.size.toLong(), file)
    }

    /** Stände von [relativePath], neueste zuerst. */
    fun entries(relativePath: String): List<HistoryEntry> {
        val dir = dirOf(relativePath) ?: return emptyList()
        return dir.listFiles { f -> f.isFile && f.name.endsWith(SUFFIX) }.orEmpty()
            .mapNotNull { f -> f.name.removeSuffix(SUFFIX).toLongOrNull()?.let { HistoryEntry(relativePath, it, f.length(), f) } }
            .sortedByDescending { it.timestamp }
    }

    /** Inhalt eines Stands. */
    fun read(entry: HistoryEntry): String = entry.file.readText(Charsets.UTF_8)

    /** Löscht alle Stände von [relativePath]. */
    fun clear(relativePath: String) {
        dirOf(relativePath)?.listFiles { f -> f.isFile && f.name.endsWith(SUFFIX) }?.forEach { it.delete() }
    }

    /** Anzahl und Gesamtgröße aller Stände des Projekts. */
    fun usage(): Pair<Int, Long> {
        val files = base.walkTopDown().filter { it.isFile && it.name.endsWith(SUFFIX) }.toList()
        return files.size to files.sumOf { it.length() }
    }

    // Entfernt zu alte und überzählige Stände (der neueste bleibt immer).
    private fun prune(relativePath: String, now: Long, limits: HistoryLimits) {
        val cutoff = now - limits.maxAgeDays * DAY_MS
        entries(relativePath).drop(1).withIndex()
            .filter { (i, e) -> i + 1 >= limits.maxEntries || e.timestamp < cutoff }
            .forEach { it.value.file.delete() }
    }

    // Nur relative Pfade innerhalb der Ablage (kein „..“, kein absoluter Pfad).
    private fun dirOf(relativePath: String): File? {
        val clean = relativePath.replace('\\', '/').trim('/')
        if (clean.isEmpty() || clean.split('/').any { it == ".." || it == "." || it.isEmpty() }) return null
        return File(base, clean)
    }

    companion object {
        const val SUFFIX = ".txt"
        private const val DAY_MS = 86_400_000L
        private const val MAX_NAME = 40

        /** Ordnername je Projekt: lesbarer Name plus Kurz-Hash des absoluten Pfads. */
        fun projectKey(projectRoot: String): String {
            val name = File(projectRoot).name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(MAX_NAME).ifEmpty { "projekt" }
            return "$name-" + Integer.toHexString(projectRoot.trimEnd('/').hashCode())
        }
    }
}
