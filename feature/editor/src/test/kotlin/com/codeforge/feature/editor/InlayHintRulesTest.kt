// Modul: :feature:editor
package com.codeforge.feature.editor

import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspInlayHintKind
import com.codeforge.core.domain.model.LspInlayHintPart
import com.codeforge.core.domain.model.LspLocation
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import com.codeforge.core.domain.model.LspTextEdit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InlayHintRulesTest {
    private val pos = LspPosition(3, 7)
    private val range = LspRange(LspPosition(9, 0), LspPosition(9, 5))

    @Test
    fun filtersByKind() {
        val hints = listOf(
            LspInlayHint(pos, ": Int", LspInlayHintKind.TYPE),
            LspInlayHint(pos, "name:", LspInlayHintKind.PARAMETER),
            LspInlayHint(pos, "\"App\"", LspInlayHintKind.RESOURCE),
        )
        val filter = InlayHintRules.filterOf(mapOf(InlayHintRules.KEY_TYPES to "false"))
        assertEquals(listOf("name:", "\"App\""), InlayHintRules.apply(hints, filter).map { it.label })
        assertEquals(3, InlayHintRules.apply(hints, InlayHintRules.Filter()).size)
    }

    @Test
    fun resolveOnlyWhenEmpty() {
        assertTrue(InlayHintRules.needsResolve(LspInlayHint(pos, ": Int", LspInlayHintKind.TYPE, raw = "{}")))
        assertFalse(InlayHintRules.needsResolve(LspInlayHint(pos, ": Int", LspInlayHintKind.TYPE, tooltip = "t", raw = "{}")))
        assertFalse(InlayHintRules.needsResolve(LspInlayHint(pos, "\"App\"", LspInlayHintKind.RESOURCE, raw = "{}")))
        assertFalse(InlayHintRules.needsResolve(LspInlayHint(pos, ": Int", LspInlayHintKind.TYPE)))
    }

    @Test
    fun popupWithLocationAndEdits() {
        val hint = LspInlayHint(
            pos, ": List<String>", LspInlayHintKind.TYPE,
            parts = listOf(LspInlayHintPart(": "), LspInlayHintPart("List", tooltip = "kotlin.collections.List", location = LspLocation("file:///p/List.kt", range))),
            textEdits = listOf(LspTextEdit(LspRange(pos, pos), ": List<String>")),
        )
        val popup = InlayHintRules.popup(hint)!!
        assertTrue(popup.text.startsWith("kotlin.collections.List"))
        assertEquals("file:///p/List.kt#L10", popup.linkTarget)
        assertEquals(1, popup.insertEdits.size)
        assertEquals(10, InlayHintRules.lineOf(popup.linkTarget!!))
    }

    @Test
    fun offsets() {
        assertEquals(6, InlayHintRules.offsetOf("ab\ncdef\n", 1, 3))
        assertNull(InlayHintRules.offsetOf("ab", 2, 0))
        assertNull(InlayHintRules.lineOf("https://x"))
    }
}
