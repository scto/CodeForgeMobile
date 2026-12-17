package com.codeforge.plugin.partialdiff

import org.junit.Assert.assertEquals
import org.junit.Test

class LineDiffTest {
    @Test
    fun `finds added and removed lines`() {
        val rows = LineDiff.diff("a\nb\nc\n", "a\nx\nc")
        assertEquals(
            listOf(
                DiffRow(DiffRow.Kind.SAME, "a", 1, 1),
                DiffRow(DiffRow.Kind.ADDED, "x", null, 2),
                DiffRow(DiffRow.Kind.REMOVED, "b", 2, null),
                DiffRow(DiffRow.Kind.SAME, "c", 3, 3),
            ),
            rows,
        )
        assertEquals(1 to 1, LineDiff.stats(rows))
    }

    @Test
    fun `ignores whitespace when asked`() {
        assertEquals(0 to 0, LineDiff.stats(LineDiff.diff("val  x = 1", "val x=1", ignoreWhitespace = true)))
        assertEquals(1 to 1, LineDiff.stats(LineDiff.diff("val  x = 1", "val x=1")))
    }

    @Test
    fun `empty sides`() {
        assertEquals(listOf(DiffRow(DiffRow.Kind.ADDED, "a", null, 1)), LineDiff.diff("", "a"))
        assertEquals(emptyList<DiffRow>(), LineDiff.diff("", ""))
    }
}
