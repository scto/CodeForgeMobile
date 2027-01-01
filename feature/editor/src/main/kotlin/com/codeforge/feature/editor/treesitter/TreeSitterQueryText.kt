/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.treesitter

/**
 * Bereinigt Tree-sitter-Queries vor dem Kompilieren: sora-editor lehnt jede Query mit Nicht-ASCII-Zeichen ab
 * („use non-ASCII characters in scm source is unexpected“) – auch in Kommentaren (z. B. deutsche Umlaute in
 * Plugin-Queries). Dann fällt die ganze Sprache auf TextMate zurück. Kommentare (`;` außerhalb von Zeichenketten)
 * werden deshalb auf ASCII gebracht; Zeichen in Zeichenketten bleiben unverändert.
 */
object TreeSitterQueryText {

    private const val ASCII_LIMIT = 128

    private val REPLACEMENTS = mapOf(
        'ä' to "ae", 'ö' to "oe", 'ü' to "ue", 'Ä' to "Ae", 'Ö' to "Oe", 'Ü' to "Ue", 'ß' to "ss",
        '…' to "...", '–' to "-", '—' to "-", '→' to "->", '„' to "\"", '“' to "\"", '”' to "\"",
    )

    /** [text] mit ASCII-Kommentaren; ohne Nicht-ASCII-Zeichen unverändert. */
    fun asciiComments(text: String): String {
        if (text.all { it.code < ASCII_LIMIT }) return text
        return text.lineSequence().joinToString("\n") { line -> asciiLine(line) }
    }

    private fun asciiLine(line: String): String {
        val start = commentStart(line) ?: return line
        val comment = buildString {
            line.substring(start).forEach { c -> if (c.code < ASCII_LIMIT) append(c) else append(REPLACEMENTS[c] ?: "?") }
        }
        return line.substring(0, start) + comment
    }

    // Index des `;`, das einen Kommentar beginnt (nicht in "…" und nicht escaped), sonst null.
    private fun commentStart(line: String): Int? {
        var inString = false
        var escaped = false
        line.forEachIndexed { i, c ->
            when {
                escaped -> escaped = false
                c == '\\' -> escaped = true
                c == '"' -> inString = !inString
                c == ';' && !inString -> return i
            }
        }
        return null
    }
}
