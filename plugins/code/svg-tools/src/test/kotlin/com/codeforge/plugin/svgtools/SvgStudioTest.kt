// Modul: :plugins:code:svg-tools
package com.codeforge.plugin.svgtools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SvgStudioTest {
    private val sample = """
        <?xml version="1.0"?>
        <!-- Kommentar mit <svg> -->
        <svg xmlns="http://www.w3.org/2000/svg" width="48" height="24" viewBox="0 0 48 24">
          <style>.st0{fill:#FF0000;stroke-width:2}</style>
          <g transform="translate(4,2) scale(2)">
            <rect class="st0" x="0" y="0" width="10" height="10" rx="2"/>
            <circle cx="5" cy="5" r="3" fill="rgb(0, 0, 255)" opacity="0.5"/>
          </g>
          <path d="M0,0 L10,10" stroke="#0f0" fill="none" id="p"/>
          <text x="1" y="2">Hallo &gt; Welt</text>
        </svg>
    """.trimIndent()

    @Test
    fun parsesTreeWithRanges() {
        val root = requireNotNull(SvgXml.parse(sample))
        assertEquals("svg", root.tag)
        val nodes = SvgXml.flatten(root)
        assertEquals(listOf("svg", "style", "g", "rect", "circle", "path", "text"), nodes.map { it.tag })
        val rect = nodes.first { it.tag == "rect" }
        val width = rect.attrs.first { it.name == "width" }
        assertEquals("10", sample.substring(width.valueStart, width.valueEnd))
        assertEquals(2, rect.depth)
        assertTrue(sample.substring(root.start, root.end).endsWith("</svg>"))
        assertEquals("Hallo &gt; Welt", nodes.last().text.toString())
    }

    @Test
    fun toleratesBrokenInput() {
        val root = SvgXml.parse("<svg><g><rect width=\"1\"")
        assertNotNull(root)
        (0..sample.length).forEach { SvgXml.parse(sample.take(it)) }
    }

    @Test
    fun readsColors() {
        assertEquals(0xFFFF0000.toInt(), SvgColors.parse("#f00"))
        assertEquals(0x80FF0000.toInt(), SvgColors.parse("#FF000080"))
        assertEquals(0x800000FF.toInt(), SvgColors.parse("rgba(0,0,255,0.5)"))
        assertEquals(0xFF008080.toInt(), SvgColors.parse("teal"))
        assertNull(SvgColors.parse("none"))
        val uses = SvgColors.list(sample)
        assertEquals(setOf(0xFFFF0000.toInt(), 0xFF0000FF.toInt(), 0xFF00FF00.toInt()), uses.map { it.argb }.toSet())
    }

    @Test
    fun replacesColorEverywhere() {
        val svg = """<svg><rect fill="#f00" style="stroke:#FF0000"/><circle fill="red"/></svg>"""
        val out = SvgColors.replace(svg, 0xFFFF0000.toInt(), 0xFF00AA00.toInt())
        assertEquals("""<svg><rect fill="#00AA00" style="stroke:#00AA00"/><circle fill="#00AA00"/></svg>""", out)
    }

    @Test
    fun editsAttributesInPlace() {
        val svg = "<svg>\n  <rect x=\"1\" y=\"2\" />\n</svg>\n"
        val rect = SvgXml.flatten(SvgXml.parse(svg)!!).first { it.tag == "rect" }
        val out = SvgEdits.setAttributes(svg, rect, mapOf("x" to "5", "y" to "", "fill" to "#fff"))
        assertEquals("<svg>\n  <rect x=\"5\" fill=\"#fff\" />\n</svg>\n", out)
        val deleted = SvgEdits.delete(svg, rect)
        assertEquals("<svg>\n</svg>\n", deleted)
        val inserted = SvgEdits.insertIntoRoot("<svg>\n</svg>\n", "<circle r=\"1\"/>")
        assertEquals("<svg>\n  <circle r=\"1\"/>\n</svg>\n", inserted)
    }

    @Test
    fun readsSizeAndForcesRasterSize() {
        assertEquals(SvgSize(48f, 24f), SvgEdits.size(sample))
        assertEquals(SvgSize(10f, 20f), SvgEdits.size("<svg viewBox=\"0 0 10 20\"></svg>"))
        val sized = SvgEdits.withSize("<svg viewBox=\"0 0 10 20\"></svg>", 100, 200)
        assertTrue(sized.contains("width=\"100\"") && sized.contains("height=\"200\""))
    }

    @Test
    fun convertsToVectorDrawable() {
        val image = requireNotNull(SvgVector.convert(sample))
        val xml = SvgExport.vectorDrawable(image)
        assertTrue(xml.contains("android:width=\"48dp\""))
        assertTrue(xml.contains("android:viewportWidth=\"48\""))
        // CSS-Klasse → rote Füllung, Rechteck mit Rundung als Bögen
        assertTrue(xml, xml.contains("android:fillColor=\"#FFFF0000\""))
        assertTrue(xml.contains("a2,2 0 0,1"))
        // Kreis mit opacity 0.5 → fillAlpha
        assertTrue(xml.contains("android:fillAlpha=\"0.5\""))
        // Gruppe mit zwei Transformationen → zwei Gruppen
        assertTrue(xml.contains("android:translateX=\"4\"") && xml.contains("android:scaleX=\"2\""))
        // Kontur ohne Füllung
        assertTrue(xml.contains("android:strokeColor=\"#FF00FF00\""))
        assertTrue(image.warnings.any { it.startsWith("Text") })
    }

    @Test
    fun convertsGradientsAndImageVector() {
        val svg = SvgTemplates.ALL.first { it.id == "gradient" }.build(100, 100)
        val image = requireNotNull(SvgVector.convert(svg))
        val xml = SvgExport.vectorDrawable(image)
        assertTrue(xml, xml.contains("xmlns:aapt") && xml.contains("<gradient android:type=\"linear\""))
        assertTrue(xml.contains("android:endX=\"100\""))
        val kt = SvgExport.imageVector(image, "Verlauf")
        assertTrue(kt.contains("val Verlauf: ImageVector by lazy"))
        assertTrue(kt.contains("Brush.linearGradient(0f to Color(0xFF7C4DFF), 1f to Color(0xFF00BFA5)"))
        assertFalse(kt.contains("group("))
    }

    @Test
    fun namesFollowConventions() {
        assertEquals("ic_mein_logo", SvgExport.resourceName("Mein Logo.svg"))
        assertEquals("ic_settings", SvgExport.resourceName("ic_settings.svg"))
        assertEquals("MeinLogo", SvgExport.kotlinName("mein-logo.svg"))
        assertEquals("Ic24px", SvgExport.kotlinName("24px.svg"))
    }

    @Test
    fun templatesAreValid() {
        SvgTemplates.ALL.forEach { t ->
            val svg = t.build(64, 32)
            assertEquals(SvgSize(64f, 32f), SvgEdits.size(svg))
            assertNotNull(t.id, SvgVector.convert(svg))
        }
        SvgTemplates.shapes(SvgSize(24f, 24f)).forEach { (_, snippet) ->
            assertNotNull(SvgXml.parse(snippet))
        }
    }

    @Test
    fun inlinesForPreview() {
        val inline = SvgEdits.forInline("<?xml version=\"1.0\"?>\n<!DOCTYPE svg>\n<svg width=\"10\" height=\"20\"><rect/></svg>\n")
        assertEquals("<svg width=\"10\" height=\"20\" viewBox=\"0 0 10 20\"><rect/></svg>", inline)
        val html = SvgRaster.previewHtml(sample, PreviewBackground.CHECKER, 400, 600)
        assertTrue(html.contains("<div class=\"s\"><svg"))
        assertFalse(html.contains("<?xml"))
        java.io.File(System.getProperty("java.io.tmpdir"), "svg-preview-test.html").writeText(html)
    }

    @Test
    fun userSvgPreview() {
        val f = java.io.File("/tmp/svgtest/user.svg")
        if (!f.exists()) return
        java.io.File("/tmp/svgtest/user.html").writeText(SvgRaster.previewHtml(f.readText(), PreviewBackground.CHECKER, 400, 500))
    }

    @Test
    fun editorPageForBrowser() {
        val stub = "<script>var log=[];window.cfm={ready:function(v){log.push('ready');}," +
            "changed:function(t){log.push('changed:'+t.length);},selected:function(j){log.push('sel:'+j);}," +
            "tool:function(t){log.push('tool:'+t);},zoom:function(z){log.push('zoom:'+z);},error:function(e){log.push('err:'+e);}};</script>"
        val run = "<script>cf.load(" + SvgRaster.jsString(sample) + ");" +
            "var r=document.querySelector('#host rect');cf.tool('select');" +
            "document.title=log.join('|')+'|hasSvg:'+!!document.querySelector('#host svg');</script>"
        val page = SvgEditorScript.page(PreviewBackground.CHECKER.css).replace("<body>", "<body>$stub").replace("</body>", "$run</body>")
        java.io.File(System.getProperty("java.io.tmpdir"), "svg-editor-test.html").writeText(page)
        assertTrue(SvgAiPrompt.extract("Hier:\n```svg\n<svg xmlns=\"x\" onload=\"a()\"><script>x</script><rect/></svg>\n```") ==
            "<svg xmlns=\"x\"><rect/></svg>\n")
    }
}
