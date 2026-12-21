/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.android

import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspInlayHintKind
import com.codeforge.core.domain.model.LspPosition

/**
 * Parameternamen als Inlay-Hinweise wie in Android Studio, für Sprachserver ohne eigene Parameter-Hinweise
 * (z. B. kmp-lsp): Aufrufe im Quelltext finden, Parameter über `textDocument/signatureHelp` holen, Hinweise vor
 * positionsgebundenen Argumenten. Ein einfacher Name als Argument bekommt keinen Hinweis (wie in Android Studio).
 */
object ParameterHints {
    /** Höchstzahl der Aufrufe je Datei (nächste zum Cursor zuerst). */
    const val MAX_CALLS = 80

    private val KEYWORDS = setOf(
        "if", "when", "for", "while", "catch", "fun", "return", "super", "this", "switch", "synchronized", "try",
        "constructor", "init", "class", "interface", "object", "assert", "typeof", "sizeof",
    )
    private val PLAIN_NAME = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
    private val NAMED_ARG = Regex("""^[A-Za-z_][A-Za-z0-9_]*\s*=(?!=)""")
    private val DECLARATION_BEFORE = Regex("""(?:fun|void|new)\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?$""")

    /**
     * Ein Aufruf: [openParen] Offset der Klammer, [callee] Name davor, [args] positionsgebundene Argumente
     * (Offset, Text) in Reihenfolge; `null` an einer Stelle = benanntes Argument (danach keine Zuordnung mehr).
     */
    data class Call(val openParen: Int, val callee: String, val args: List<Pair<Int, String>?>)

    /** Aufrufe mit mindestens einem Argument; Zeichenketten und Kommentare werden übersprungen. */
    fun calls(text: String): List<Call> {
        val out = ArrayList<Call>()
        val code = maskLiterals(text)
        var i = code.indexOf('(')
        while (i >= 0) {
            callAt(text, code, i)?.let(out::add)
            i = code.indexOf('(', i + 1)
        }
        return out
    }

    /** Parametername aus einer Signatur-Beschriftung (`name: Type` in Kotlin, `Type name` in Java). */
    fun parameterName(label: String): String {
        val trimmed = label.trim().removePrefix("vararg ").removePrefix("noinline ").removePrefix("crossinline ").trim()
        val name = if (':' in trimmed) trimmed.substringBefore(':') else trimmed.substringAfterLast(' ').removePrefix("...")
        return name.trim().takeIf { PLAIN_NAME.matches(it) }.orEmpty()
    }

    /** Hinweise für [call] mit den Parameter-Beschriftungen [labels]; [positionOf] rechnet Offsets in Positionen um. */
    fun hints(call: Call, labels: List<String>, positionOf: (Int) -> LspPosition): List<LspInlayHint> {
        // bis zum ersten benannten Argument und höchstens bis zum ersten vararg-Parameter
        val paired = call.args.zip(labels).takeWhile { (arg, _) -> arg != null }
        val varargAt = paired.indexOfFirst { (_, label) -> label.trimStart().startsWith("vararg") || "..." in label }
        val mapped = if (varargAt >= 0) paired.take(varargAt + 1) else paired
        return mapped.mapNotNull { (arg, label) ->
            val name = parameterName(label)
            val text = arg?.second.orEmpty()
            val skip = arg == null || name.isEmpty() || PLAIN_NAME.matches(text) || text.endsWith(".$name")
            if (skip) null else LspInlayHint(positionOf(arg!!.first), "$name:", LspInlayHintKind.PARAMETER)
        }
    }

    /** Offset → Position (0-basiert) über vorberechnete Zeilenanfänge. */
    fun positions(text: String): (Int) -> LspPosition {
        val starts = ArrayList<Int>().apply {
            add(0)
            text.forEachIndexed { i, c -> if (c == '\n') add(i + 1) }
        }
        return { offset ->
            val found = starts.binarySearch(offset)
            val line = (if (found >= 0) found else -found - 2).coerceAtLeast(0)
            LspPosition(line, offset - starts[line])
        }
    }

    private fun callAt(text: String, code: String, open: Int): Call? {
        var end = open - 1
        while (end >= 0 && code[end] == ' ') end--
        var start = end
        while (start >= 0 && (code[start].isLetterOrDigit() || code[start] == '_')) start--
        val callee = code.substring(start + 1, end + 1)
        val before = code.substring((start - 40).coerceAtLeast(0), start + 1)
        val invalid = callee.isEmpty() || callee[0].isDigit() || callee in KEYWORDS || DECLARATION_BEFORE.containsMatchIn(before)
        val args = if (invalid) null else arguments(text, code, open)
        return args?.takeIf { it.isNotEmpty() }?.let { Call(open, callee, it) }
    }

    // Argumente bis zur passenden Klammer; Kommas nur auf oberster Ebene.
    private fun arguments(text: String, code: String, open: Int): List<Pair<Int, String>?>? {
        val args = ArrayList<Pair<Int, String>?>()
        var depth = 0
        var argStart = open + 1
        var i = open + 1
        while (i < code.length) {
            when (code[i]) {
                '(', '[', '{' -> depth++
                ')', ']', '}' -> if (depth == 0) {
                    addArg(text, argStart, i, args)
                    return args
                } else {
                    depth--
                }
                ',' -> if (depth == 0) {
                    addArg(text, argStart, i, args)
                    argStart = i + 1
                }
            }
            i++
        }
        return null
    }

    private fun addArg(text: String, from: Int, to: Int, args: MutableList<Pair<Int, String>?>) {
        val raw = text.substring(from, to)
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val offset = from + raw.indexOfFirst { !it.isWhitespace() }
        args += if (NAMED_ARG.containsMatchIn(trimmed)) null else offset to trimmed
    }

    // Zeichenketten, Zeichen und Kommentare durch Leerzeichen ersetzen (gleiche Länge), damit Klammern darin nicht zählen.
    private fun maskLiterals(text: String): String {
        val out = StringBuilder(text)
        var i = 0
        while (i < text.length) {
            val end = literalEnd(text, i)
            if (end > i) blank(out, text[i] == '/', i, end)
            i = maxOf(end, i + 1)
        }
        return out.toString()
    }

    // Kommentare ganz, Zeichenketten ohne ihre Anführungszeichen; Zeilenumbrüche bleiben.
    private fun blank(out: StringBuilder, comment: Boolean, start: Int, end: Int) {
        val from = if (comment) start else start + 1
        val to = if (comment) end else end - 1
        for (k in from until to) {
            if (out[k] != '\n') out[k] = ' '
        }
    }

    // Ende (exklusiv) eines Literals oder Kommentars ab [i], sonst [i].
    private fun literalEnd(text: String, i: Int): Int = when {
        text.startsWith("//", i) -> text.indexOf('\n', i).let { if (it < 0) text.length else it }
        text.startsWith("/*", i) -> text.indexOf("*/", i + 2).let { if (it < 0) text.length else it + 2 }
        text.startsWith("\"\"\"", i) -> text.indexOf("\"\"\"", i + 3).let { if (it < 0) text.length else it + 3 }
        text[i] == '"' || text[i] == '\'' -> quotedEnd(text, i)
        else -> i
    }

    private fun quotedEnd(text: String, i: Int): Int {
        val quote = text[i]
        var k = i + 1
        while (k < text.length && text[k] != quote && text[k] != '\n') k += if (text[k] == '\\') 2 else 1
        return (k + 1).coerceAtMost(text.length)
    }
}
