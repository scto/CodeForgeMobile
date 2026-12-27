package com.codeforge.plugin.errorlens

import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.PluginDiagnostic
import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorLensTest {

    private val text = "val a = 1\nval b = c\nfun f() {}\n"

    private fun diag(msg: String, severity: Int, offset: Int, source: String? = null) =
        PluginDiagnostic(message = msg, severity = severity, startOffset = offset, endOffset = offset + 1, source = source)

    @Test
    fun picksMostSevereAndCountsRest() {
        val result = ErrorLens.annotations(
            text,
            listOf(diag("Unused", 2, 12), diag("Unresolved reference: c", 1, 18, "kotlin"), diag("Style", 4, 15)),
            ErrorLensSettings(minSeverity = ErrorLensSettings.HINT)
        )
        assertEquals(listOf(LineAnnotation(1, "kotlin: Unresolved reference: c  (+2)", LineAnnotation.KIND_ERROR)), result)
    }

    @Test
    fun filtersBySeverity() {
        val result = ErrorLens.annotations(text, listOf(diag("hint", 4, 0), diag("warn", 2, 22)), ErrorLensSettings())
        assertEquals(listOf(LineAnnotation(2, "warn", LineAnnotation.KIND_WARNING)), result)
    }

    @Test
    fun shortensFirstLine() {
        val long = "x".repeat(50) + "\nsecond line"
        val result = ErrorLens.annotations(text, listOf(diag(long, 1, 0)), ErrorLensSettings(maxLength = 20, showSource = false))
        assertEquals("x".repeat(19) + "…", result.single().text)
    }

    @Test
    fun lineOfOffsets() {
        val starts = ErrorLens.lineStarts(text)
        assertEquals(0, ErrorLens.lineOf(starts, 0))
        assertEquals(0, ErrorLens.lineOf(starts, 9))
        assertEquals(1, ErrorLens.lineOf(starts, 10))
        assertEquals(3, ErrorLens.lineOf(starts, text.length))
    }

    @Test
    fun followsActiveLine() {
        val diags = listOf(diag("a", 1, 0), diag("b", 1, 12))
        val result = ErrorLens.annotations(text, diags, ErrorLensSettings(followCursor = ErrorLensSettings.FOLLOW_ACTIVE_LINE), cursor = 14)
        assertEquals(listOf(LineAnnotation(1, "b", LineAnnotation.KIND_ERROR)), result)
    }

    @Test
    fun closestProblemOnly() {
        val diags = listOf(diag("a", 2, 0), diag("b", 2, 22))
        val result = ErrorLens.annotations(text, diags, ErrorLensSettings(followCursor = ErrorLensSettings.FOLLOW_CLOSEST), cursor = 20)
        assertEquals(listOf(LineAnnotation(2, "b", LineAnnotation.KIND_WARNING)), result)
    }

    @Test
    fun excludesBySourceAndPattern() {
        val diags = listOf(diag("Typo: foo", 2, 0, "typos"), diag("unused variable", 2, 12, "kotlin"), diag("real", 1, 22))
        val settings = ErrorLensSettings(excludeSources = setOf("typos"), excludeMessages = ErrorLensSettings.patternsOf("^Unused"))
        assertEquals(listOf(LineAnnotation(2, "real", LineAnnotation.KIND_ERROR)), ErrorLens.annotations(text, diags, settings))
    }

    @Test
    fun appliesTemplate() {
        val d = PluginDiagnostic(message = "Bad", severity = 1, startOffset = 0, endOffset = 1, code = "E1", source = "k")
        val result = ErrorLens.annotations(text, listOf(d), ErrorLensSettings(messageTemplate = "\$severity \$code: \$message (\$source)"))
        assertEquals("Fehler E1: Bad (k)", result.single().text)
    }

    @Test
    fun decoratesWholeLine() {
        val result = ErrorLens.decorations(text, listOf(diag("x", 1, 12)), ErrorLensSettings())
        assertEquals(1, result.size)
        assertEquals(10, result.single().start)
        assertEquals(19, result.single().end)
    }

    @Test
    fun noDecorationWhenDisabled() {
        val settings = ErrorLensSettings(background = ErrorLensSettings.BACKGROUND_NONE)
        assertEquals(emptyList<Any>(), ErrorLens.decorations(text, listOf(diag("x", 1, 12)), settings))
    }
}
