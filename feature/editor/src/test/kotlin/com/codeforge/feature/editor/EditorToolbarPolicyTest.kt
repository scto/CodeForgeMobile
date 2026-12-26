package com.codeforge.feature.editor

import org.junit.Assert.assertFalse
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
}
