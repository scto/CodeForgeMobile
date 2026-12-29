package com.codeforge.core.domain.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputHighlighterTest {

    private fun tone(line: String) = OutputHighlighter.highlight(line).base

    @Test
    fun lineTones() {
        assertEquals(OutputTone.TASK, tone("> Task :app:compileDebugKotlin"))
        assertEquals(OutputTone.ERROR, tone("e: file:///a/B.kt:3:1 Unresolved reference"))
        assertEquals(OutputTone.ERROR, tone("FAILURE: Build failed with an exception."))
        assertEquals(OutputTone.ERROR, tone("BUILD FAILED in 34s"))
        assertEquals(OutputTone.ERROR, tone("npm ERR! code ENOENT"))
        assertEquals(OutputTone.WARNING, tone("w: ⚠️ The host platform is not supported by Kotlin/Native"))
        assertEquals(OutputTone.WARNING, tone("warning: unused variable"))
        assertEquals(OutputTone.SUCCESS, tone("BUILD SUCCESSFUL in 12s"))
        assertEquals(OutputTone.HEADER, tone("> Configure project :shared"))
        assertEquals(OutputTone.COMMAND, tone("$ ./gradlew assembleDebug"))
        assertEquals(OutputTone.STEP, tone("Setting up nodejs (24.1.0) ..."))
        assertEquals(OutputTone.MUTED, tone("Get:1 https://example.org stable InRelease"))
        assertEquals(OutputTone.NORMAL, tone("Tests: 5 passed, 0 failed"))
        assertEquals(OutputTone.NORMAL, tone("The Kotlin/Native compiler does not support your host"))
    }

    @Test
    fun taskPathAndOutcome() {
        val h = OutputHighlighter.highlight("> Task :app:compileDebugKotlin UP-TO-DATE")
        val path = h.spans.first { it.tone == OutputTone.TASK }
        assertEquals(":app:compileDebugKotlin", h.text.substring(path.start, path.end))
        val outcome = h.spans.first { it.tone == OutputTone.MUTED }
        assertEquals("UP-TO-DATE", h.text.substring(outcome.start, outcome.end))
        val failed = OutputHighlighter.highlight("> Task :app:kspDebugKotlin FAILED")
        assertTrue(failed.spans.any { it.tone == OutputTone.ERROR && failed.text.substring(it.start, it.end) == "FAILED" })
    }

    @Test
    fun ansiIsStrippedAndColored() {
        val h = OutputHighlighter.highlight("\u001B[31mnpm\u001B[39m \u001B[1mERR!\u001B[22m boom\u001B[0m")
        assertEquals("npm ERR! boom", h.text)
        assertTrue(h.spans.any { it.tone == OutputTone.ERROR && h.text.substring(it.start, it.end) == "npm" })
        assertTrue(h.spans.any { it.bold && h.text.substring(it.start, it.end) == "ERR!" })
        assertEquals("plain", OutputHighlighter.highlight("\u001B[2Kplain").text)
    }

    @Test
    fun tokens() {
        val h = OutputHighlighter.highlight("Lade 42 % von https://example.org/x.zip")
        val texts = h.spans.map { h.text.substring(it.start, it.end) to it.tone }
        assertTrue(texts.contains("42 %" to OutputTone.ACCENT))
        assertTrue(texts.contains("https://example.org/x.zip" to OutputTone.LINK))
    }

    @Test
    fun levelWins() {
        assertEquals(OutputTone.ERROR, OutputHighlighter.highlight("alles gut", OutputLevel.ERROR).base)
    }
}
