/**
 * Modul: :plugins:code:svg-tools
 *
 * Gezielte Änderungen am SVG-Quelltext (Attribute setzen, Element löschen, Form einfügen, Größe setzen), Maße der
 * Grafik und Vorlagen für neue Dateien. Alles reine Funktionen auf Text – die Formatierung bleibt erhalten.
 */
package com.codeforge.plugin.svgtools

import com.codeforge.plugin.svgtools.SvgNumbers.fmt

/** Maße einer SVG-Grafik in px (aus width/height, sonst viewBox). */
data class SvgSize(val width: Float, val height: Float)

object SvgEdits {
    /** Setzt die Attribute von [node] auf [values] (leerer Wert = entfernen, neue Namen werden angehängt). */
    fun setAttributes(svg: String, node: SvgNode, values: Map<String, String>): String {
        val out = StringBuilder(svg)
        val existing = node.attrs.associateBy { it.name }
        val added = values.filterKeys { it !in existing && it.isNotBlank() }.filterValues { it.isNotEmpty() }
        if (added.isNotEmpty()) {
            val insertAt = node.tagEnd - if (node.selfClosing) SELF_CLOSE else 1
            val text = added.entries.joinToString("") { (k, v) -> " $k=\"${escape(v)}\"" }
            val at = insertAt.let { i -> if (node.selfClosing && i > 0 && svg[i - 1] == ' ') i - 1 else i }
            out.insert(at, text)
        }
        // Von hinten nach vorn, damit die Bereiche gültig bleiben.
        node.attrs.sortedByDescending { it.valueStart }.forEach { attr ->
            val value = values[attr.name] ?: return@forEach
            if (value.isEmpty()) {
                val start = attrStart(svg, attr)
                out.delete(start, attr.valueEnd + 1)
            } else if (value != attr.value) {
                out.replace(attr.valueStart, attr.valueEnd, escape(value))
            }
        }
        return out.toString()
    }

    /** Entfernt [node] samt Inhalt (und die Einrückung davor, wenn es allein in der Zeile steht). */
    fun delete(svg: String, node: SvgNode): String {
        var start = node.start
        while (start > 0 && (svg[start - 1] == ' ' || svg[start - 1] == '\t')) start--
        val lineStart = start == 0 || svg[start - 1] == '\n'
        var end = node.end
        if (lineStart && end < svg.length && svg[end] == '\n') end++
        return svg.removeRange(if (lineStart) start else node.start, end)
    }

    /** Fügt [snippet] vor dem End-Tag der Wurzel ein (eingerückt wie ein Kind). */
    fun insertIntoRoot(svg: String, snippet: String): String {
        val root = SvgXml.parse(svg) ?: return svg
        val close = svg.lastIndexOf("</", root.end - 1).takeIf { it >= root.tagEnd && !root.selfClosing } ?: return svg
        val lineStart = svg.lastIndexOf('\n', close - 1) + 1
        val closeIndent = svg.substring(lineStart, close)
        return if (closeIndent.isBlank()) {
            val indent = "$closeIndent  "
            svg.substring(0, lineStart) + indent + snippet.replace("\n", "\n$indent") + "\n" + svg.substring(lineStart)
        } else {
            svg.substring(0, close) + "\n  " + snippet + "\n" + svg.substring(close)
        }
    }

    /** Maße von [svg] oder `null` ohne Wurzel. */
    fun size(svg: String): SvgSize? {
        val root = SvgXml.parse(svg) ?: return null
        val box = SvgNumbers.list(root["viewBox"].orEmpty()).takeIf { it.size == VIEWBOX_PARTS }
        val w = root["width"]?.let { SvgNumbers.length(it, box?.get(2) ?: 0f) } ?: box?.get(2)
        val h = root["height"]?.let { SvgNumbers.length(it, box?.get(VIEWBOX_PARTS - 1) ?: 0f) } ?: box?.get(VIEWBOX_PARTS - 1)
        return if (w == null || h == null) null else SvgSize(w, h)
    }

    /** Setzt width/height der Wurzel (fürs Rastern in fester Größe); ergänzt eine viewBox, falls sie fehlt. */
    fun withSize(svg: String, width: Int, height: Int): String {
        val root = SvgXml.parse(svg) ?: return svg
        val values = mutableMapOf("width" to width.toString(), "height" to height.toString())
        if (root["viewBox"] == null) size(svg)?.let { values["viewBox"] = "0 0 ${fmt(it.width)} ${fmt(it.height)}" }
        values["preserveAspectRatio"] = root["preserveAspectRatio"] ?: "xMidYMid meet"
        return setAttributes(svg, root, values)
    }

    /** SVG zum Einbetten in HTML: ohne XML-Deklaration/DOCTYPE, mit viewBox (damit es sich einpassen lässt). */
    fun forInline(svg: String): String {
        val root = SvgXml.parse(svg) ?: return ""
        val body = svg.substring(root.start, root.end)
        if (root["viewBox"] != null) return body
        val size = size(svg) ?: return body
        val node = SvgXml.parse(body) ?: return body
        return setAttributes(body, node, mapOf("viewBox" to "0 0 ${fmt(size.width)} ${fmt(size.height)}"))
    }

    private fun attrStart(svg: String, attr: SvgAttr): Int {
        var i = svg.lastIndexOf(attr.name, attr.valueStart)
        while (i > 0 && svg[i - 1].isWhitespace()) i--
        return i
    }

    private fun escape(value: String) = value.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;")

    private const val SELF_CLOSE = 2
    private const val VIEWBOX_PARTS = 4
}

/** Vorlagen für neue SVG-Dateien und einfügbare Formen. */
object SvgTemplates {
    /** Vorlage mit [id], Titel und Erzeugung für Breite/Höhe. */
    data class Template(val id: String, val title: String, val build: (Int, Int) -> String)

    val ALL: List<Template> = listOf(
        Template("empty", "Leer") { w, h -> wrap(w, h, "") },
        Template("icon", "Icon (Material)") { w, h ->
            wrap(w, h, "  <path d=\"M${fmt(w * 0.5f)},${fmt(h * 0.15f)} L${fmt(w * 0.85f)},${fmt(h * 0.85f)} L${fmt(w * 0.15f)},${fmt(h * 0.85f)} Z\" fill=\"#3DDC84\"/>\n")
        },
        Template("circle", "Kreis-Logo") { w, h ->
            val r = minOf(w, h) * 0.4f
            wrap(w, h, "  <circle cx=\"${fmt(w / 2f)}\" cy=\"${fmt(h / 2f)}\" r=\"${fmt(r)}\" fill=\"#4285F4\"/>\n" +
                "  <circle cx=\"${fmt(w / 2f)}\" cy=\"${fmt(h / 2f)}\" r=\"${fmt(r * 0.45f)}\" fill=\"#FFFFFF\"/>\n")
        },
        Template("gradient", "Verlauf") { w, h ->
            wrap(w, h, "  <defs>\n    <linearGradient id=\"verlauf\" x1=\"0\" y1=\"0\" x2=\"1\" y2=\"1\">\n" +
                "      <stop offset=\"0\" stop-color=\"#7C4DFF\"/>\n      <stop offset=\"1\" stop-color=\"#00BFA5\"/>\n" +
                "    </linearGradient>\n  </defs>\n" +
                "  <rect x=\"0\" y=\"0\" width=\"$w\" height=\"$h\" rx=\"${fmt(minOf(w, h) * 0.2f)}\" fill=\"url(#verlauf)\"/>\n")
        },
        Template("badge", "Abzeichen") { w, h ->
            wrap(w, h, "  <rect x=\"${fmt(w * 0.05f)}\" y=\"${fmt(h * 0.25f)}\" width=\"${fmt(w * 0.9f)}\" height=\"${fmt(h * 0.5f)}\" " +
                "rx=\"${fmt(h * 0.25f)}\" fill=\"#FF7043\"/>\n  <circle cx=\"${fmt(w * 0.27f)}\" cy=\"${fmt(h / 2f)}\" r=\"${fmt(h * 0.15f)}\" fill=\"#FFFFFF\"/>\n")
        },
    )

    /** Formen zum Einfügen (Titel → Element), bezogen auf die Größe [size]. */
    fun shapes(size: SvgSize?): List<Pair<String, String>> {
        val w = size?.width ?: DEFAULT
        val h = size?.height ?: DEFAULT
        return listOf(
            "Rechteck" to "<rect x=\"${fmt(w * 0.25f)}\" y=\"${fmt(h * 0.25f)}\" width=\"${fmt(w * 0.5f)}\" height=\"${fmt(h * 0.5f)}\" rx=\"${fmt(w * 0.05f)}\" fill=\"#4285F4\"/>",
            "Kreis" to "<circle cx=\"${fmt(w / 2)}\" cy=\"${fmt(h / 2)}\" r=\"${fmt(minOf(w, h) * 0.25f)}\" fill=\"#EA4335\"/>",
            "Ellipse" to "<ellipse cx=\"${fmt(w / 2)}\" cy=\"${fmt(h / 2)}\" rx=\"${fmt(w * 0.3f)}\" ry=\"${fmt(h * 0.18f)}\" fill=\"#FBBC05\"/>",
            "Linie" to "<line x1=\"${fmt(w * 0.2f)}\" y1=\"${fmt(h * 0.8f)}\" x2=\"${fmt(w * 0.8f)}\" y2=\"${fmt(h * 0.2f)}\" stroke=\"#34A853\" stroke-width=\"${fmt(maxOf(1f, w / 24))}\" stroke-linecap=\"round\"/>",
            "Polygon" to "<polygon points=\"${fmt(w / 2)},${fmt(h * 0.2f)} ${fmt(w * 0.8f)},${fmt(h * 0.8f)} ${fmt(w * 0.2f)},${fmt(h * 0.8f)}\" fill=\"#3DDC84\"/>",
            "Pfad" to "<path d=\"M${fmt(w * 0.2f)},${fmt(h / 2)} Q${fmt(w / 2)},${fmt(h * 0.1f)} ${fmt(w * 0.8f)},${fmt(h / 2)} T${fmt(w * 0.8f)},${fmt(h * 0.9f)}\" fill=\"none\" stroke=\"#7C4DFF\" stroke-width=\"${fmt(maxOf(1f, w / 24))}\"/>",
            "Text" to "<text x=\"${fmt(w / 2)}\" y=\"${fmt(h / 2)}\" font-family=\"sans-serif\" font-size=\"${fmt(h / 8)}\" text-anchor=\"middle\" fill=\"#212121\">Text</text>",
            "Gruppe" to "<g transform=\"translate(0,0)\">\n  </g>",
        )
    }

    private fun wrap(w: Int, h: Int, body: String) =
        "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"$w\" height=\"$h\" viewBox=\"0 0 $w $h\">\n$body</svg>\n"

    private const val DEFAULT = 24f
}
