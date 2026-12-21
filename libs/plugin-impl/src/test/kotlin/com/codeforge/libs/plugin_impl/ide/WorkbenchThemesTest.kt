/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.libs.plugin_api.ThemeContribution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkbenchThemesTest {
    @Test
    fun mapsAliasesAndRoles() {
        val theme = ThemeContribution("night", "Night", true, mapOf("brand" to 0xFF6366F1.toInt(), "surface" to 0xFF101010.toInt(), "bogus" to 1))
        val ext = WorkbenchThemes.toExtension("p.x", theme)!!
        assertEquals("ext:p.x/night", ext.key)
        assertEquals(0xFF6366F1L, ext.colors["primary"])
        assertEquals(0xFF101010L, ext.colors["surface"])
        assertEquals(2, ext.colors.size)
    }

    @Test
    fun mapsTypographyAndShapes() {
        val theme = ThemeContribution(
            "ide", "IDE", true, mapOf("brand" to 0xFF3574F0.toInt()),
            typography = com.codeforge.libs.plugin_api.ThemeTypography(fontScale = 0.9f, fontFamily = "monospace"),
            shapes = com.codeforge.libs.plugin_api.ThemeShapes(small = 2, medium = 99),
        )
        val ext = WorkbenchThemes.toExtension("p", theme)!!
        assertEquals(0.9f, ext.typography?.fontScale)
        assertEquals("monospace", ext.typography?.fontFamily)
        assertEquals(2, ext.shapes?.small)
        assertNull(ext.shapes?.medium)
    }

    @Test
    fun ignoresEmpty() {
        assertNull(WorkbenchThemes.toExtension("p", ThemeContribution("t", "T", false, mapOf("bogus" to 1))))
    }
}
