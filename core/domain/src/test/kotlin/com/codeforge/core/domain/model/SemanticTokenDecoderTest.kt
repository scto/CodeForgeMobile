package com.codeforge.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SemanticTokenDecoderTest {
    private val types = listOf("class", "parameter", "property")
    private val modifiers = listOf("declaration", "readonly", "deprecated")

    @Test
    fun decodesRelativePositions() {
        // Zeile 2, Spalte 5, Länge 3, class, declaration | Zeile 2, Spalte 10, parameter | Zeile 4, Spalte 1, property, deprecated
        val data = intArrayOf(2, 5, 3, 0, 1, 0, 5, 4, 1, 0, 2, 1, 6, 2, 4)
        val tokens = SemanticTokenDecoder.decode(data, types, modifiers)
        assertEquals(
            listOf(
                LspSemanticToken(2, 5, 3, "class", setOf("declaration")),
                LspSemanticToken(2, 10, 4, "parameter"),
                LspSemanticToken(4, 1, 6, "property", setOf("deprecated")),
            ),
            tokens,
        )
    }

    @Test
    fun skipsUnknownAndTail() {
        val data = intArrayOf(0, 0, 3, 9, 0, 0, 4, 2, 1, 0, 1, 2)
        assertEquals(listOf(LspSemanticToken(0, 4, 2, "parameter")), SemanticTokenDecoder.decode(data, types, modifiers))
    }
}
