package com.codeforge.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ToolCatalogTest {

    private val sample = """
        {"formatVersion":1,"updated":"2026-12-25","tools":[
          {"id":"ndk","title":"Android NDK","releases":[
            {"id":"ndk;r30","version":"r30","label":"r30","channel":"stable","distros":["termux","ubuntu"],
             "downloadBytes":{"aarch64":100,"arm":200}},
            {"id":"ndk;r29","version":"r29","label":"r29","recommended":true,"notes":"nativ"}]},
          {"id":"cmake","releases":[{"id":"cmake;termux","version":"termux","distros":["termux"],"downloadBytes":5}]}
        ]}
    """.trimIndent()

    @Test
    fun parsesPerArch() {
        assertEquals(200L, ToolCatalog.parse(sample, "arm").release("ndk;r30")?.downloadBytes)
        assertEquals(100L, ToolCatalog.parse(sample, "aarch64").release("ndk;r30")?.downloadBytes)
        assertEquals(5L, ToolCatalog.parse(sample).release("cmake;termux")?.downloadBytes)
    }

    @Test
    fun recommendedAndDistro() {
        val c = ToolCatalog.parse(sample)
        assertEquals("ndk;r29", c.recommended("ndk", "ubuntu")?.id)
        assertFalse(c.release("cmake;termux")!!.availableIn("ubuntu"))
        assertTrue(c.release("ndk;r29")!!.availableIn("ubuntu"))
    }

    @Test
    fun brokenIsEmpty() {
        assertTrue(ToolCatalog.parse("{nope").isEmpty)
        assertFalse(ToolCatalog.isValid("{}"))
    }

    @Test
    fun bundledAssetParses() {
        val asset = File("../../libs/terminal-engine/src/main/assets/tool-catalog.json")
        if (!asset.isFile) return
        val c = ToolCatalog.parse(asset.readText())
        assertTrue(c.recommended("jdk", "termux") != null && c.recommended("ndk", "ubuntu") != null)
    }
}
