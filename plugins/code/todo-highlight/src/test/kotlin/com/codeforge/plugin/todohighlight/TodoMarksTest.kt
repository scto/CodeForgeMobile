package com.codeforge.plugin.todohighlight

import org.junit.Assert.assertEquals
import org.junit.Test

class TodoMarksTest {
    private val kw = TodoMarks.parseKeywords(TodoMarks.DEFAULT_KEYWORDS)

    @Test
    fun onlyInComments() {
        val text = "val TODO = 1 // TODO(anna): später\n/* FIXME */ val x = \"BUG\"\n// todo klein"
        val d = TodoMarks.decorations(text, "kotlin", kw, onlyComments = true, caseSensitive = true)
        assertEquals(listOf("TODO(anna):", "FIXME"), d.map { text.substring(it.start, it.end) })
        assertEquals(0x66, d[0].background ushr 24)
    }

    @Test
    fun everywhereIgnoringCase() {
        val text = "todo: a NOTE b TODOS"
        val d = TodoMarks.decorations(text, "plaintext", kw, onlyComments = false, caseSensitive = false)
        assertEquals(listOf("todo:", "NOTE"), d.map { text.substring(it.start, it.end) })
    }
}
