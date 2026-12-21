package com.codeforge.feature.composepreview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vorschau: Laufzeit-Bausteine, erkannte Symbole und zusammengefasste Kompilierfehler. */
class PreviewRuntimeAndSymbolsTest {
    @Test
    fun missingRuntimeInOrder() {
        assertEquals(listOf("jdk;17", "preview-glibc"), PreviewRuntime.missing(jdkPresent = false, glibcSupported = true, glibcInstalled = false))
        assertTrue(PreviewRuntime.missing(jdkPresent = true, glibcSupported = false, glibcInstalled = false).isEmpty())
    }

    @Test
    fun symbolsIncludeEnums() {
        val text = """
            enum class Variant { A }
            annotation class Marker
            fun interface Listener { fun on() }
            const val LIMIT = 3
            fun <T> List<T>.second(): T = this[1]
            internal data class Box(val x: Int)
        """.trimIndent()
        val symbols = PreviewDependencyResolver.extractTopLevelSymbols(text)
        assertTrue(symbols.containsAll(listOf("Variant", "Marker", "Listener", "LIMIT", "second", "Box")))
    }

    @Test
    fun unresolvedSummarized() {
        val errors = List(20) { "ColorSpec.kt:$it:1 unresolved reference 'Variant'." } +
            listOf("Theme.kt:3:1 unresolved reference 'ThemeConfig'.", "Theme.kt:9:1 type mismatch")
        val lines = KotlincOutputParser.summarize(errors) { "MISSING $it" }
        assertEquals("MISSING Variant (20×), ThemeConfig (1×)", lines.first())
        assertEquals(listOf("Theme.kt:9:1 type mismatch"), lines.drop(1))
    }
}
