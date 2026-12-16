package com.codeforge.plugin.editorconfig

import com.codeforge.core.domain.extension.ide.IdeTextEdit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorConfigTest {

    @Test
    fun parsesPreambleSectionsAndComments() {
        val file = EditorConfig.parse(
            """
            # Kommentar
            root = TRUE
            [*]
            Indent_Style = Space
            indent_size=2
            ; noch ein Kommentar
            [*.md]
            trim_trailing_whitespace = false
            """.trimIndent()
        )
        assertTrue(file.root)
        assertEquals(listOf("*", "*.md"), file.sections.map { it.pattern })
        assertEquals(mapOf("indent_style" to "space", "indent_size" to "2"), file.sections[0].properties)
    }

    @Test
    fun globPatterns() {
        assertTrue(EditorConfig.matches("*", "a/b/c.kt"))
        assertTrue(EditorConfig.matches("*.kt", "src/Main.kt"))
        assertFalse(EditorConfig.matches("*.kt", "src/Main.kts"))
        assertTrue(EditorConfig.matches("*.{kt,kts}", "build.gradle.kts"))
        assertTrue(EditorConfig.matches("/src/*.kt", "src/A.kt"))
        assertFalse(EditorConfig.matches("/src/*.kt", "lib/src/A.kt"))
        assertTrue(EditorConfig.matches("src/**/*.kt", "src/a/b/A.kt"))
        assertTrue(EditorConfig.matches("src/**/*.kt", "src/A.kt"))
        assertTrue(EditorConfig.matches("file?.txt", "file1.txt"))
        assertTrue(EditorConfig.matches("[Mm]akefile", "Makefile"))
        assertFalse(EditorConfig.matches("[!M]akefile", "Makefile"))
        assertTrue(EditorConfig.matches("v{1..3}.txt", "v2.txt"))
        assertFalse(EditorConfig.matches("v{1..3}.txt", "v4.txt"))
        assertTrue(EditorConfig.matches("{single}.txt", "{single}.txt"))
        assertTrue(EditorConfig.matches("a.b", "x/a.b"))
        assertFalse(EditorConfig.matches("a.b", "x/aXb"))
    }

    @Test
    fun resolveNearestWinsAndRootStops() {
        val outer = EcSource("/p", EditorConfig.parse("[*]\nindent_size = 8\nend_of_line = crlf"))
        val project = EcSource("/p/app", EditorConfig.parse("root = true\n[*]\nindent_size = 4\n[*.yml]\nindent_size = 2"))
        val module = EcSource("/p/app/mod", EditorConfig.parse("[*.kt]\nindent_style = tab\nend_of_line = unset"))
        val kt = EditorConfig.resolve("/p/app/mod/A.kt", listOf(module, project, outer))
        assertEquals("tab", kt["indent_style"])
        assertEquals("4", kt["indent_size"])
        assertNull(kt["end_of_line"]) // äußere Datei liegt über root = true
        assertEquals("2", EditorConfig.resolve("/p/app/ci.yml", listOf(project, outer))["indent_size"])
    }

    @Test
    fun indentSizeTabUsesTabWidth() {
        val src = EcSource("/p", EditorConfig.parse("[*]\nindent_style = tab\nindent_size = tab\ntab_width = 3"))
        val props = EditorConfig.resolve("/p/a.c", listOf(src))
        assertEquals(EcIndent(3, true), EditorConfigFixer.indent(props))
        assertEquals("EC ⇥3", EditorConfigFixer.summary(props))
    }

    @Test
    fun fixerAppliesSaveRules() {
        val props = mapOf("end_of_line" to "lf", "trim_trailing_whitespace" to "true", "insert_final_newline" to "true")
        assertEquals("a\nb\n", EditorConfigFixer.apply("a  \r\nb\t", props))
        assertEquals("a\nb", EditorConfigFixer.apply("a\nb\n\n", mapOf("insert_final_newline" to "false")))
        assertEquals("a\r\nb\r\n", EditorConfigFixer.apply("a\nb\n", mapOf("end_of_line" to "crlf")))
        assertEquals("", EditorConfigFixer.apply("", props))
        assertEquals("x  \n", EditorConfigFixer.apply("x  \n", emptyMap()))
    }

    @Test
    fun minimalEditKeepsCommonParts() {
        assertEquals(IdeTextEdit(1, 3, ""), EditorConfigFixer.minimalEdit("a  \nb", "a\nb"))
        assertEquals(IdeTextEdit(3, 3, "\n"), EditorConfigFixer.minimalEdit("a\nb", "a\nb\n"))
        assertNull(EditorConfigFixer.minimalEdit("same", "same"))
    }
}
