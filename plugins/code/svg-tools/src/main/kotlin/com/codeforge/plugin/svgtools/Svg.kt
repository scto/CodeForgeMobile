/**
 * Modul: :plugins:code:svg-tools
 *
 * SVG verkleinern und formatieren – textbasiert, ohne Inhalt umzudeuten (SvgTest).
 */
package com.codeforge.plugin.svgtools

import java.math.BigDecimal
import java.math.RoundingMode

object Svg {
    private val COMMENT = Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL)
    private val METADATA = Regex("<metadata\\b.*?</metadata>|<metadata\\b[^>]*/>", RegexOption.DOT_MATCHES_ALL)
    private val NAMEDVIEW = Regex("<sodipodi:namedview\\b.*?(</sodipodi:namedview>|/>)", RegexOption.DOT_MATCHES_ALL)
    private val EDITOR_ATTR = Regex("""\s+(inkscape|sodipodi|sketch|serif|i|x|graph|a):[\w.-]+\s*=\s*("[^"]*"|'[^']*')""")
    private val EDITOR_NS = Regex("""\s+xmlns:(inkscape|sodipodi|dc|cc|rdf|sketch|serif|i|x|graph|a)\s*=\s*("[^"]*"|'[^']*')""")
    private val BETWEEN_TAGS = Regex(">\\s+<")
    private val SPACES = Regex("[ \\t\\r\\n]+")
    private val NUMBER_ATTR = Regex("""\b(d|points|x|y|x1|y1|x2|y2|cx|cy|r|rx|ry|width|height|viewBox|transform|stroke-width|offset)\s*=\s*"([^"]*)"""")
    private val NUMBER = Regex("""-?\d*\.\d+(?:[eE][-+]?\d+)?""")
    private val TOKEN = Regex("<!--.*?-->|<!\\[CDATA\\[.*?]]>|<[^>]+>|[^<]+", RegexOption.DOT_MATCHES_ALL)
    private const val INDENT = "  "

    /** Verkleinert: Kommentare, Metadaten, Editor-Angaben weg, Zahlen auf [precision] Stellen, Leerraum gekürzt. */
    fun minify(svg: String, precision: Int = 3): String {
        var s = svg.replace(COMMENT, "").replace(METADATA, "").replace(NAMEDVIEW, "")
        s = s.replace(EDITOR_ATTR, "").replace(EDITOR_NS, "")
        s = NUMBER_ATTR.replace(s) { m -> "${m.groupValues[1]}=\"${roundNumbers(m.groupValues[2], precision)}\"" }
        s = s.replace(BETWEEN_TAGS, "><")
        return s.lines().joinToString(" ") { it.trim() }.replace(SPACES, " ").replace("> <", "><").trim() + "\n"
    }

    /** Rundet alle Dezimalzahlen in [value]; überflüssige Nullen entfallen. */
    fun roundNumbers(value: String, precision: Int): String = NUMBER.replace(value) { m ->
        runCatching {
            BigDecimal(m.value).setScale(precision, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
                .let { if (it == "-0") "0" else it }
        }.getOrDefault(m.value)
    }

    /** Formatiert: ein Element je Zeile, zwei Leerzeichen je Ebene; Text in Elementen bleibt in der Zeile. */
    fun pretty(svg: String): String {
        val out = StringBuilder()
        var depth = 0
        val tokens = TOKEN.findAll(svg).map { it.value }.filter { it.isNotBlank() }.toList()
        var i = 0
        while (i < tokens.size) {
            val t = tokens[i].trim()
            val next = tokens.getOrNull(i + 1)
            val after = tokens.getOrNull(i + 2)
            when {
                t.startsWith("</") -> {
                    depth = (depth - 1).coerceAtLeast(0)
                    line(out, depth, t)
                }
                t.startsWith("<?") || t.startsWith("<!") || t.endsWith("/>") -> line(out, depth, t)
                t.startsWith("<") && next != null && !next.trim().startsWith("<") && after?.trim()?.startsWith("</") == true -> {
                    line(out, depth, t + next.trim() + after.trim())
                    i += 2
                }
                t.startsWith("<") -> {
                    line(out, depth, t)
                    depth++
                }
                else -> line(out, depth, t.replace(SPACES, " "))
            }
            i++
        }
        return out.toString()
    }

    private fun line(out: StringBuilder, depth: Int, text: String) {
        out.append(INDENT.repeat(depth)).append(text).append('\n')
    }
}
