/**
 * Modul: :feature:editor
 *
 * Regenbogen-Klammern für xedit (wie in Sora): `()`, `[]`, `{}` je Verschachtelungstiefe in einer eigenen Farbe.
 * Klammern in Zeichenketten (`"…"`, `'…'`, `` `…` ``) und nach `//` bzw. `#` am Zeilenanfang zählen nicht. Die Tiefe
 * am Anfang jeder Zeile wird gemerkt und ab einer Änderung verworfen.
 */
package com.codeforge.feature.editor.xedit

/** Eine Klammer in einer Zeile: Spalte (0-basiert) und Tiefe (0 = äußerste). */
internal data class BracketMark(val column: Int, val depth: Int)

internal object RainbowBrackets {
    private const val OPEN = "([{"
    private const val CLOSE = ")]}"

    /** Klammern von [text] ab Tiefe [startDepth]; Ergebnis: Marken und Tiefe am Zeilenende. */
    fun scan(text: String, startDepth: Int): Pair<List<BracketMark>, Int> {
        val marks = ArrayList<BracketMark>()
        var depth = startDepth
        var quote = 0.toChar()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                quote != 0.toChar() -> {
                    if (c == '\\') i++ else if (c == quote) quote = 0.toChar()
                }
                c == '"' || c == '\'' || c == '`' -> {
                    quote = c
                }
                c == '/' && text.getOrNull(i + 1) == '/' -> {
                    break
                }
                c in OPEN -> {
                    marks += BracketMark(i, depth)
                    depth++
                }
                c in CLOSE -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    marks += BracketMark(i, depth)
                }
            }
            i++
        }
        return marks to depth
    }
}

/** Gemerkte Tiefe am Anfang jeder Zeile (Index 0-basiert); [line] liefert den Text einer 1-basierten Zeile. */
internal class BracketDepthCache(private val maxCatchUp: Int = MAX_CATCH_UP) {
    private val depths = ArrayList<Int>()

    /** Verwirft alles ab Zeile [index] (0-basiert). */
    fun invalidateFrom(index: Int) {
        if (index < depths.size) depths.subList(index.coerceAtLeast(0), depths.size).clear()
    }

    /** Tiefe am Anfang von Zeile [index]; `null`, wenn sie zu weit entfernt ist. */
    fun depthAt(index: Int, line: (Int) -> String): Int? {
        if (index == 0) return 0
        if (index - depths.size > maxCatchUp) return null
        if (depths.isEmpty()) depths += 0
        while (depths.size <= index) {
            val previous = depths.size - 1
            depths += RainbowBrackets.scan(line(previous + 1), depths[previous]).second
        }
        return depths[index]
    }

    private companion object {
        const val MAX_CATCH_UP = 4000
    }
}
