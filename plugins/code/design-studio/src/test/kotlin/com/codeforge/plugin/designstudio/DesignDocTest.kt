package com.codeforge.plugin.designstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignDocTest {
    private val doc = DesignDoc.create(listOf(Triple("Start", 360, 800), Triple("Detail", 412, 915)))

    @Test
    fun createsFramesSideBySide() {
        val frames = DesignDoc.frames(doc)
        assertEquals(listOf("Start", "Detail"), frames.map { it.name })
        assertEquals(40f, frames[0].x)
        assertEquals(480f, frames[1].x)
        assertTrue(DesignDoc.isDesign(doc))
        assertTrue("viewBox=\"0 0 932 995\"" in doc)
    }

    @Test
    fun frameSvgIsStandalone() {
        val withShape = doc.replace("fill=\"#FFFFFF\"/>\n  </svg>", "fill=\"#FFFFFF\"/>\n    <circle cx=\"10\" cy=\"10\" r=\"5\"/>\n  </svg>")
            .replace("data-cfdesign=\"1\" ", "data-cfdesign=\"1\" ").replaceFirst(">\n", ">\n<defs><linearGradient id=\"g\"/></defs>\n")
        val svg = DesignDoc.frameSvg(withShape, 0)
        assertNotNull(svg)
        assertTrue(svg!!.startsWith("<svg xmlns=\"http://www.w3.org/2000/svg\""))
        assertTrue("viewBox=\"0 0 360 800\"" in svg)
        assertTrue("<circle" in svg)
        assertTrue("linearGradient" in svg)
        assertFalse("data-frame" in svg)
    }

    @Test
    fun updateAddAndRemove() {
        val updated = DesignDoc.updateFrame(doc, 1, "Profil \"neu\"", 2000, 1000)
        val frames = DesignDoc.frames(updated)
        assertEquals("Profil \"neu\"", frames[1].name)
        assertEquals(2000f, frames[1].width)
        assertTrue("viewBox=\"0 0 2520 1080\"" in updated)
        val added = DesignDoc.addFrame(updated, "Icon", 512, 512)
        assertEquals(3, DesignDoc.frames(added).size)
        assertEquals(2560f, DesignDoc.frames(added)[2].x)
        val removed = DesignDoc.removeFrame(added, 0)
        assertEquals(listOf("Profil \"neu\"", "Icon"), DesignDoc.frames(removed).map { it.name })
    }

    @Test
    fun wrapsPlainSvg() {
        val wrapped = DesignDoc.wrap("<?xml version=\"1.0\"?>\n<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 24 24\"><path d=\"M0 0h24\"/></svg>", "Logo")
        val frame = DesignDoc.frames(wrapped).single()
        assertEquals(24f, frame.width)
        val svg = DesignDoc.frameSvg(wrapped, 0)!!
        assertTrue("<path d=\"M0 0h24\"/>" in svg)
        assertTrue("width=\"100%\"" in svg)
        assertEquals("mein-screen-2", DesignDoc.slug("Mein Screen 2!"))
        val imported = DesignDoc.addSvgFrame(wrapped, "<svg width=\"48\" height=\"32\"><rect/></svg>", "Import")
        assertEquals(listOf(24f, 48f), DesignDoc.frames(imported).map { it.width })
        assertTrue("<rect/>" in DesignDoc.frameSvg(imported, 1)!!)
    }

    @Test
    fun insertsImageCentered() {
        val frame = DesignDoc.frames(doc)[0]
        val markup = DesignDoc.imageMarkup("data:image/png;base64,AA", 1000, 500, frame)
        assertTrue("width=\"288\" height=\"144\"" in markup)
        assertTrue("x=\"36\" y=\"328\"" in markup)
        val withImage = DesignDoc.insertIntoFrame(doc, 0, markup)
        assertTrue("<image" in DesignDoc.frameSvg(withImage, 0)!!)
        assertFalse("<image" in DesignDoc.frameSvg(withImage, 1)!!)
    }

    @Test
    fun frameContentReplacedAndPromptStored() {
        var doc = DesignDoc.create(listOf(Triple("Phone", 360, 800), Triple("Icon", 512, 512)))
        assertTrue(!DesignDoc.hasContent(doc, 1))
        doc = DesignDoc.setFrameContent(doc, 1, "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 512 512\"><circle r=\"9\"/></svg>")
        assertTrue(DesignDoc.hasContent(doc, 1))
        assertTrue(!DesignDoc.hasContent(doc, 0))
        doc = DesignDoc.setFrameContent(doc, 1, "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 512 512\"><rect width=\"3\"/></svg>")
        val icon = DesignDoc.frameSvg(doc, 1).orEmpty()
        assertTrue("<rect width=\"3\"/>" in icon && "circle" !in icon)
        assertTrue("data-frame-bg" in doc)
        doc = DesignDoc.withAiPrompt(doc, "Wetter-App \"hell\"")
        assertEquals("Wetter-App \"hell\"", DesignDoc.aiPrompt(doc))
        assertEquals(2, DesignDoc.frames(doc).size)
    }

    @Test
    fun promptsCarryFrameSizeAndFormat() {
        val f = DesignFrame(0, "Tablet", 0f, 0f, 800f, 1280f)
        val p = DesignAiPrompt.create("Logo", f, listOf("Tablet", "Web"), reference = "<svg/>")
        assertTrue("800×1280" in p && "Hochformat" in p && "Web" in p && "<svg/>" in p)
        val m = DesignAiPrompt.modify("blauer", f, "<svg>x</svg>", "Logo")
        assertTrue("Ursprünglicher Auftrag des Designs: Logo" in m && "<svg>x</svg>" in m)
    }
}
