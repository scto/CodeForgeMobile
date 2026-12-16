/**
 * Modul: :code-plugins:editorconfig
 *
 * Wendet die Speicher-Regeln der EditorConfig auf einen Text an (Zeilenenden, Leerraum am Zeilenende, letzte Zeile)
 * und beschreibt Einrückung und Regeln kurz für die Statusleiste.
 */
package com.codeforge.plugin.editorconfig

import com.codeforge.core.domain.extension.ide.IdeTextEdit

/** Einrückung für den Editor: Breite und echte Tabulatoren, oder `null`, wenn die EditorConfig nichts festlegt. */
data class EcIndent(val size: Int, val hardTabs: Boolean)

object EditorConfigFixer {
    private const val MIN_INDENT = 1
    private const val MAX_INDENT = 16
    private const val DEFAULT_INDENT = 4
    private val TRAILING = Regex("[ \\t]+$")

    /** Neuer Text nach den Regeln aus [props]; unverändert, wenn keine Regel greift. */
    fun apply(text: String, props: Map<String, String>): String {
        val eol = when (props[EditorConfig.END_OF_LINE]) {
            "lf" -> "\n"
            "crlf" -> "\r\n"
            "cr" -> "\r"
            else -> null
        }
        val trim = props[EditorConfig.TRIM_TRAILING_WHITESPACE] == "true"
        val finalNewline = props[EditorConfig.INSERT_FINAL_NEWLINE]
        if (eol == null && !trim && finalNewline == null) return text
        val target = eol ?: detectEol(text)
        val lines = text.split("\r\n", "\n", "\r").toMutableList()
        val hadFinal = lines.size > 1 && lines.last().isEmpty()
        if (hadFinal) lines.removeAt(lines.lastIndex)
        if (trim) lines.replaceAll { TRAILING.replace(it, "") }
        val body = lines.joinToString(target)
        return when (finalNewline) {
            "true" -> if (body.isEmpty()) body else body + target
            "false" -> body.trimEnd('\r', '\n')
            else -> if (hadFinal) body + target else body
        }
    }

    /** Eine einzige Änderung zwischen [old] und [new] (gemeinsamer Anfang und gemeinsames Ende bleiben stehen). */
    fun minimalEdit(old: String, new: String): IdeTextEdit? {
        if (old == new) return null
        var prefix = 0
        val max = minOf(old.length, new.length)
        while (prefix < max && old[prefix] == new[prefix]) prefix++
        var suffix = 0
        while (suffix < max - prefix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
        return IdeTextEdit(prefix, old.length - suffix, new.substring(prefix, new.length - suffix))
    }

    /** Einrückung aus `indent_style`, `indent_size` und `tab_width`. */
    fun indent(props: Map<String, String>): EcIndent? {
        val style = props[EditorConfig.INDENT_STYLE]
        val size = (props[EditorConfig.INDENT_SIZE]?.toIntOrNull() ?: props[EditorConfig.TAB_WIDTH]?.toIntOrNull())
            ?.coerceIn(MIN_INDENT, MAX_INDENT)
        if (style == null && size == null) return null
        return EcIndent(size ?: DEFAULT_INDENT, style == "tab")
    }

    /** Kurztext für die Statusleiste, z. B. „EC ␣4 LF“ oder „EC ⇥4 CRLF“. */
    fun summary(props: Map<String, String>): String? {
        if (props.isEmpty()) return null
        val parts = mutableListOf("EC")
        indent(props)?.let { parts += (if (it.hardTabs) "⇥" else "␣") + it.size }
        props[EditorConfig.END_OF_LINE]?.let { parts += it.uppercase() }
        return parts.joinToString(" ")
    }

    /** Ausführliche Liste aller Eigenschaften, eine je Zeile. */
    fun details(props: Map<String, String>): String =
        if (props.isEmpty()) "Keine EditorConfig-Regeln für diese Datei" else props.entries.joinToString("\n") { "${it.key} = ${it.value}" }

    private fun detectEol(text: String): String = when {
        "\r\n" in text -> "\r\n"
        '\n' in text -> "\n"
        '\r' in text -> "\r"
        else -> "\n"
    }
}
