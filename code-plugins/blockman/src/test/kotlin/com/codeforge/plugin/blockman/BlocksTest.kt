package com.codeforge.plugin.blockman

import org.junit.Assert.assertEquals
import org.junit.Test

class BlocksTest {
    private val text = "fun a() {\n    if (x) {\n        y()\n    }\n    val s = \"{\"\n}\nfun b() { }\n"

    @Test
    fun multilineBlocksOnly() {
        val b = Blocks.blocks(text, "kotlin", "{}")
        assertEquals(2, b.size)
        assertEquals(listOf(0, 1), b.map { it.depth })
    }

    @Test
    fun segmentsStartAtIndentAndFocusIsStronger() {
        val blocks = Blocks.blocks(text, "kotlin", "{}")
        val cursor = text.indexOf("y()")
        val d = Blocks.decorations(text, blocks, cursor, Blocks.DEFAULT_COLORS, 0x10, 0x20, 100)
        // äußerer Block: 6 Zeilen, innerer: 3 Zeilen
        assertEquals(9, d.size)
        val inner = d.filter { it.background and 0xFFFFFF == Blocks.DEFAULT_COLORS[1] and 0xFFFFFF }
        assertEquals(text.indexOf("if (x)"), inner.first().start)
        assertEquals(0x20, inner.first().background ushr 24)
    }
}
