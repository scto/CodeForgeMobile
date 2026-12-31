package com.codeforge.plugin.errorlens

import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.PluginDiagnostic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorLensActionsTest {

    private val text = "val a = 1\n    val b = c\nfun f() {}\n"

    private fun diag(msg: String, severity: Int, offset: Int, source: String? = null, code: String? = null) =
        PluginDiagnostic(message = msg, severity = severity, startOffset = offset, endOffset = offset + 1, code = code, source = source)

    @Test
    fun navigationWrapsAround() {
        val list = listOf(diag("a", 1, 4), diag("b", 2, 20), diag("c", 2, 28))
        assertEquals(20, ErrorLensActions.next(list, 4)?.startOffset)
        assertEquals(4, ErrorLensActions.next(list, 30)?.startOffset)
        assertEquals(28, ErrorLensActions.previous(list, 2)?.startOffset)
        assertNull(ErrorLensActions.next(emptyList(), 0))
    }

    @Test
    fun statusText() {
        val list = listOf(diag("Unresolved reference: c", 1, 22), diag("Unused", 2, 4))
        assertEquals("⛔ 1 ⚠ 1 · Unused", ErrorLensActions.statusText(text, list, 5, ErrorLensActions.STATUS_CLOSEST, 100))
        assertEquals("⛔ 1 ⚠ 1", ErrorLensActions.statusText(text, list, 5, ErrorLensActions.STATUS_COUNTS, 100))
        assertEquals("⛔ 1 ⚠ 1 · Unresolved reference: c", ErrorLensActions.statusText(text, list, 15, ErrorLensActions.STATUS_ACTIVE_LINE, 100))
        assertNull(ErrorLensActions.statusText(text, list, 5, ErrorLensActions.STATUS_OFF, 100))
        assertNull(ErrorLensActions.statusText(text, emptyList(), 5, ErrorLensActions.STATUS_CLOSEST, 100))
    }

    @Test
    fun ignoreCommentsPerSource() {
        assertEquals(IdeTextEdit(10, 10, "    @Suppress(\"UNRESOLVED_REFERENCE\")\n"),
            ErrorLensActions.ignoreEdit(text, diag("x", 1, 22, "kotlin", "UNRESOLVED_REFERENCE")))
        assertEquals(IdeTextEdit(23, 23, "  # noqa: E501"), ErrorLensActions.ignoreEdit(text, diag("x", 2, 14, "Ruff", "E501")))
        assertEquals(IdeTextEdit(0, 0, "// eslint-disable-next-line no-undef\n"), ErrorLensActions.ignoreEdit(text, diag("x", 1, 2, "eslint", "no-undef")))
        assertNull(ErrorLensActions.ignoreEdit(text, diag("x", 1, 2, "eslint", null)))
        assertNull(ErrorLensActions.ignoreEdit(text, diag("x", 1, 2, "unbekannt", "X")))
    }

    @Test
    fun followModesLevelsAndFiles() {
        val list = listOf(diag("l0", 2, 1), diag("l1", 2, 15), diag("l2", 2, 26))
        val except = ErrorLensSettings(followCursor = ErrorLensSettings.FOLLOW_EXCEPT_ACTIVE)
        assertEquals(listOf("l0", "l2"), ErrorLens.visible(text, list, except, cursor = 14).map { it.message })
        val near = ErrorLensSettings(followCursor = ErrorLensSettings.FOLLOW_NEARBY, followCursorMore = 1)
        assertEquals(listOf("l0", "l1"), ErrorLens.visible(text, list, near, cursor = 0).map { it.message })
        val off = ErrorLensSettings(disabledLevels = ErrorLensSettings.levelsOf("warning"))
        assertTrue(ErrorLens.visible(text, list, off, 0).isEmpty())
        assertTrue(ErrorLens.visible(text, list, ErrorLensSettings(enabled = false), 0).isEmpty())
        val globs = ErrorLensSettings(excludeFiles = ErrorLensSettings.globsOf("*.min.js, **/build/**"))
        assertTrue(ErrorLens.excluded("/p/web/app.min.js", globs))
        assertTrue(ErrorLens.excluded("/p/app/build/gen/A.kt", globs))
        assertFalse(ErrorLens.excluded("/p/app/src/A.kt", globs))
        assertEquals(setOf(1, 4), ErrorLensSettings.levelsOf("error, hint, bogus"))
    }

    @Test
    fun multilineMessages() {
        val d = PluginDiagnostic("Typ passt nicht\nerwartet: Int\ngefunden: String", 1, 0, 1)
        val joined = ErrorLens.annotations(text, listOf(d), ErrorLensSettings(replaceLinebreaks = true)).single().text
        assertEquals("Typ passt nicht ⏎ erwartet: Int ⏎ gefunden: String", joined)
        assertTrue(ErrorLens.annotations(text, listOf(d), ErrorLensSettings(messageEnabled = false)).isEmpty())
    }
}
