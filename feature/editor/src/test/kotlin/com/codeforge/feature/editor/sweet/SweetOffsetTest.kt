package com.codeforge.feature.editor.sweet

import org.junit.Assert.assertEquals
import org.junit.Test

class SweetOffsetTest {
    @Test
    fun offsetsFromLineAndColumn() {
        val text = listOf("ab", "cde", "", "f").joinToString("\n")
        assertEquals(0, offsetOf(text, 0, 0))
        assertEquals(4, offsetOf(text, 1, 1))
        assertEquals(7, offsetOf(text, 2, 0))
        assertEquals(text.length, offsetOf(text, 9, 0))
    }
}
