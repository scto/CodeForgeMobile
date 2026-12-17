/**
 * Modul: :libs:lsp-client
 * @author Thomas Schmid
 */
package com.codeforge.libs.lsp_client

import com.codeforge.core.domain.model.LspDiagnostic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LspPullDiagnosticsTest {

    private val full = Json.parseToJsonElement(
        """
            {"kind":"full","resultId":"1","items":[
            {"range":{"start":{"line":5,"character":17},"end":{"line":5,"character":25}},
            "severity":1,"message":"Type mismatch"}]}
        """.trimIndent()
    )

    private fun TestScope.pull(
        requests: MutableList<String>,
        published: MutableList<Pair<String, List<LspDiagnostic>>>,
        answer: JsonElement? = full,
    ) = LspPullDiagnostics(
        scope = this,
        request = { requests += it; answer },
        publish = { path, list -> published += path to list },
        debounceMs = 400,
    )

    @Test
    fun `full report is published`() = runTest {
        val requests = mutableListOf<String>()
        val published = mutableListOf<Pair<String, List<LspDiagnostic>>>()
        pull(requests, published).schedule("/p/Main.kt", immediate = true)
        advanceUntilIdle()
        assertEquals(listOf("/p/Main.kt"), requests)
        assertEquals("Type mismatch", published.single().second.single().message)
        assertEquals(5, published.single().second.single().range.start.line)
    }

    @Test
    fun `typing is debounced`() = runTest {
        val requests = mutableListOf<String>()
        val pull = pull(requests, mutableListOf())
        pull.schedule("/p/A.kt")
        advanceTimeBy(200)
        pull.schedule("/p/A.kt")
        advanceTimeBy(200)
        runCurrent()
        assertTrue(requests.isEmpty())
        advanceUntilIdle()
        assertEquals(1, requests.size)
        assertEquals(0, pull.pending)
    }

    @Test
    fun `unchanged keeps old result`() = runTest {
        val published = mutableListOf<Pair<String, List<LspDiagnostic>>>()
        val unchanged = Json.parseToJsonElement("""{"kind":"unchanged","resultId":"1"}""")
        pull(mutableListOf(), published, unchanged).schedule("/p/A.kt", immediate = true)
        advanceUntilIdle()
        assertTrue(published.isEmpty())
    }

    @Test
    fun `refresh and forget`() = runTest {
        val requests = mutableListOf<String>()
        val pull = pull(requests, mutableListOf())
        pull.refresh(listOf("/p/A.kt", "/p/B.kt"))
        advanceUntilIdle()
        assertEquals(setOf("/p/A.kt", "/p/B.kt"), requests.toSet())
        pull.schedule("/p/C.kt")
        pull.forget("/p/C.kt")
        advanceUntilIdle()
        assertFalse("/p/C.kt" in requests)
    }

    @Test
    fun `empty result is retried`() = runTest {
        val empty = Json.parseToJsonElement("""{"kind":"full","items":[]}""")
        val answers = ArrayDeque(listOf(empty, empty, full))
        val published = mutableListOf<Pair<String, List<LspDiagnostic>>>()
        var calls = 0
        val pull = LspPullDiagnostics(
            scope = this,
            request = { calls++; answers.removeFirstOrNull() ?: full },
            publish = { path, list -> published += path to list },
            emptyRetryDelaysMs = listOf(100, 100, 100),
        )
        pull.schedule("/p/A.kt", immediate = true, retryWhenEmpty = true)
        advanceUntilIdle()
        assertEquals(3, calls)
        assertEquals(listOf(0, 0, 1), published.map { it.second.size })
    }

    @Test
    fun `report parser handles kinds`() {
        assertEquals(1, parseDocumentDiagnosticReport(full)?.size)
        assertEquals(0, parseDocumentDiagnosticReport(Json.parseToJsonElement("""{"kind":"full","items":[]}"""))?.size)
        assertNull(parseDocumentDiagnosticReport(Json.parseToJsonElement("""{"kind":"unchanged"}""")))
        assertNull(parseDocumentDiagnosticReport(null))
    }

    @Test
    fun `capability is detected`() {
        val caps = Json.parseToJsonElement(
            """{"capabilities":{"diagnosticProvider":{"interFileDependencies":true,"workspaceDiagnostics":false}}}"""
        )
        assertTrue(parseServerCapabilities(caps).diagnosticProvider)
        assertFalse(parseServerCapabilities(Json.parseToJsonElement("""{"capabilities":{}}""")).diagnosticProvider)
    }
}
