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
        assertFalse(Drawio.isDiagram("/p/a.drawio.svg"))
    }
}
