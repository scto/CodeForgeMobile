package com.codeforge.feature.editor.treesitter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeSitterQueryTextTest {

    @Test
    fun `comments become ascii`() {
        val q = ";; Hervorhebung für Kotlin … → Zed\n(identifier) @variable ; Bezeichner für Größen\n"
        val out = TreeSitterQueryText.asciiComments(q)
        assertTrue(out.all { it.code < 128 })
        assertEquals(";; Hervorhebung fuer Kotlin ... -> Zed\n(identifier) @variable ; Bezeichner fuer Groessen\n", out)
    }

    @Test
    fun `strings stay untouched`() {
        val q = "((identifier) @x (#eq? @x \"größe;\")) ; Kommentar ü"
        assertEquals("((identifier) @x (#eq? @x \"größe;\")) ; Kommentar ue", TreeSitterQueryText.asciiComments(q))
        assertEquals("(a) @b", TreeSitterQueryText.asciiComments("(a) @b"))
    }
}
