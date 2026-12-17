/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HoverPopupRulesTest {

    @Test
    fun `identifier at cursor`() {
        val line = "    val total = sum(a, b)"
        assertTrue(HoverPopupRules.isOnIdentifier(line, 8)) // in "total"
        assertTrue(HoverPopupRules.isOnIdentifier(line, 13)) // direkt hinter "total"
        assertFalse(HoverPopupRules.isOnIdentifier(line, 2)) // Einrückung
        assertFalse(HoverPopupRules.isOnIdentifier(line, 15)) // zwischen "=" und Leerzeichen
        assertTrue(HoverPopupRules.isOnIdentifier("_x", 0))
        assertFalse(HoverPopupRules.isOnIdentifier("", 0))
    }

    @Test
    fun `card above line`() {
        val (x, y) = HoverPopupRules.place(300, 500, 540, 400, 200, 1000, 2000, 10)
        assertEquals(280, x)
        assertEquals(290, y)
    }

    @Test
    fun `card below near top`() {
        val (x, y) = HoverPopupRules.place(950, 20, 60, 400, 200, 1000, 2000, 10)
        assertEquals(590, x) // rechts begrenzt
        assertEquals(70, y)
        val (x2, _) = HoverPopupRules.place(0, 20, 60, 400, 200, 1000, 2000, 10)
        assertEquals(10, x2)
    }

    @Test
    fun `card clamped`() {
        val (_, y) = HoverPopupRules.place(100, 50, 90, 400, 300, 1000, 320, 10)
        assertEquals(20, y)
    }
}
