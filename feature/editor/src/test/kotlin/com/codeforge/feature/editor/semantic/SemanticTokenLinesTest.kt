package com.codeforge.feature.editor.semantic

import com.codeforge.core.domain.model.LspSemanticToken
import com.codeforge.feature.editor.treesitter.TsColorGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticTokenLinesTest {
    private fun tok(line: Int, start: Int, len: Int, type: String = "parameter") = LspSemanticToken(line, start, len, type)

    @Test
    fun insertShiftsTokensBehind() {
        val lines = SemanticTokenLines(listOf(tok(0, 0, 3), tok(0, 10, 2), tok(1, 4, 1)))
        lines.adjustInsert(0, 5, 0, 8)
        assertEquals(listOf(tok(0, 0, 3), tok(0, 13, 2)), lines.line(0))
        assertEquals(listOf(tok(1, 4, 1)), lines.line(1))
    }

    @Test
    fun newlineMovesRestAndBelow() {
        val lines = SemanticTokenLines(listOf(tok(0, 0, 3), tok(0, 10, 2), tok(1, 4, 1)))
        lines.adjustInsert(0, 6, 1, 0)
        assertEquals(listOf(tok(0, 0, 3)), lines.line(0))
        assertEquals(listOf(tok(1, 4, 2)), lines.line(1))
        assertEquals(listOf(tok(2, 4, 1)), lines.line(2))
    }

    @Test
    fun typingInsideATokenDropsIt() {
        val lines = SemanticTokenLines(listOf(tok(0, 4, 6)))
        lines.adjustInsert(0, 6, 0, 7)
        assertTrue(lines.line(0).isEmpty())
    }

    @Test
    fun deleteJoinsLines() {
        val lines = SemanticTokenLines(listOf(tok(0, 0, 2), tok(1, 3, 2), tok(2, 1, 1), tok(3, 0, 1)))
        // Von (0, 5) bis (2, 1) löschen: Zeile 1 verschwindet, Rest von Zeile 2 hängt an Zeile 0.
        lines.adjustDelete(0, 5, 2, 1)
        assertEquals(listOf(tok(0, 0, 2), tok(0, 5, 1)), lines.line(0))
        assertEquals(listOf(tok(1, 0, 1)), lines.line(1))
    }

    @Test
    fun overlayCutsRunsAtTokenBorders() {
        val runs = listOf(StyleRun(0, 1L), StyleRun(8, 2L))
        val out = SemanticOverlay.apply(runs, listOf(tok(0, 4, 2), tok(0, 9, 1))) { _, _ -> 7L }
        assertEquals(listOf(StyleRun(0, 1L), StyleRun(4, 7L), StyleRun(6, 1L), StyleRun(8, 2L), StyleRun(9, 7L), StyleRun(10, 2L)), out)
    }

    @Test
    fun unknownTypeKeepsBaseStyle() {
        val runs = listOf(StyleRun(0, 1L))
        assertEquals(runs, SemanticOverlay.apply(runs, listOf(tok(0, 2, 2))) { _, _ -> null })
    }

    @Test
    fun colorGroups() {
        assertEquals(TsColorGroup.TYPE, SemanticTokenColors.groupFor(tok(0, 0, 1, "interface")))
        assertEquals(TsColorGroup.PROPERTY, SemanticTokenColors.groupFor(tok(0, 0, 1, "property")))
        assertEquals(
            TsColorGroup.CONSTANT,
            SemanticTokenColors.groupFor(LspSemanticToken(0, 0, 1, "variable", setOf("readonly", "static"))),
        )
    }
}
