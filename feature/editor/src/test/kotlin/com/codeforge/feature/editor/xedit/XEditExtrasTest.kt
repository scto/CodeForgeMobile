package com.codeforge.feature.editor.xedit

import com.codeforge.core.domain.model.LspCodeLens
import com.codeforge.core.domain.model.LspDocumentHighlight
import com.codeforge.core.domain.model.LspDocumentLink
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import com.codeforge.feature.editor.overlay.ConflictBlock
import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.TextDecoration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XEditExtrasTest {
    private val colors = XEditExtraColors(1, 2, 3, 4, 5)
    private fun range(l: Int, a: Int, b: Int) = LspRange(LspPosition(l, a), LspPosition(l, b))

    @Test
    fun lineEndInlaysSitBehindTheLine() {
        val lens = LspCodeLens(range(2, 0, 3), "3 references", "cmd")
        val inlays = XEditExtras.lineEndInlays(
            XEditExtrasInput(lenses = listOf(lens), notes = listOf(LineAnnotation(2, "note"))),
        ) { 10 }
        val line3 = inlays.getValue(3)
        assertEquals(listOf("3 references", "note"), line3.map { it.label })
        assertTrue(line3.all { it.column == 11 })
        assertEquals(XEditLineAction.Lens(lens), line3.first().tag)
    }

    @Test
    fun backgroundsCoverAllSources() {
        val text = """
            <<<<<<< a
            ours
            =======
            theirs
            >>>>>>> b
            val x = 1
        """.trimIndent()
        val bg = XEditExtras.backgrounds(
            text,
            listOf(LspDocumentHighlight(range(5, 4, 5), write = true)),
            listOf(TextDecoration(text.indexOf("val"), text.indexOf("val") + 3, 9)),
            listOf(ConflictBlock(0, null, 2, 4, "a", "b")),
            colors,
        )
        assertEquals(LineBackground(0, 4, 3), bg.getValue(1).single())
        assertEquals(LineBackground(0, 6, 4), bg.getValue(3).single())
        assertEquals(listOf(LineBackground(0, 3, 9), LineBackground(4, 5, 2)), bg.getValue(5))
    }

    @Test
    fun linksOnlySingleLine() {
        val links = XEditExtras.links(
            listOf(LspDocumentLink(range(1, 2, 6), "https://x"), LspDocumentLink(LspRange(LspPosition(1, 0), LspPosition(2, 1)), null)),
        )
        assertEquals(mapOf(1 to listOf(2 until 6)), links)
    }
}
