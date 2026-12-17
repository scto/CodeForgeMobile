/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.overlay

import com.codeforge.core.domain.model.LspDocumentLink
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LspExtrasRulesTest {

    private val text = listOf("ab", "cdef", "", "xyz").joinToString("\n")

    @Test
    fun `offset and position round trip`() {
        listOf(0, 2, 3, 6, 7, 8, 9, 12).forEach { o ->
            assertEquals(o, LspExtrasRules.offsetOf(text, LspExtrasRules.positionOf(text, o)))
        }
        assertEquals(LspPosition(1, 2), LspExtrasRules.positionOf(text, 5))
        assertEquals(7, LspExtrasRules.offsetOf(text, LspPosition(1, 99)))
        assertEquals(text.length, LspExtrasRules.offsetOf(text, LspPosition(9, 0)))
    }

    @Test
    fun `link found at position`() {
        val r = LspRange(LspPosition(1, 1), LspPosition(1, 3))
        val links = listOf(LspDocumentLink(r, "file:///a.xml"), LspDocumentLink(r, null))
        assertEquals("file:///a.xml", LspExtrasRules.linkAt(links, LspPosition(1, 3))?.target)
        assertNull(LspExtrasRules.linkAt(links, LspPosition(1, 4)))
        assertNull(LspExtrasRules.linkAt(links.drop(1), LspPosition(1, 2)))
    }

    @Test
    fun `reference commands detected`() {
        assertTrue(LspExtrasRules.isReferencesCommand("xml.show.references"))
        assertTrue(LspExtrasRules.isReferencesCommand("editor.action.showReferences"))
        assertFalse(LspExtrasRules.isReferencesCommand("rust-analyzer.runSingle"))
        assertFalse(LspExtrasRules.isReferencesCommand(null))
    }
}
