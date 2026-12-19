/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceExtensionsTest {
    @Test
    fun parsesJsonc() {
        val text = """
            { // Projekt
              "recommendations": ["a.lsp", "b.theme", "a.lsp"],
              "unwantedRecommendations": ["b.theme"],
            }
        """.trimIndent()
        val r = WorkspaceExtensions.parse(text)
        assertEquals(listOf("a.lsp", "b.theme"), r.recommended)
        assertEquals(listOf("a.lsp"), WorkspaceExtensions.missing(r, emptySet()))
        assertEquals(emptyList<String>(), WorkspaceExtensions.missing(r, setOf("a.lsp")))
    }

    @Test
    fun brokenFileIsEmpty() {
        assertEquals(WorkspaceExtensions.Recommendations(), WorkspaceExtensions.parse("{ nope"))
        assertEquals(WorkspaceExtensions.Recommendations(), WorkspaceExtensions.parse(null))
    }

    @Test
    fun addsAndRemoves() {
        val added = WorkspaceExtensions.withRecommendation(null, "x.tool", recommend = true)
        assertEquals(listOf("x.tool"), WorkspaceExtensions.parse(added).recommended)
        val withComment = """
            {
              // bleibt
              "recommendations": ["x.tool", "y.lsp"]
            }
        """.trimIndent()
        val removed = WorkspaceExtensions.withRecommendation(withComment, "x.tool", recommend = false)
        assertEquals(listOf("y.lsp"), WorkspaceExtensions.parse(removed).recommended)
        assertTrue(removed.contains("// bleibt"))
    }
}
