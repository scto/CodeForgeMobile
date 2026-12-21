package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.datastore.proto.EditorConfig
import com.codeforge.core.domain.config.EditorConfigKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorBindingsTest {
    @Test
    fun everyKeyHasBinding() {
        assertEquals(emptyList<String>(), EditorBindings.unbound())
    }

    @Test
    fun appliesValuesWithValidation() {
        val b = EditorConfig.newBuilder()
        assertTrue(EditorBindings.write(b, "minimap", "false"))
        assertTrue(EditorBindings.write(b, "lineNumbers", "false"))
        assertTrue(EditorBindings.write(b, "fontSize", "16"))
        assertTrue(EditorBindings.write(b, "engine", "\"xedit\""))
        assertFalse(EditorBindings.write(b, "fontSize", "99"))
        assertFalse(EditorBindings.write(b, "engine", "vim"))
        assertFalse(EditorBindings.write(b, "unknown", "1"))
        val c = b.build()
        assertFalse(c.minimapEnabled)
        assertTrue(c.lineNumbersHidden)
        assertEquals(16, c.fontSize)
        assertEquals("xedit", c.engine)
    }

    @Test
    fun formatOnSaveSetsAllLanguages() {
        val b = EditorConfig.newBuilder()
        EditorBindings.write(b, EditorConfigKeys.FORMAT_ON_SAVE, "true")
        val c = b.build()
        assertTrue(c.formatOnSaveKotlin && c.formatOnSaveJava && c.formatOnSaveXml && c.formatOnSaveJson)
        assertEquals("true", EditorBindings.read(c, EditorConfigKeys.FORMAT_ON_SAVE))
    }

    @Test
    fun zeroReadsAsDefault() {
        assertEquals("14", EditorBindings.read(EditorConfig.getDefaultInstance(), "fontSize"))
        assertEquals("true", EditorBindings.read(EditorConfig.getDefaultInstance(), "codeFolding"))
    }
}
