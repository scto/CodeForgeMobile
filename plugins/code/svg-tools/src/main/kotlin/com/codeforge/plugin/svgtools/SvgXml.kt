/**
 * Modul: :plugins:code:svg-tools
 *
 * Fehlertoleranter XML-Leser für SVG: liefert den Elementbaum mit Zeichenbereichen (Start-Tag, Ende, Attributwerte),
 * damit Struktur-Ansicht und Bearbeitungen den Quelltext gezielt ändern können, ohne ihn neu zu formatieren.
 */
package com.codeforge.plugin.svgtools

/** Attribut mit dem Bereich seines Werts (ohne Anführungszeichen) im Quelltext. */
data class SvgAttr(val name: String, val value: String, val valueStart: Int, val valueEnd: Int)

/** Element; [start]..[end] umfasst das ganze Element, [tagEnd] das Ende des Start-Tags (exklusiv). */
class SvgNode(
    val tag: String,
    val attrs: List<SvgAttr>,
    val start: Int,
    val tagEnd: Int,
    val depth: Int,
    val selfClosing: Boolean,
) {
    /** Ende des Elements (exklusiv); bei fehlendem End-Tag das Ende des Quelltexts. */
    var end: Int = tagEnd
        internal set

    /** Kinder in Dokumentreihenfolge. */
    val children: MutableList<SvgNode> = mutableListOf()

    /** Text direkt im Element (z. B. in `<text>` oder `<style>`). */
    val text: StringBuilder = StringBuilder()

    /** Wert des Attributs [name] oder `null`. */
    operator fun get(name: String): String? = attrs.firstOrNull { it.name == name }?.value
}

object SvgXml {
    private val ATTR = Regex("""([\w:.-]+)\s*=\s*("([^"]*)"|'([^']*)')""")
    private val NAME = Regex("""^[\w:.-]+""")

    /** Wurzel `<svg>` (oder das erste Element) von [source]; `null`, wenn es kein Element gibt. */
    fun parse(source: String): SvgNode? {
        val roots = mutableListOf<SvgNode>()
        val stack = ArrayDeque<SvgNode>()
        var i = 0
        while (i < source.length) {
            val lt = source.indexOf('<', i)
            if (lt < 0) {
                stack.lastOrNull()?.text?.append(source, i, source.length)
                break
            }
            if (lt > i) stack.lastOrNull()?.text?.append(source, i, lt)
            i = when {
                source.startsWith("<!--", lt) -> skipPast(source, lt, "-->")
                source.startsWith("<![CDATA[", lt) -> cdata(source, lt, stack.lastOrNull())
                source.startsWith("<?", lt) || source.startsWith("<!", lt) -> skipPast(source, lt, ">")
                source.startsWith("</", lt) -> closeTag(source, lt, stack)
                else -> openTag(source, lt, stack, roots)
            }
        }
        while (stack.isNotEmpty()) stack.removeLast().end = source.length
        return roots.firstOrNull { it.tag.substringAfter(':') == "svg" } ?: roots.firstOrNull()
    }

    /** Alle Elemente unter [root] in Dokumentreihenfolge (Tiefensuche, [root] zuerst). */
    fun flatten(root: SvgNode): List<SvgNode> {
        val out = mutableListOf<SvgNode>()
        fun walk(node: SvgNode) {
            out += node
            node.children.forEach(::walk)
        }
        walk(root)
        return out
    }

    private fun skipPast(source: String, from: Int, marker: String): Int {
        val idx = source.indexOf(marker, from)
        return if (idx < 0) source.length else idx + marker.length
    }

    private fun cdata(source: String, from: Int, current: SvgNode?): Int {
        val end = source.indexOf("]]>", from)
        val stop = if (end < 0) source.length else end
        current?.text?.append(source, from + CDATA_OPEN, stop)
        return if (end < 0) source.length else end + CDATA_CLOSE
    }

    private fun closeTag(source: String, from: Int, stack: ArrayDeque<SvgNode>): Int {
        val gt = source.indexOf('>', from)
        if (gt < 0) return source.length
        val name = source.substring(from + 2, gt).trim()
        // Bis zum passenden Element schließen; unpassende End-Tags werden ignoriert.
        if (stack.any { it.tag == name }) {
            while (stack.isNotEmpty()) {
                val node = stack.removeLast()
                node.end = gt + 1
                if (node.tag == name) break
            }
        }
        return gt + 1
    }

    private fun openTag(source: String, from: Int, stack: ArrayDeque<SvgNode>, roots: MutableList<SvgNode>): Int {
        val gt = tagEnd(source, from)
        if (gt <= from) return source.length
        val inner = source.substring(from + 1, gt)
        val name = NAME.find(inner)?.value
        if (name == null) {
            stack.lastOrNull()?.text?.append('<')
            return from + 1
        }
        val selfClosing = inner.trimEnd().endsWith("/")
        val attrs = ATTR.findAll(inner, name.length).map { m ->
            val group = if (m.groups[3] != null) 3 else 4
            val range = m.groups[group]!!.range
            SvgAttr(m.groupValues[1], m.groupValues[group], from + 1 + range.first, from + 2 + range.last)
        }.toList()
        val node = SvgNode(name, attrs, from, gt + 1, stack.size, selfClosing)
        stack.lastOrNull()?.children?.add(node) ?: roots.add(node)
        if (!selfClosing) stack.addLast(node)
        return gt + 1
    }

    // Ende des Tags; `>` in Attributwerten zählt nicht.
    private fun tagEnd(source: String, from: Int): Int {
        var quote = 0.toChar()
        for (i in from + 1 until source.length) {
            val c = source[i]
            when {
                quote != 0.toChar() -> if (c == quote) quote = 0.toChar()
                c == '"' || c == '\'' -> quote = c
                c == '>' -> return i
            }
        }
        return source.length - 1
    }

    private const val CDATA_OPEN = 9
    private const val CDATA_CLOSE = 3
}
