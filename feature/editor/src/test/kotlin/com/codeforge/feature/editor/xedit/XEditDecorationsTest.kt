package com.codeforge.feature.editor.xedit

import com.codeforge.core.domain.model.DiagnosticSeverity
import com.codeforge.core.domain.model.LspDiagnostic
import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspInlayHintKind
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import x.github.module.editor.layout.Inlay

/** Umrechnung von Diagnosen und Inlay-Hinweisen für den xedit-Editor. */
class XEditDecorationsTest {
    private val red = 1

    @Test
    fun splitsMultiLineDiagnostic() {
        val d = LspDiagnostic(LspRange(LspPosition(1, 4), LspPosition(2, 3)), DiagnosticSeverity.ERROR, "x")
        val map = XEditDecorations.squiggles(listOf(d), 0, { 10 }) { red }
        assertEquals(Squiggle(4, 10, red), map[1]?.single())
        assertEquals(Squiggle(0, 3, red), map[2]?.single())
    }

    @Test
    fun noneStyleHidesDiagnostics() {
        val d = LspDiagnostic(LspRange(LspPosition(0, 0), LspPosition(0, 0)), DiagnosticSeverity.WARNING, "x")
        assertTrue(XEditDecorations.squiggles(listOf(d), XEditDecorations.STYLE_NONE, { 1 }) { red }.isEmpty())
        assertEquals(Squiggle(0, 1, red, straight = true), XEditDecorations.squiggles(listOf(d), 1, { 1 }) { red }[0]?.single())
    }

    @Test
    fun mapsInlayKindsAndSwatches() {
        val hints = listOf(
            LspInlayHint(LspPosition(0, 5), ": Int", LspInlayHintKind.TYPE),
            LspInlayHint(LspPosition(0, 9), "name:", LspInlayHintKind.PARAMETER),
            LspInlayHint(LspPosition(3, 2), "#FF6366F1", LspInlayHintKind.RESOURCE),
        )
        val map = XEditDecorations.inlays(hints)
        assertEquals(listOf(6, 10), map[1]?.map { it.column })
        assertEquals(Inlay.KIND_PARAMETER, map[1]?.get(1)?.kind)
        val color = map[4]?.single()
        assertEquals(Inlay.KIND_VALUE, color?.kind)
        assertEquals(0xFF6366F1.toInt(), color?.swatch)
    }
}
