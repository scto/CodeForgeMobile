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
    fun ignoresEmpty() {
        assertNull(WorkbenchThemes.toExtension("p", ThemeContribution("t", "T", false, mapOf("bogus" to 1))))
    }
}
