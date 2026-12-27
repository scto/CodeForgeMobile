package com.codeforge.plugin.officeviewer

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

class OfficeTest {
    private val dir = Files.createTempDirectory("office").toFile()

    private fun zip(name: String, entries: Map<String, String>) = File(dir, name).also { f ->
        ZipOutputStream(f.outputStream()).use { z -> entries.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
    }

    @Test
    fun readsDocx() {
        val doc = """<w:document xmlns:w="w"><w:body>
            <w:p><w:pPr><w:pStyle w:val="Heading1"/></w:pPr><w:r><w:t>Titel</w:t></w:r></w:p>
            <w:p><w:r><w:t xml:space="preserve">Hallo </w:t></w:r><w:r><w:t>Welt</w:t><w:tab/><w:t>!</w:t></w:r></w:p>
            <w:p><w:pPr><w:numPr/></w:pPr><w:r><w:t>Punkt</w:t></w:r></w:p>
            <w:tbl><w:tr><w:tc><w:p><w:r><w:t>A</w:t></w:r></w:p></w:tc><w:tc><w:p><w:r><w:t>B</w:t></w:r></w:p></w:tc></w:tr></w:tbl>
            </w:body></w:document>"""
        val blocks = Office.docx(zip("a.docx", mapOf("word/document.xml" to doc)))
        assertEquals(
            listOf(
                DocBlock(DocBlock.Kind.HEADING, "Titel", 1),
                DocBlock(DocBlock.Kind.PARAGRAPH, "Hallo Welt\t!"),
                DocBlock(DocBlock.Kind.LIST, "Punkt"),
                DocBlock(DocBlock.Kind.TABLE_ROW, "A │ B"),
            ),
            blocks,
        )
    }

    @Test
    fun readsXlsx() {
        val f = zip(
            "b.xlsx",
            mapOf(
                "xl/workbook.xml" to """<workbook><sheets><sheet name="Daten"/><sheet name="Leer"/></sheets></workbook>""",
                "xl/sharedStrings.xml" to """<sst><si><t>Name</t></si><si><r><t>Ali</t></r><r><t>ce</t></r></si></sst>""",
                "xl/worksheets/sheet1.xml" to """<worksheet><sheetData>
                    <row r="1"><c r="A1" t="s"><v>0</v></c><c r="C1"><v>42</v></c></row>
                    <row r="2"><c r="A2" t="s"><v>1</v></c><c r="B2" t="b"><v>1</v></c><c r="C2" t="inlineStr"><is><t>x</t></is></c></row>
                    </sheetData></worksheet>""",
                "xl/worksheets/sheet2.xml" to "<worksheet><sheetData/></worksheet>",
            ),
        )
        val sheets = Office.xlsx(f)
        assertEquals(listOf("Daten", "Leer"), sheets.map { it.name })
        assertEquals(listOf(listOf("Name", "", "42"), listOf("Alice", "WAHR", "x")), sheets[0].rows)
        assertEquals(27, Office.column("AB3"))
        assertEquals("AB", Office.columnName(27))
        assertEquals("A", Office.columnName(0))
    }

    @Test
    fun readsPptx() {
        val slide = { t: String -> """<p:sld><a:p><a:r><a:t>$t</a:t></a:r></a:p><a:p><a:r><a:t>Text</a:t></a:r></a:p></p:sld>""" }
        val f = zip("c.pptx", mapOf("ppt/slides/slide10.xml" to slide("Zehn"), "ppt/slides/slide2.xml" to slide("Zwei")))
        assertEquals(listOf(Slide(2, listOf("Zwei", "Text")), Slide(10, listOf("Zehn", "Text"))), Office.pptx(f))
    }
}
