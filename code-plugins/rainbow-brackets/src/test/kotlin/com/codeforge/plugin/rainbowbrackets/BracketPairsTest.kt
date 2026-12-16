package com.codeforge.plugin.rainbowbrackets

import org.junit.Assert.assertEquals
import org.junit.Test

class BracketPairsTest {
    @Test
    fun depthColorsAndMismatch() {
        val text = "f(a[1], { \"(\" }) // )\n]"
        val d = BracketPairs.decorations(text, "kotlin", BracketPairs.DEFAULT_COLORS, 0x40, 100)
        assertEquals(listOf("(", "[", "]", "{", "}", ")", "]"), d.map { text.substring(it.start, it.end) })
        val c = BracketPairs.DEFAULT_COLORS
        assertEquals(listOf(c[0], c[1], c[1], c[1], c[1], c[0]), d.take(6).map { it.border })
        assertEquals(0xFFFF1744.toInt(), d.last().border)
    }

    @Test
    fun rustLifetimeIsNoString() {
        val text = "fn f<'a>(x: &'a str) { }"
        assertEquals(4, BracketPairs.decorations(text, "rust", BracketPairs.DEFAULT_COLORS, 0x40, 100).size)
    }
}
