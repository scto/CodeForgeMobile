// Modul: :libs:theme-kit
package com.codeforge.libs.theme_kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MaterialKolorExtrasTest {
    @Test
    fun amoledMakesSurfacesBlack() {
        val spec = ThemeSpec(seed = "#3F51B5", amoled = true)
        val dark = ThemeEngine.roles(spec, isDark = true)
        assertEquals(0xFF000000.toInt(), dark[ColorRole.BACKGROUND])
        assertEquals(0xFF000000.toInt(), dark[ColorRole.SURFACE])
        val normal = ThemeEngine.roles(spec.copy(amoled = false), isDark = true)
        assertTrue(dark[ColorRole.SURFACE_CONTAINER] != normal[ColorRole.SURFACE_CONTAINER])
        // Hell bleibt unverändert.
        assertEquals(ThemeEngine.roles(spec.copy(amoled = false), false).values, ThemeEngine.roles(spec, false).values)
    }

    @Test
    fun neutralVariantOverride() {
        val base = ThemeSpec(seed = "#3F51B5")
        val pinned = base.copy(neutralVariant = "#FF0000")
        assertNotEquals(ThemeEngine.roles(base, false)[ColorRole.OUTLINE], ThemeEngine.roles(pinned, false)[ColorRole.OUTLINE])
        assertEquals(ThemeEngine.roles(base, false)[ColorRole.SURFACE], ThemeEngine.roles(pinned, false)[ColorRole.SURFACE])
    }

    @Test
    fun materialKolorCode() {
        val code = ThemeExport.materialKolor(
            ThemeSpec(seed = "#6366F1", style = ThemeStyle.VIBRANT, tertiary = "#06B6D4", amoled = true, specVersion = ThemeSpecVersion.SPEC_2025),
            "com.example.ui.theme",
        )
        assertTrue(code.startsWith("package com.example.ui.theme"))
        assertTrue(code.contains("val SeedColor = Color(0xFF6366F1)"))
        assertTrue(code.contains("style = PaletteStyle.Vibrant,"))
        assertTrue(code.contains("tertiary = Color(0xFF06B6D4),"))
        assertTrue(code.contains("isAmoled = true,"))
        assertTrue(code.contains("ColorSpec.SpecVersion.SPEC_2025"))
        assertTrue(code.contains(MaterialKolorCodegen.DEPENDENCY))
        assertEquals("FruitSalad", MaterialKolorCodegen.styleName(ThemeStyle.FRUIT_SALAD))
    }

    @Test
    fun specRoundTripsWithNewFields() {
        val spec = ThemeSpec(neutralVariant = "#123456", amoled = true)
        assertEquals(spec, ThemeExport.parseJson(ThemeExport.json(spec)))
    }
}
