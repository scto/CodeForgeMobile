package com.codeforge.feature.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderEditorOverridesTest {
    @Test
    fun appliesKnownKeys() {
        val r = FolderEditorOverrides.apply(
            EditorDisplaySettings(),
            mapOf("tabSize" to "2", "fontSize" to "16", "wordWrap" to "true", "hardTabs" to "true", "minimap" to "false", "x" to "1", "tabSize2" to "z"),
        )
        assertEquals(2, r.tabSize)
        assertEquals(16f, r.fontSizeSp)
        assertTrue(r.wordWrap)
        assertFalse(r.softTabs)
        assertFalse(r.minimapEnabled)
        assertEquals(4, FolderEditorOverrides.apply(EditorDisplaySettings(), mapOf("tabSize" to "99")).tabSize)
    }
}
