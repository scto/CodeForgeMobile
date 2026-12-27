package com.codeforge.plugin.markdowntools

import org.junit.Assert.assertEquals
import org.junit.Test

class MdToolsTest {
    private val doc = """
        # Titel
        <!-- toc -->
        alt
        <!-- tocstop -->
        ## Erste Schritte
        ### Was ist `X`?
        ```
        ## kein Kopf
        ```
        ## Erste Schritte
    """.trimIndent()

    @Test
    fun `builds toc with github anchors`() {
        assertEquals(
            "- [Erste Schritte](#erste-schritte)\n  - [Was ist `X`?](#was-ist-x)\n- [Erste Schritte](#erste-schritte-1)",
            MdTools.toc(doc),
        )
    }

    @Test
    fun `updates toc between markers`() {
        val out = MdTools.updateToc(doc)!!
        assert("alt" !in out)
        assertEquals(1, Regex("<!-- toc -->").findAll(out).count())
    }

    @Test
    fun `formats table with alignment`() {
        val t = listOf("|a|bbb|", "|:-|-:|", "|cccc|d|")
        assertEquals(listOf("| a    | bbb |", "| :--- | --: |", "| cccc | d   |"), MdTools.formatTable(t))
    }

    @Test
    fun `renumbers ordered lists`() {
        assertEquals("1. a\n2. b\n   3. x\n   4. y\n3. c", MdTools.renumber("1. a\n5. b\n   3. x\n   9. y\n7. c"))
    }

    @Test
    fun `toggles tasks`() {
        assertEquals("- [x] Brot", MdTools.toggleTask("- [ ] Brot"))
        assertEquals("- [ ] Brot", MdTools.toggleTask("- [x] Brot"))
        assertEquals("  * [ ] Brot", MdTools.toggleTask("  * Brot"))
        assertEquals("- [ ] Brot", MdTools.toggleTask("Brot"))
    }

    @Test
    fun `parses levels`() {
        assertEquals(2..3, MdTools.levels("2-3"))
        assertEquals(1..1, MdTools.levels("1"))
        assertEquals(2..3, MdTools.levels(""))
    }
}
