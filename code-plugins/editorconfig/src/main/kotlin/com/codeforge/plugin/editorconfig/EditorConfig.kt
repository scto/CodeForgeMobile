/**
 * Modul: :code-plugins:editorconfig
 *
 * EditorConfig nach https://spec.editorconfig.org (0.17): Dateien lesen, Glob-Muster der Abschnitte prüfen, wirksame
 * Eigenschaften einer Datei bestimmen. Reine Logik ohne Android – Unit-Tests in EditorConfigTest.
 */
package com.codeforge.plugin.editorconfig

/** Ein Abschnitt `[muster]` mit seinen Eigenschaften (Schlüssel klein geschrieben). */
data class EcSection(val pattern: String, val properties: Map<String, String>)

/** Eine `.editorconfig`: `root = true` in der Präambel beendet die Suche nach weiter oben liegenden Dateien. */
data class EcFile(val root: Boolean, val sections: List<EcSection>)

/** Eine gefundene Datei samt Ordner (absolut, mit `/`), auf den sich ihre Muster beziehen. */
data class EcSource(val directory: String, val file: EcFile)

object EditorConfig {
    const val FILE_NAME = ".editorconfig"
    const val INDENT_STYLE = "indent_style"
    const val INDENT_SIZE = "indent_size"
    const val TAB_WIDTH = "tab_width"
    const val END_OF_LINE = "end_of_line"
    const val CHARSET = "charset"
    const val TRIM_TRAILING_WHITESPACE = "trim_trailing_whitespace"
    const val INSERT_FINAL_NEWLINE = "insert_final_newline"
    const val MAX_LINE_LENGTH = "max_line_length"
    private const val UNSET = "unset"
    private const val MAX_PATTERN = 4096

    // Werte dieser Eigenschaften sind laut Spezifikation unabhängig von Groß-/Kleinschreibung.
    private val LOWERCASE_VALUES = setOf(INDENT_STYLE, INDENT_SIZE, TAB_WIDTH, END_OF_LINE, CHARSET,
        TRIM_TRAILING_WHITESPACE, INSERT_FINAL_NEWLINE, MAX_LINE_LENGTH, "root")

    /** Liest eine `.editorconfig`; unbekannte Zeilen werden übersprungen (wie in den Referenz-Implementierungen). */
    fun parse(text: String): EcFile {
        var root = false
        val sections = mutableListOf<EcSection>()
        var pattern: String? = null
        var props = LinkedHashMap<String, String>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.isEmpty() || line.startsWith("#") || line.startsWith(";") -> Unit
                line.startsWith("[") && line.endsWith("]") -> {
                    pattern?.let { sections += EcSection(it, props) }
                    pattern = line.substring(1, line.length - 1)
                    props = LinkedHashMap()
                }
                '=' in line -> {
                    val key = line.substringBefore('=').trim().lowercase()
                    val rawValue = line.substringAfter('=').trim()
                    val value = if (key in LOWERCASE_VALUES) rawValue.lowercase() else rawValue
                    if (pattern == null) {
                        if (key == "root") root = value == "true"
                    } else if (key.isNotEmpty()) {
                        props[key] = value
                    }
                }
                else -> Unit
            }
        }
        pattern?.let { sections += EcSection(it, props) }
        return EcFile(root, sections)
    }

    /**
     * Wirksame Eigenschaften für [filePath] (absolut, `/`). [sources] von der Datei aus nach oben (nächste zuerst);
     * ausgewertet wird von oben nach unten, spätere Abschnitte überschreiben frühere, `unset` entfernt einen Wert.
     */
    fun resolve(filePath: String, sources: List<EcSource>): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (source in relevant(sources).asReversed()) {
            val dir = source.directory.trimEnd('/')
            if (!filePath.startsWith("$dir/")) continue
            val relative = filePath.removePrefix("$dir/")
            for (section in source.file.sections) {
                if (!matches(section.pattern, relative)) continue
                section.properties.forEach { (k, v) -> if (v == UNSET) result.remove(k) else result[k] = v }
            }
        }
        return normalize(result)
    }

    // Bis einschließlich der ersten Datei mit root = true.
    private fun relevant(sources: List<EcSource>): List<EcSource> {
        val index = sources.indexOfFirst { it.file.root }
        return if (index < 0) sources else sources.subList(0, index + 1)
    }

    // Spezifikation: indent_size = tab → tab_width; fehlt tab_width, gilt indent_size; indent_style = tab ohne Größe → tab_width.
    private fun normalize(props: MutableMap<String, String>): Map<String, String> {
        val size = props[INDENT_SIZE]
        val width = props[TAB_WIDTH]
        if (size == "tab" && width != null) props[INDENT_SIZE] = width
        if (width == null && size != null && size != "tab") props[TAB_WIDTH] = size
        if (props[INDENT_STYLE] == "tab" && size == null) props[INDENT_SIZE] = "tab"
        return props
    }

    /** `true`, wenn [pattern] auf [relativePath] (relativ zum Ordner der `.editorconfig`) passt. */
    fun matches(pattern: String, relativePath: String): Boolean {
        if (pattern.length > MAX_PATTERN) return false
        val glob = when {
            pattern.startsWith("/") -> pattern.substring(1)
            '/' in pattern -> pattern
            else -> "**/$pattern"
        }
        val compiled = GlobRegex.compile(glob)
        val match = compiled.regex.matchEntire(relativePath) ?: return false
        return compiled.ranges.withIndex().all { (i, range) ->
            match.groupValues.getOrNull(i + 1)?.toIntOrNull()?.let { it in range } ?: false
        }
    }
}

/** Glob der EditorConfig als Regex; Zahlenbereiche `{1..3}` werden als Gruppen erfasst und danach geprüft. */
internal data class GlobRegex(val regex: Regex, val ranges: List<IntRange>) {
    companion object {
        private val NUMERIC_RANGE = Regex("""^([+-]?\d+)\.\.([+-]?\d+)$""")
        private const val SPECIAL = "\\.^$+(){}|"

        fun compile(glob: String): GlobRegex {
            val ranges = mutableListOf<IntRange>()
            val out = StringBuilder()
            convert(glob, out, ranges)
            return GlobRegex(Regex(out.toString()), ranges)
        }

        private fun convert(glob: String, out: StringBuilder, ranges: MutableList<IntRange>) {
            var i = 0
            while (i < glob.length) {
                val c = glob[i]
                i = when (c) {
                    '*' -> star(glob, i, out)
                    '?' -> { out.append("[^/]"); i + 1 }
                    '[' -> charClass(glob, i, out)
                    '{' -> braces(glob, i, out, ranges)
                    '\\' -> { if (i + 1 < glob.length) literal(glob[i + 1], out); i + 2 }
                    else -> { literal(c, out); i + 1 }
                }
            }
        }

        private fun star(glob: String, i: Int, out: StringBuilder): Int {
            if (glob.startsWith("**", i)) {
                // "**/" passt auch auf keinen Ordner (a/**/b → a/b).
                return if (glob.startsWith("**/", i)) { out.append("(?:.*/)?"); i + 3 } else { out.append(".*"); i + 2 }
            }
            out.append("[^/]*")
            return i + 1
        }

        private fun charClass(glob: String, i: Int, out: StringBuilder): Int {
            val end = glob.indexOf(']', i + 2)
            if (end < 0 || glob.substring(i, end).contains('/')) { literal('[', out); return i + 1 }
            var body = glob.substring(i + 1, end)
            val negate = body.startsWith("!") || body.startsWith("^")
            if (negate) body = body.substring(1)
            out.append('[').append(if (negate) "^" else "")
            body.forEach { ch -> if (ch == '\\' || ch == '[' || ch == ']') out.append('\\'); out.append(ch) }
            out.append(']')
            return end + 1
        }

        private fun braces(glob: String, i: Int, out: StringBuilder, ranges: MutableList<IntRange>): Int {
            val end = closingBrace(glob, i)
            if (end < 0) { literal('{', out); return i + 1 }
            val body = glob.substring(i + 1, end)
            val range = NUMERIC_RANGE.matchEntire(body)
            val parts = splitTopLevel(body)
            when {
                range != null -> {
                    val (a, b) = range.destructured.toList().map { it.toInt() }
                    ranges += minOf(a, b)..maxOf(a, b)
                    out.append("([+-]?\\d+)")
                }
                parts.size < 2 -> { out.append("\\{"); convert(body, out, ranges); out.append("\\}") }
                else -> {
                    out.append("(?:")
                    parts.forEachIndexed { n, part -> if (n > 0) out.append('|'); convert(part, out, ranges) }
                    out.append(')')
                }
            }
            return end + 1
        }

        private fun closingBrace(glob: String, start: Int): Int {
            var depth = 0
            var i = start
            while (i < glob.length) {
                when (glob[i]) {
                    '\\' -> i++
                    '{' -> depth++
                    '}' -> if (--depth == 0) return i
                }
                i++
            }
            return -1
        }

        private fun splitTopLevel(body: String): List<String> {
            val parts = mutableListOf<String>()
            var depth = 0
            var start = 0
            body.forEachIndexed { i, ch ->
                when {
                    ch == '{' -> depth++
                    ch == '}' -> depth--
                    ch == ',' && depth == 0 -> { parts += body.substring(start, i); start = i + 1 }
                }
            }
            parts += body.substring(start)
            return parts
        }

        private fun literal(c: Char, out: StringBuilder) {
            if (c in SPECIAL || c == '[' || c == ']' || c == '*' || c == '?') out.append('\\')
            out.append(c)
        }
    }
}
