/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkedEditMirrorTest {

    // Wendet eine Änderung an, ruft die Spiegelung auf und wendet deren Ersetzungen an.
    private fun type(text: String, mirror: LinkedEditMirror, start: Int, removed: Int, insert: String): String {
        var t = text.substring(0, start) + insert + text.substring(start + removed)
        val edits = mirror.onChange(start, removed, insert.length) { a, b -> t.substring(a, b) }
        edits.forEach { e -> t = t.substring(0, e.start) + e.text + t.substring(e.end) }
        return t
    }

    private fun rangesOf(text: String, word: String): List<IntRange> {
        val first = text.indexOf(word)
        val second = text.indexOf(word, first + word.length)
        return listOf(first until first + word.length, second until second + word.length)
    }

    @Test
    fun `typing mirrors to end tag`() {
        val text = "<Linear a=\"1\">x</Linear>"
        val mirror = LinkedEditMirror(rangesOf(text, "Linear"))
        val out = type(text, mirror, 7, 0, "Layout")
        assertEquals("<LinearLayout a=\"1\">x</LinearLayout>", out)
        assertEquals(listOf("LinearLayout", "LinearLayout"), mirror.ranges.map { out.substring(it.first, it.last + 1) })
    }

    @Test
    fun `deleting mirrors and continues`() {
        var text = "<View></View>"
        val mirror = LinkedEditMirror(rangesOf(text, "View"))
        text = type(text, mirror, 4, 1, "")
        assertEquals("<Vie></Vie>", text)
        text = type(text, mirror, 10, 0, "w2")
        assertEquals("<View2></View2>", text)
    }

    @Test
    fun `edit outside shifts ranges`() {
        var text = "ab <p>x</p>"
        val mirror = LinkedEditMirror(rangesOf(text, "p"))
        text = type(text, mirror, 0, 0, "zz")
        assertTrue(mirror.active)
        text = type(text, mirror, 7, 0, "re")
        assertEquals("zzab <pre>x</pre>", text)
    }

    @Test
    fun `cutting a range ends session`() {
        val text = "<a></a>"
        val mirror = LinkedEditMirror(rangesOf(text, "a"))
        type(text, mirror, 0, 3, "")
        assertFalse(mirror.active)
    }
}
