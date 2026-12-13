package com.codeforge.libs.theme_kit

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeInsightsTest {

    private val base = ThemeSpec(seed = "#D9653B")

    @Test
    fun everyCombinationWorks() {
        for (style in ThemeStyle.entries) for (version in ThemeSpecVersion.entries) for (c in ThemeContrast.entries) {
            val spec = base.copy(style = style, specVersion = version, contrast = c)
            assertEquals(ColorRole.entries.size, ThemeEngine.roles(spec, isDark = true).values.size)
        }
    }

    @Test
    fun specAndReducedDiffer() {
        val v21 = ThemeEngine.roles(base, isDark = false)
        val v25 = ThemeEngine.roles(base.copy(specVersion = ThemeSpecVersion.SPEC_2025), isDark = false)
        assertNotEquals(v21.values, v25.values)
        val std = ThemeInsights.headlineContrast(v21).ratio
        val reduced = ThemeInsights.headlineContrast(ThemeEngine.roles(base.copy(contrast = ThemeContrast.REDUCED), false)).ratio
        assertTrue("reduziert < standard: $reduced / $std", reduced < std)
    }

    @Test
    fun hctPalettesPairsAndShuffle() {
        val hct = ThemeInsights.hct("#D9653B")!!
        assertTrue(hct.hue in 30..45 && hct.tone in 50..62)
        val palettes = ThemeInsights.palettes(base)
        assertEquals(6, palettes.size)
        assertEquals(ThemeInsights.TONES.size, palettes.first().tones.size)
        assertTrue(ThemeInsights.contrastPairs(ThemeEngine.roles(base, false)).all { it.ratio >= 1.0 })
        val seeds = (1..20).map { ThemeInsights.randomSeed(Random(it)) }.toSet()
        assertTrue(seeds.size > 15 && seeds.all { ColorHex.parse(it) != null })
        assertTrue(ThemeInsights.primaryIsCalmer(base, ThemeEngine.roles(base, false)))
    }
}
