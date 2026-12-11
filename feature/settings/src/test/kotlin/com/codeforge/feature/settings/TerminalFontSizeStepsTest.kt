package com.codeforge.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalFontSizeStepsTest {
    private val densities = listOf(1.5f, 2f, 2.25f, 2.625f, 2.75f, 3f, 3.5f, 4f)

    @Test
    fun `jede Stufe bleibt erhalten`() {
        for (d in densities) {
            for (sp in TerminalFontSize.MIN_SP..TerminalFontSize.MAX_SP) {
                val px = TerminalFontSize.spToPx(sp, d)
                assertEquals("Dichte $d", 0, px % 2)
                assertEquals("Dichte $d, $sp sp", sp, TerminalFontSize.displaySp(sp, px, d))
            }
        }
    }

    @Test
    fun `Zoom im Terminal gewinnt`() {
        assertEquals(20, TerminalFontSize.displaySp(12, 60, 3f))
        assertEquals(TerminalFontSize.DEFAULT_SP, TerminalFontSize.displaySp(0, null, 3f))
        assertEquals(16, TerminalFontSize.displaySp(16, null, 3f))
    }
}
