/**
 * Modul: :code-plugins:bookmarks
 *
 * Lesezeichen: Speicherformat (eine Zeile je Lesezeichen, Tab-getrennt), Umschalten, Nachbarn und Nachführen nach
 * Änderungen (Zeileninhalt in der Nähe suchen, wenn sich Zeilen verschoben haben). Reine Logik – BookmarksTest.
 */
package com.codeforge.plugin.bookmarks

/** Lesezeichen in [relativePath] (zum Projekt), Zeile [line] ab 0, [text] = Zeileninhalt beim Setzen (gekürzt). */
data class Bookmark(val relativePath: String, val line: Int, val text: String)

object Bookmarks {
    const val MAX_TEXT = 120
    private const val SEARCH_RADIUS = 200
    private const val FIELDS = 3

    /** Liest das Speicherformat; fehlerhafte Zeilen werden übersprungen. */
    fun decode(data: String): List<Bookmark> = data.lineSequence().mapNotNull { row ->
        val parts = row.split('\t', limit = FIELDS)
        val line = parts.getOrNull(1)?.toIntOrNull()
        when {
            parts.size < FIELDS - 1 || line == null || line < 0 || parts[0].isBlank() -> null
            else -> Bookmark(parts[0], line, parts.getOrElse(2) { "" })
        }
    }.toList()

    /** Schreibt das Speicherformat (Tabs und Zeilenumbrüche im Text werden zu Leerzeichen). */
    fun encode(list: List<Bookmark>): String = sorted(list).joinToString("\n") { b ->
        "${b.relativePath}\t${b.line}\t${clean(b.text)}"
    }

    /** Setzt oder entfernt das Lesezeichen in [line] von [relativePath]; [lineText] = aktueller Zeileninhalt. */
    fun toggle(list: List<Bookmark>, relativePath: String, line: Int, lineText: String): List<Bookmark> {
        val existing = list.firstOrNull { it.relativePath == relativePath && it.line == line }
        return if (existing != null) list - existing else sorted(list + Bookmark(relativePath, line, clean(lineText)))
    }

    /** Nächstes (oder mit [forward] = false vorheriges) Lesezeichen ab Datei/Zeile, über Dateigrenzen und rundherum. */
    fun neighbour(list: List<Bookmark>, relativePath: String?, line: Int, forward: Boolean): Bookmark? {
        val all = sorted(list)
        if (all.isEmpty()) return null
        val key = (relativePath ?: "") to line
        val after = all.filter { compare(it.relativePath to it.line, key) > 0 }
        val before = all.filter { compare(it.relativePath to it.line, key) < 0 }
        return if (forward) after.firstOrNull() ?: all.first() else before.lastOrNull() ?: all.last()
    }

    /**
     * Führt die Lesezeichen von [relativePath] im neuen Text [lines] nach: passt der gespeicherte Text nicht mehr zur
     * Zeile, wird die nächstgelegene Zeile mit gleichem Inhalt gesucht; ohne Treffer bleibt die Zeile (begrenzt auf
     * das Dateiende).
     */
    fun relocate(list: List<Bookmark>, relativePath: String, lines: List<String>): List<Bookmark> {
        if (lines.isEmpty()) return list
        val moved = list.map { b ->
            if (b.relativePath != relativePath) return@map b
            val wanted = b.text.trim()
            val line = b.line.coerceAtMost(lines.lastIndex)
            if (wanted.isEmpty() || clean(lines[line]).trim() == wanted) return@map b.copy(line = line)
            val hit = (1..SEARCH_RADIUS).asSequence()
                .flatMap { d -> sequenceOf(line - d, line + d) }
                .firstOrNull { it in lines.indices && clean(lines[it]).trim() == wanted }
            b.copy(line = hit ?: line)
        }
        return sorted(moved.distinctBy { it.relativePath to it.line })
    }

    /** Nach Datei und Zeile sortiert. */
    fun sorted(list: List<Bookmark>): List<Bookmark> = list.sortedWith(compareBy({ it.relativePath }, { it.line }))

    private fun compare(a: Pair<String, Int>, b: Pair<String, Int>): Int =
        a.first.compareTo(b.first).takeIf { it != 0 } ?: a.second.compareTo(b.second)

    private fun clean(text: String): String = text.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ').take(MAX_TEXT)
}
