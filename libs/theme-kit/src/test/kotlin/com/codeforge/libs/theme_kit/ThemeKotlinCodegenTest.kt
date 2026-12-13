package com.codeforge.libs.theme_kit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeKotlinCodegenTest {

    private val spec = ThemeSpec.CODEFORGE.copy(
        typography = TypographySpec(headingFont = FontChoice.SERIF, scale = 1.1f, headingWeight = 600),
        shapes = ShapeSpec(medium = 20, style = CornerStyle.CUT),
        customColors = listOf(CustomColorSpec("success", "#14AE5C")),
        gradients = listOf(GradientSpec("brand", listOf("primary", "success", "#FF0000"), GradientType.LINEAR, 45)),
        codegen = CodegenOptions(themeName = "ForgeTheme", extensionName = "Forge"),
    )

    @Test
    fun fullFile() {
        val code = ThemeKotlinCodegen.themeFile("com.example.ui.theme", spec)
        assertTrue(code.contains("package com.example.ui.theme"))
        assertTrue(code.contains("fun ForgeTheme("))
        assertTrue(code.contains("private val HeadingFont: FontFamily = FontFamily.Serif"))
        assertTrue(code.contains("private const val TYPE_SCALE = 1.1f"))
        assertTrue(code.contains("headlineLarge = BaseTypography.headlineLarge.styled(HeadingFont, FontWeight.W600)"))
        assertTrue(code.contains("medium = CutCornerShape(20.dp)"))
        assertTrue(code.contains("import androidx.compose.foundation.shape.CutCornerShape"))
        assertTrue(code.contains("val onSuccessContainer: Color"))
        assertTrue(code.contains("brand = angledGradient(listOf(scheme.primary, extended.success, Color(0xFFFF0000)), 45f)"))
        assertTrue(code.contains("object Forge {"))
        assertTrue(code.contains("val MaterialTheme.gradients: AppGradients"))
        assertTrue(code.contains("LocalAppGradients provides gradientsFor(colorScheme, extended)"))
        assertEquals(code.lines().count { it.startsWith("import ") }, code.lines().filter { it.startsWith("import ") }.distinct().size)
    }

    @Test
    fun minimalFileWithoutExtensions() {
        val code = ThemeKotlinCodegen.themeFile("a.b", ThemeSpec.CODEFORGE.copy(gradients = emptyList(), codegen = CodegenOptions(typography = false, shapes = false)))
        assertFalse(code.contains("CompositionLocalProvider"))
        assertFalse(code.contains("Typography("))
        assertTrue(code.contains("MaterialTheme(colorScheme = colorScheme, content = content)"))
    }

    @Test
    fun designHelpers() {
        val roles = ThemeEngine.roles(spec, isDark = false)
        assertNotNull(ThemeDesign.resolve("onSuccessContainer", roles, spec))
        assertEquals(roles[ColorRole.entries.first { it.key == "primary" }], ThemeDesign.resolve("primary", roles, spec))
        assertTrue(ThemeDesign.isIdentifier("brandAccent"))
        assertFalse(ThemeDesign.isIdentifier("Brand-1"))
        val (s, e) = ThemeDesign.linearPoints(0)
        assertEquals(0f, s.first, 0.001f)
        assertEquals(1f, e.first, 0.001f)
        assertEquals(spec, ThemeExport.parseJson(ThemeExport.json(spec)))
        assertEquals(ThemeSpec.CODEFORGE, ThemeExport.parseJson(ThemeExport.json(ThemeSpec.CODEFORGE)))
    }
}
