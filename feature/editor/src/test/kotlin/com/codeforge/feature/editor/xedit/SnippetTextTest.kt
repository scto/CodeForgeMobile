package com.codeforge.feature.editor.xedit

import org.junit.Assert.assertEquals
import org.junit.Test

/** Snippet-Text für die Vervollständigung im xedit-Editor. */
class SnippetTextTest {
    @Test
    fun placeholdersBecomeStops() {
        val s = SnippetText.parse("fun \${1:name}(\$2) {\n    \$0\n}")
        assertEquals("fun name() {\n    \n}", s.text)
        assertEquals(listOf(4 to 8, 9 to 9, 17 to 17), s.stops)
    }

    @Test
    fun choiceAndEscape() {
        val s = SnippetText.parse("\${1|val,var|} x = \\\$y")
        assertEquals("val x = \$y", s.text)
        assertEquals(listOf(0 to 3), s.stops)
    }

    @Test
    fun plainTextHasNoStops() {
        assertEquals(SnippetText("println", emptyList()), SnippetText.parse("println"))
    }
}
