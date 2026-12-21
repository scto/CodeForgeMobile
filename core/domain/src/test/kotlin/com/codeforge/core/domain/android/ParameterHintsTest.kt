package com.codeforge.core.domain.android

import com.codeforge.core.domain.model.LspPosition
import org.junit.Assert.assertEquals
import org.junit.Test

/** Parameternamen als Inlay-Hinweise (Aufrufe finden, Namen zuordnen). */
class ParameterHintsTest {
    private val source = """
        fun show(text: String) = Unit
        // ignore(this, call)
        val a = Text(stringRes(R.string.title), modifier = Modifier, 3)
        val b = paint("a(b", 42, color)
    """.trimIndent()

    @Test
    fun findsCallsButNotDeclarations() {
        val callees = ParameterHints.calls(source).map { it.callee }
        assertEquals(listOf("Text", "stringRes", "paint"), callees)
    }

    @Test
    fun namedArgumentStopsMapping() {
        val text = ParameterHints.calls(source).first { it.callee == "Text" }
        assertEquals("stringRes(R.string.title)", text.args[0]?.second)
        assertEquals(null, text.args[1])
    }

    @Test
    fun hintsSkipPlainNames() {
        val paint = ParameterHints.calls(source).first { it.callee == "paint" }
        val pos = ParameterHints.positions(source)
        val hints = ParameterHints.hints(paint, listOf("label: String", "size: Int", "color: Int"), pos)
        assertEquals(listOf("label:", "size:"), hints.map { it.label })
        assertEquals(LspPosition(3, 14), hints.first().position)
    }

    @Test
    fun javaAndVarargLabels() {
        assertEquals("count", ParameterHints.parameterName("int count"))
        assertEquals("items", ParameterHints.parameterName("vararg items: String"))
        assertEquals("args", ParameterHints.parameterName("String... args"))
    }
}
