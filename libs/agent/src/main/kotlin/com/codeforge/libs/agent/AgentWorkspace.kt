/**
 * Modul: :libs:agent
 * @author Thomas Schmid
 *
 * Schmale Schnittstelle, über die der Agent das Projekt berührt. Pfade sind relativ zum Projektstamm; die
 * Implementierung (in der App über Dateibaum, LSP und Gradle-Anbindung) verantwortet, dass nichts außerhalb des
 * Projekts erreichbar ist.
 */
package com.codeforge.libs.agent

/** Eintrag eines Verzeichnisses. */
data class DirEntry(val name: String, val isDirectory: Boolean)

/** Treffer der Textsuche (1-basierte [line]). */
data class SearchHit(val path: String, val line: Int, val text: String)

/** Schweregrad einer Diagnose. */
enum class DiagnosticSeverity { ERROR, WARNING, INFO }

/** Diagnose (Fehler/Warnung) des Language Servers oder Builds (1-basierte [line]). */
data class AgentDiagnostic(val path: String, val line: Int, val severity: DiagnosticSeverity, val message: String)

/** Projektzugriff des Agenten. */
interface AgentWorkspace {
    /** Inhalt der Datei oder `null`, wenn sie nicht existiert. */
    suspend fun readFile(path: String): String?

    /** Schreibt die Datei (legt fehlende Ordner an). */
    suspend fun writeFile(path: String, content: String)

    /** Löscht Datei oder Ordner; `false`, wenn der Pfad nicht existiert. */
    suspend fun deletePath(path: String): Boolean

    /** Einträge des Ordners oder `null`, wenn er nicht existiert. */
    suspend fun listDir(path: String): List<DirEntry>?

    /** Sucht [query] (wörtlich, ohne Beachtung der Groß-/Kleinschreibung) in Textdateien unter [path]. */
    suspend fun searchText(query: String, path: String, maxResults: Int): List<SearchHit>

    /** Diagnosen für [path] oder, bei `null`, für das ganze Projekt. */
    suspend fun diagnostics(path: String?): List<AgentDiagnostic>

    /**
     * Alle Dateien unter [path] (rekursiv, ohne ausgeblendete Build-/VCS-Ordner), höchstens [maxResults], oder `null`,
     * wenn [path] nicht existiert. Die Standardumsetzung läuft über [listDir] und kennt weder Größe noch Änderungszeit.
     */
    suspend fun listFiles(path: String, maxResults: Int): List<FileInfo>? {
        val start = normalizeProjectPath(path)
        if (listDir(start) == null) return readFile(start)?.let { listOf(FileInfo(start)) }
        val out = ArrayList<FileInfo>()
        val pending = ArrayDeque(listOf(start))
        while (pending.isNotEmpty() && out.size < maxResults) {
            val dir = pending.removeFirst()
            for (e in listDir(dir).orEmpty()) {
                val child = childPath(dir, e.name)
                if (e.isDirectory) pending.addLast(child) else out += FileInfo(child)
            }
        }
        return out.take(maxResults)
    }

    /**
     * Sucht [regex] zeilenweise in Textdateien unter [path]; [include] filtert die relativen Dateipfade.
     * Die Standardumsetzung liest jede Datei über [readFile].
     */
    suspend fun searchRegex(regex: Regex, path: String, include: Regex?, maxResults: Int): List<SearchHit> {
        val hits = ArrayList<SearchHit>()
        val files = listFiles(path, MAX_REGEX_FILES).orEmpty().filter { include?.matches(it.path) ?: true }
        for (file in files) {
            if (hits.size >= maxResults) break
            val text = runCatching { readFile(file.path) }.getOrNull().orEmpty()
            collectRegexHits(text.lineSequence(), regex, file.path, hits, maxResults)
        }
        return hits
    }
}

private fun childPath(dir: String, name: String) = if (dir.isEmpty()) name else "$dir/$name"

/** Hängt Treffer von [regex] in [lines] an [hits] an, bis [maxResults] erreicht ist. */
internal fun collectRegexHits(lines: Sequence<String>, regex: Regex, path: String, hits: MutableList<SearchHit>, maxResults: Int) {
    for ((i, line) in lines.withIndex()) {
        if (hits.size >= maxResults) break
        if (regex.containsMatchIn(line)) hits += SearchHit(path, i + 1, line.trim().take(MAX_HIT_LINE))
    }
}

private const val MAX_HIT_LINE = 240

/** Datei des Projekts für Listen und Glob-Suche; [size]/[lastModified] sind 0, wenn unbekannt. */
data class FileInfo(val path: String, val size: Long = 0, val lastModified: Long = 0)

/** Obergrenze der Dateien, die eine Regex-Suche ohne eigene Umsetzung durchläuft. */
internal const val MAX_REGEX_FILES = 20_000

/**
 * Normalisiert einen vom Modell angegebenen Pfad: relativ, mit `/`, ohne `.`- und `..`-Segmente.
 * Wirft [ToolArgumentException] bei absoluten Pfaden und Versuchen, den Projektstamm zu verlassen.
 */
fun normalizeProjectPath(raw: String): String {
    val p = raw.trim().replace('\\', '/')
    if (p.startsWith("/") || Regex("^[A-Za-z]:").containsMatchIn(p)) {
        throw ToolArgumentException("Pfad muss relativ zum Projektstamm sein: $raw")
    }
    val parts = p.split('/').filter { it.isNotEmpty() && it != "." }
    if (parts.any { it == ".." }) throw ToolArgumentException("Pfad verlässt das Projekt: $raw")
    return parts.joinToString("/")
}
