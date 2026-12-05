/**
 * Modul: :libs:indexing-api
 * @author Thomas Schmid
 */
package com.codeforge.libs.indexing_api

/**
 * Unscharfe Dateisuche („Datei schnell öffnen“, wie Strg+P in VS Code): Die Zeichen der Suche müssen in
 * dieser Reihenfolge im relativen Pfad vorkommen. Treffer im Dateinamen, an Wortanfängen (`/`, `.`, `_`, `-`,
 * Großbuchstabe) und zusammenhängende Treffer zählen mehr; kürzere Pfade gewinnen bei Gleichstand.
 */
object FileNameMatcher {

    /** Ein Treffer mit Punktzahl und den getroffenen Zeichenpositionen im relativen Pfad. */
    data class Match(val file: IndexedFile, val score: Int, val positions: List<Int>)

    private const val NAME_BONUS = 12
    private const val BOUNDARY_BONUS = 8
    private const val CONSECUTIVE_BONUS = 6
    private const val EXACT_NAME_BONUS = 100
    private const val PREFIX_NAME_BONUS = 40
    private const val DEFAULT_LIMIT = 200

    /** Beste Treffer für [query] (höchstens [limit]); leere Suche liefert nichts. */
    fun search(files: List<IndexedFile>, query: String, limit: Int = DEFAULT_LIMIT): List<Match> {
        val q = query.trim().replace('\\', '/')
        if (q.isEmpty()) return emptyList()
        return files.asSequence()
            .mapNotNull { match(it, q) }
            .sortedWith(compareByDescending<Match> { it.score }.thenBy { it.file.relativePath.length }.thenBy { it.file.relativePath })
            .take(limit)
            .toList()
    }

    /** Treffer von [query] in [file] oder `null`. */
    fun match(file: IndexedFile, query: String): Match? {
        val path = file.relativePath
        val nameStart = path.lastIndexOf('/') + 1
        // Zuerst nur im Dateinamen versuchen (besser), sonst im ganzen Pfad.
        val positions = positions(path, query, nameStart) ?: positions(path, query, 0) ?: return null
        return Match(file, score(path, query, positions, nameStart), positions)
    }

    private fun positions(path: String, query: String, from: Int): List<Int>? {
        val result = ArrayList<Int>(query.length)
        var i = from
        for (c in query) {
            val found = indexOfIgnoreCase(path, c, i)
            if (found < 0) return null
            result += found
            i = found + 1
        }
        return result
    }

    private fun indexOfIgnoreCase(text: String, c: Char, from: Int): Int {
        for (i in from until text.length) if (text[i].equals(c, ignoreCase = true)) return i
        return -1
    }

    private fun score(path: String, query: String, positions: List<Int>, nameStart: Int): Int {
        var score = 0
        positions.forEachIndexed { index, pos ->
            if (pos >= nameStart) score += NAME_BONUS
            if (isBoundary(path, pos)) score += BOUNDARY_BONUS
            if (index > 0 && positions[index - 1] == pos - 1) score += CONSECUTIVE_BONUS
        }
        val name = path.substring(nameStart)
        val base = name.substringBeforeLast('.')
        when {
            base.equals(query, ignoreCase = true) || name.equals(query, ignoreCase = true) -> score += EXACT_NAME_BONUS
            name.startsWith(query, ignoreCase = true) -> score += PREFIX_NAME_BONUS
        }
        return score
    }

    private fun isBoundary(path: String, pos: Int): Boolean {
        if (pos == 0) return true
        val prev = path[pos - 1]
        return prev == '/' || prev == '.' || prev == '_' || prev == '-' || (path[pos].isUpperCase() && prev.isLowerCase())
    }
}
