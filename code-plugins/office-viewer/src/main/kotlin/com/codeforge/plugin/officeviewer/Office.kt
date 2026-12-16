/**
 * Modul: :code-plugins:office-viewer
 *
 * DOCX, XLSX und PPTX lesen (Office Open XML = ZIP mit XML) – reine Logik mit java.util.zip und DOM (OfficeTest).
 */
package com.codeforge.plugin.officeviewer

import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node

/** Block eines Textdokuments. */
data class DocBlock(val kind: Kind, val text: String, val level: Int = 0) {
    enum class Kind { HEADING, PARAGRAPH, LIST, TABLE_ROW }
}

/** Tabellenblatt: Name und Zellen als Zeilen (Text). */
data class Sheet(val name: String, val rows: List<List<String>>, val truncated: Boolean)

/** Folie mit Absätzen. */
data class Slide(val number: Int, val paragraphs: List<String>)

object Office {
    const val MAX_ROWS = 2_000
    const val MAX_COLS = 60
    private const val LETTERS = 26
    private val HEADING = Regex("""(?i)^(heading|berschrift|titre|titolo|title)\s*(\d?)""")
    private val SLIDE = Regex("""ppt/slides/slide(\d+)\.xml""")

    /** Absätze, Überschriften, Listen und Tabellenzeilen eines DOCX. */
    fun docx(file: File): List<DocBlock> = ZipFile(file).use { z ->
        val body = xml(z, "word/document.xml").getElementsByTagName("w:body").item(0) as? Element ?: return emptyList()
        val out = mutableListOf<DocBlock>()
        children(body).forEach { n ->
            when (n.nodeName) {
                "w:p" -> paragraph(n)?.let(out::add)
                "w:tbl" -> descendants(n, "w:tr").forEach { tr ->
                    out += DocBlock(DocBlock.Kind.TABLE_ROW, descendants(tr, "w:tc").joinToString(" │ ") { tc -> runs(tc).trim() })
                }
            }
        }
        out
    }

    private fun paragraph(p: Element): DocBlock? {
        val text = runs(p)
        val style = descendants(p, "w:pStyle").firstOrNull()?.getAttribute("w:val").orEmpty()
        val heading = HEADING.find(style)
        return when {
            heading != null -> DocBlock(DocBlock.Kind.HEADING, text, heading.groupValues[2].toIntOrNull() ?: 1)
            descendants(p, "w:numPr").isNotEmpty() -> DocBlock(DocBlock.Kind.LIST, text)
            else -> DocBlock(DocBlock.Kind.PARAGRAPH, text)
        }.takeIf { it.text.isNotBlank() || it.kind == DocBlock.Kind.PARAGRAPH }
    }

    // Text aller Läufe: w:t, Tabulator und Zeilenumbruch.
    private fun runs(e: Element): String = buildString {
        walk(e) { n ->
            when (n.nodeName) {
                "w:t" -> append(n.textContent)
                "w:tab" -> append('\t')
                "w:br", "w:cr" -> append('\n')
            }
        }
    }

    /** Alle Tabellenblätter eines XLSX (Werte, keine Formeln; höchstens 2 000 Zeilen × 60 Spalten). */
    fun xlsx(file: File): List<Sheet> = ZipFile(file).use { z ->
        val shared = z.getEntry("xl/sharedStrings.xml")?.let { xml(z, it.name) }?.let { doc ->
            descendants(doc.documentElement, "si").map { si -> descendants(si, "t").joinToString("") { it.textContent } }
        }.orEmpty()
        val names = descendants(xml(z, "xl/workbook.xml").documentElement, "sheet").map { it.getAttribute("name") }
        val sheets = z.entries().asSequence().map { it.name }
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sortedBy { it.removePrefix("xl/worksheets/sheet").removeSuffix(".xml").toIntOrNull() ?: Int.MAX_VALUE }
            .toList()
        sheets.mapIndexed { i, entry -> sheet(names.getOrElse(i) { "Blatt ${i + 1}" }, xml(z, entry).documentElement, shared) }
    }

    private fun sheet(name: String, root: Element, shared: List<String>): Sheet {
        val grid = sortedMapOf<Int, MutableMap<Int, String>>()
        var truncated = false
        descendants(root, "row").forEach { row ->
            val r = row.getAttribute("r").toIntOrNull() ?: (grid.size + 1)
            if (r > MAX_ROWS) {
                truncated = true
                return@forEach
            }
            descendants(row, "c").forEachIndexed { idx, c ->
                val col = c.getAttribute("r").takeIf { it.isNotEmpty() }?.let(::column) ?: idx
                if (col >= MAX_COLS) {
                    truncated = true
                } else {
                    grid.getOrPut(r) { mutableMapOf() }[col] = cellValue(c, shared)
                }
            }
        }
        val width = grid.values.maxOfOrNull { (it.keys.maxOrNull() ?: -1) + 1 } ?: 0
        val first = grid.keys.firstOrNull() ?: 1
        val last = grid.keys.lastOrNull() ?: 0
        val rows = (first..last).map { r -> (0 until width).map { grid[r]?.get(it).orEmpty() } }
        return Sheet(name, rows, truncated)
    }

    private fun cellValue(c: Element, shared: List<String>): String {
        val v = descendants(c, "v").firstOrNull()?.textContent.orEmpty()
        return when (c.getAttribute("t")) {
            "s" -> shared.getOrElse(v.toIntOrNull() ?: -1) { v }
            "inlineStr" -> descendants(c, "t").joinToString("") { it.textContent }
            "b" -> if (v == "1") "WAHR" else "FALSCH"
            else -> v
        }
    }

    /** Spalte aus einer Zellreferenz: `A1` → 0, `AB12` → 27. */
    fun column(ref: String): Int = ref.takeWhile { it.isLetter() }.fold(0) { acc, ch -> acc * LETTERS + (ch.uppercaseChar() - 'A' + 1) } - 1

    /** Spaltenname: 0 → A, 27 → AB. */
    fun columnName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val m = (n - 1) % LETTERS
            sb.append('A' + m)
            n = (n - 1) / LETTERS
        }
        return sb.reverse().toString()
    }

    /** Texte je Folie eines PPTX. */
    fun pptx(file: File): List<Slide> = ZipFile(file).use { z ->
        z.entries().asSequence().mapNotNull { e -> SLIDE.matchEntire(e.name)?.let { it.groupValues[1].toInt() to e.name } }
            .sortedBy { it.first }
            .map { (n, entry) ->
                val paras = descendants(xml(z, entry).documentElement, "a:p")
                    .map { p -> descendants(p, "a:t").joinToString("") { it.textContent } }
                    .filter { it.isNotBlank() }
                Slide(n, paras)
            }.toList()
    }

    private fun xml(z: ZipFile, name: String) = z.getEntry(name)?.let { entry ->
        z.getInputStream(entry).use { input ->
            DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                isExpandEntityReferences = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            }.newDocumentBuilder().parse(input)
        }
    } ?: throw IOException("$name fehlt – keine gültige Office-Datei")

    private fun children(e: Element): List<Element> =
        (0 until e.childNodes.length).map { e.childNodes.item(it) }.filterIsInstance<Element>()

    private fun descendants(e: Element, tag: String): List<Element> {
        val list = e.getElementsByTagName(tag)
        return (0 until list.length).map { list.item(it) as Element }
    }

    private fun walk(n: Node, visit: (Node) -> Unit) {
        visit(n)
        var c = n.firstChild
        while (c != null) {
            walk(c, visit)
            c = c.nextSibling
        }
    }
}
