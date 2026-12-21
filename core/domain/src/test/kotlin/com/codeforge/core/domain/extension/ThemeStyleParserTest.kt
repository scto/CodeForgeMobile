package com.codeforge.core.domain.extension

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemeStyleParserTest {
    @Test
    fun parsesThemeFileWithStyle() {
        val json = """
            {"colors": {"primary": "#3574F0"},
            "typography": {"fontScale": 1.1, "fontFamily": "Serif", "headingWeight": 700},
            "shapes": {"extraSmall": 2, "small": 4, "medium": 6, "large": 99}}
        """.trimIndent()
        val file = ColorThemeFileParser.parse(json).getOrThrow()
        assertEquals(ExtensionTypography(1.1f, "serif", 700), file.typography)
        assertEquals(ExtensionShapes(2, 4, 6, null, null), file.shapes)
    }

    @Test
    fun invalidValuesDropOut() {
        assertNull(ThemeStyleParser.typography(3f, "comic", 50))
        assertNull(ThemeStyleParser.shapes(-1, 40, null, null, null))
        val file = ColorThemeFileParser.parse("""{"colors": {"primary": "#000"}}""").getOrThrow()
        assertNull(file.typography)
        assertNull(file.shapes)
    }
}
