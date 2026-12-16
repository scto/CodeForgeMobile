package com.codeforge.plugin.indentrainbow

import org.junit.Assert.assertEquals
import org.junit.Test

class IndentLevelsTest {
    @Test
    fun levelsAndErrors() {
        val text = "a\n    b\n        c\n   d\n\t\te\n    \n"
        val d = IndentLevels.decorations(text, 4, IndentLevels.DEFAULT_COLORS, 0x20, 0x4D, 100)
        // b: 1 Stufe, c: 2, d: Fehler, e: 2 Tabs
        assertEquals(6, d.size)
        assertEquals(0x4D, d[3].background ushr 24)
        assertEquals(text.indexOf("\t\te"), d[4].start)
        assertEquals(1, d[4].end - d[4].start)
    }

    @Test
    fun detectsTwoAndFour() {
        assertEquals(2, IndentLevels.detectTabSize("a:\n  b:\n    c: 1\n  d: 2\n"))
        assertEquals(4, IndentLevels.detectTabSize("def f():\n    x = 1\n        y\n"))
        assertEquals(4, IndentLevels.detectTabSize("keine\neinrückung"))
    }
}
