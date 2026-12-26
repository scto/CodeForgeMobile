package com.codeforge.feature.editor

import com.codeforge.core.domain.extension.ide.IdeStatusItem
import com.codeforge.feature.editor.plugin.StatusItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorToolbarPolicyTest {
    @Test
    fun lightbulbOnlyWithDiagnostics() {
        assertTrue(EditorToolbarPolicy.showLightbulb(isLspConnected = true, codeActionProvider = true, hasDiagnostics = true, isImage = false))
        assertTrue(EditorToolbarPolicy.showLightbulb(isLspConnected = true, codeActionProvider = null, hasDiagnostics = true, isImage = false))
        assertFalse(EditorToolbarPolicy.showLightbulb(isLspConnected = true, codeActionProvider = true, hasDiagnostics = false, isImage = false))
        assertFalse(EditorToolbarPolicy.showLightbulb(isLspConnected = false, codeActionProvider = true, hasDiagnostics = true, isImage = false))
        assertFalse(EditorToolbarPolicy.showLightbulb(isLspConnected = true, codeActionProvider = false, hasDiagnostics = true, isImage = false))
        assertFalse(EditorToolbarPolicy.showLightbulb(isLspConnected = true, codeActionProvider = true, hasDiagnostics = true, isImage = true))
    }

    @Test
    fun lspActionNeedsCapability() {
        assertTrue(EditorToolbarPolicy.lspAllows(isLspConnected = true, isImage = false, capability = null))
        assertFalse(EditorToolbarPolicy.lspAllows(isLspConnected = true, isImage = false, capability = false))
        assertFalse(EditorToolbarPolicy.lspAllows(isLspConnected = false, isImage = false, capability = true))
    }

    @Test
    fun pinsAtMostFour() {
        assertEquals(setOf("save"), EditorToolbarPolicy.togglePin(emptySet(), "save"))
        assertEquals(emptySet<String>(), EditorToolbarPolicy.togglePin(setOf("save"), "save"))
        assertNull(EditorToolbarPolicy.togglePin(setOf("a", "b", "c", "d"), "e"))
    }

    @Test
    fun statusCollapsesByPriority() {
        val items = listOf(
            IdeStatusItem("p", "low", "low", priority = 1),
            IdeStatusItem("p", "high", "high", priority = 9),
            IdeStatusItem("q", "mid", "mid", priority = 5),
        )
        val (shown, folded) = StatusItems.collapse(items)
        assertEquals(listOf("high"), shown.map { it.id })
        assertEquals(listOf("mid", "low"), folded.map { it.id })
    }
}
