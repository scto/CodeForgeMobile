// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.ai.AiChatMessage
import com.codeforge.core.domain.ai.AiChatOptions
import com.codeforge.core.domain.ai.AiEvent
import com.codeforge.core.domain.ai.AiProvider
import com.codeforge.core.domain.ai.AiProviderType
import com.codeforge.core.domain.ai.AiRole
import com.codeforge.core.domain.repository.AiRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostAiApiTest {
    private val sent = mutableListOf<List<AiChatMessage>>()
    private var count = 0

    private val provider = object : AiProvider {
        override fun streamChat(messages: List<AiChatMessage>, options: AiChatOptions): Flow<AiEvent> {
            sent += messages
            return flowOf(AiEvent.TextDelta("<svg"), AiEvent.TextDelta("/>"), AiEvent.Done)
        }

        override suspend fun testConnection(options: AiChatOptions) = Result.success("ok")

        override suspend fun fetchAvailableModels(options: AiChatOptions) = Result.success(emptyList<String>())
    }

    private fun repo(key: String, limit: Int): AiRepository = java.lang.reflect.Proxy.newProxyInstance(
        AiRepository::class.java.classLoader, arrayOf(AiRepository::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getAiOptions" -> flowOf(AiChatOptions(AiProviderType.ANTHROPIC, "m", apiKey = key))
            "getDailyLimit" -> flowOf(limit)
            "getTodayRequestCount" -> flowOf(count)
            "incrementTodayRequestCount" -> { count++; Unit }
            else -> error("unerwartet: ${method.name}")
        }
    } as AiRepository

    @Test
    fun streamsAndCounts() = runBlocking {
        var checked = 0
        val api = HostAiApi({ provider }, { repo("k", 10) }) { checked++ }
        assertEquals("<svg/>", api.complete("Kreis", system = "Nur SVG"))
        assertEquals(listOf(AiRole.SYSTEM, AiRole.USER), sent.single().map { it.role })
        assertEquals(1, count)
        assertTrue(api.isConfigured())
        assertTrue(checked >= 2)
    }

    @Test
    fun refusesWithoutKeyOrOverLimit() = runBlocking {
        assertFalse(HostAiApi({ provider }, { repo("", 10) }) {}.isConfigured())
        val noKey = runCatching { HostAiApi({ provider }, { repo("", 10) }) {}.complete("x") }
        assertTrue(noKey.exceptionOrNull()?.message.orEmpty().contains("eingerichtet"))
        count = 3
        val limited = runCatching { HostAiApi({ provider }, { repo("k", 3) }) {}.complete("x") }
        assertTrue(limited.exceptionOrNull()?.message.orEmpty().contains("Tageslimit"))
    }
}
