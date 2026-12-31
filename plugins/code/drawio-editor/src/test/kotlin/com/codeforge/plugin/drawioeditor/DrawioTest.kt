package com.codeforge.plugin.drawioeditor

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawioTest {
    @Test
    fun urlAndLoadMessage() {
        val url = Drawio.embedUrl(dark = true, lang = "de", autosave = true)
        assertTrue(url.startsWith("https://embed.diagrams.net/?embed=1&proto=json"))
        assertTrue("ui=dark" in url && "lang=de" in url && "autosave=1" in url)
        val msg = JSONObject(Drawio.load("", "a.drawio", autosave = false))
        assertEquals("load", msg.getString("action"))
        assertEquals(Drawio.EMPTY, msg.getString("xml"))
        assertEquals(0, msg.getInt("autosave"))
    }

    @Test
    fun parsesEvents() {
        assertEquals(Drawio.Event.Init, Drawio.parse("""{"event":"init"}"""))
        assertEquals(Drawio.Event.Save("<mxfile/>", exit = true), Drawio.parse("""{"event":"save","xml":"<mxfile/>","exit":true}"""))
        assertEquals(Drawio.Event.Exit, Drawio.parse("""{"event":"exit","modified":false}"""))
        assertNull(Drawio.parse("""{"action":"load"}"""))
        assertNull(Drawio.parse("kein json"))
    }

    @Test
    fun hostsAndFiles() {
        assertTrue(Drawio.allowed("embed.diagrams.net"))
        assertTrue(Drawio.allowed("app.diagrams.net"))
        assertFalse(Drawio.allowed("example.com"))
        assertFalse(Drawio.allowed("diagrams.net.evil.com"))
        assertTrue(Drawio.isDiagram("/p/A.drawio"))
        assertTrue(Drawio.isDiagram("/p/a.drawio.svg"))
        assertEquals(Drawio.Format.PNG, Drawio.formatOf("x.dio.png"))
        assertNull(Drawio.formatOf("x.svg"))
        assertEquals("plan", Drawio.baseName("plan.drawio.svg"))
    }

    @Test
    fun urlOptions() {
        val url = Drawio.embedUrl(
            Drawio.UrlOptions(dark = false, lang = "de", autosave = false, theme = Drawio.Theme.ATLAS, sketch = true, grid = false,
                math = true, libraries = listOf("https://x.org/lib.xml", "http://unsicher")),
        )
        assertTrue("ui=atlas" in url && "sketch=1" in url && "grid=0" in url && "math=1" in url)
        assertTrue("clibs=Uhttps%3A%2F%2Fx.org%2Flib.xml" in url && "unsicher" !in url)
    }

    @Test
    fun svgContentAndExportEvents() {
        val svg = """<svg xmlns="http://www.w3.org/2000/svg" content="&lt;mxfile&gt;&lt;diagram name=&quot;A&quot;/&gt;&lt;/mxfile&gt;"><g/></svg>"""
        assertEquals("<mxfile><diagram name=\"A\"/></mxfile>", Drawio.svgContent(svg))
        assertNull(Drawio.svgContent("<svg><g/></svg>"))
        val ev = Drawio.parse("""{"event":"export","format":"xmlsvg","data":"data:image/svg+xml;base64,PHN2Zy8+","message":{"cfTag":"e1"}}""")
        assertEquals(Drawio.Event.Export("data:image/svg+xml;base64,PHN2Zy8+", "xmlsvg", "e1"), ev)
        assertEquals("<svg/>", String(Drawio.decodeDataUri("data:image/svg+xml;base64,PHN2Zy8+")!!))
        assertEquals("<a b>", String(Drawio.decodeDataUri("data:image/svg+xml,%3Ca%20b%3E")!!))
        assertEquals("e7", JSONObject(Drawio.export("xmlpng", "e7")).getString("cfTag"))
    }

    @Test
    fun pngTextChunks() {
        val xml = "<mxfile><diagram name=\"Ä\"/></mxfile>"
        val encoded = java.net.URLEncoder.encode(xml, "UTF-8")
        fun chunk(type: String, data: ByteArray): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            val d = java.io.DataOutputStream(out)
            d.writeInt(data.size); d.write(type.toByteArray()); d.write(data); d.writeInt(0)
            return out.toByteArray()
        }
        val sig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val text = sig + chunk("tEXt", "mxfile".toByteArray() + 0 + encoded.toByteArray()) + chunk("IEND", ByteArray(0))
        assertEquals(xml, Drawio.pngContent(text))
        val deflated = java.io.ByteArrayOutputStream().also { o -> java.util.zip.DeflaterOutputStream(o).use { it.write(encoded.toByteArray()) } }.toByteArray()
        val z = sig + chunk("zTXt", "mxfile".toByteArray() + 0 + 0 + deflated) + chunk("IEND", ByteArray(0))
        assertEquals(xml, Drawio.pngContent(z))
        assertNull(Drawio.pngContent(sig + chunk("IEND", ByteArray(0))))
        assertNull(Drawio.pngContent("kein png".toByteArray()))
    }

    @Test
    fun freeFileNames() {
        val dir = java.io.File.createTempFile("cfdraw", "").apply { delete(); mkdirs() }
        assertEquals("a.svg", Drawio.freeFile(dir, "a", ".svg").name)
        java.io.File(dir, "a.svg").writeText("x")
        assertEquals("a-2.svg", Drawio.freeFile(dir, "a", ".svg").name)
    }

    @Test
    fun menuWhenClauseMatchesAllFormats() {
        val manifest = JSONObject(java.io.File("plugin.json").readText())
        val w = manifest.getJSONObject("contributes").getJSONObject("menus").getJSONArray("fileTree/context").getJSONObject(0).getString("when")
        fun ok(name: String) = com.codeforge.core.domain.extension.ide.WhenClause.evaluate(
            w, mapOf("resourceFilename" to name, "resourceExtname" to "." + name.substringAfterLast('.')),
        )
        assertTrue(ok("a.drawio") && ok("a.dio") && ok("a.drawio.svg") && ok("a.drawio.png"))
        assertFalse(ok("a.svg") || ok("a.png"))
    }
}
