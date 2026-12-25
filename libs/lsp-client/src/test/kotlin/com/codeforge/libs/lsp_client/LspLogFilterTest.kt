package com.codeforge.libs.lsp_client

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LspLogFilterTest {

    private val trace = """
        Internal error: java.lang.reflect.InvocationTargetException
        java.lang.RuntimeException: x
        	at a.b.C.d(C.java:1)
        	... 11 more
        Caused by: kotlin.NotImplementedError: not implemented
        	at e.f.G.h(G.kt:2)
    """.trimIndent()

    @Test
    fun shortensStackTraces() {
        assertEquals(
            listOf("Internal error: java.lang.reflect.InvocationTargetException", "Caused by: kotlin.NotImplementedError: not implemented"),
            LspLogFilter.summarize(trace),
        )
    }

    @Test
    fun dropsRepeatsAndNoise() {
        var now = 0L
        val f = LspLogFilter { now }
        assertEquals(2, f.lines("kls", trace).size)
        now = 1_000
        assertTrue(f.lines("kls", trace).isEmpty())
        now = 120_000
        assertEquals(2, f.lines("kls", trace).size)
        assertTrue(f.lines("kls", "URI is excluded, therefore cannot be recovered: file:///x.kt").isEmpty())
        assertTrue(f.lines("kls", "Front-end Internal error: Failed to analyze declaration Build_gradle").isEmpty())
    }
}
