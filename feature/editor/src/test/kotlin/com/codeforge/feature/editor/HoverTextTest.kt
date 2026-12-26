package com.codeforge.feature.editor

import com.codeforge.core.domain.model.DiagnosticSeverity
import com.codeforge.core.domain.model.LspDiagnostic
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import com.codeforge.feature.editor.overlay.HoverPopupRules
import com.codeforge.feature.editor.ui.InlineMarkdown
import com.codeforge.feature.editor.ui.InlineMarkdown.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HoverTextTest {
    @Test
    fun parsesInlineMarkdown() {
        val s = InlineMarkdown.parse("**scto**, vor 2 Monaten · `4bdb999` und *neu* [Doku](https://x.y)")
        assertEquals(
            listOf(Kind.BOLD, Kind.TEXT, Kind.CODE, Kind.TEXT, Kind.ITALIC, Kind.TEXT, Kind.LINK),
            s.map { it.kind },
        )
        assertEquals("scto", s[0].text)
        assertEquals("https://x.y", s.last().target)
    }

    @Test
    fun stripsAnsiFromAuthors() {
        assertEquals("scto", InlineMarkdown.clean("\u001B[D\u001B[D\u001B[Dscto"))
        assertEquals("a\nb", InlineMarkdown.clean("a\u0007\nb"))
    }

    @Test
    fun keepsSnakeCaseAndStars() {
        val s = InlineMarkdown.parse("snake_case_name und 2 * 3 * 4")
        assertEquals(listOf(Kind.TEXT), s.map { it.kind })
    }

    @Test
    fun formatsDiagnosticsAtPosition() {
        val d = listOf(
            LspDiagnostic(LspRange(LspPosition(10, 0), LspPosition(10, 40)), DiagnosticSeverity.WARNING, "Unused import", "kmp-lsp"),
            LspDiagnostic(LspRange(LspPosition(12, 0), LspPosition(12, 5)), DiagnosticSeverity.ERROR, "Other"),
        )
        assertEquals("⚠️ **kmp-lsp**: Unused import", HoverPopupRules.diagnosticsText(d, 10, 7))
        assertNull(HoverPopupRules.diagnosticsText(d, 11, 0))
    }
}
