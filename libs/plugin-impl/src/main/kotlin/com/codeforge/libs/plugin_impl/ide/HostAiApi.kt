// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.ai.AiChatMessage
import com.codeforge.core.domain.ai.AiChatOptions
import com.codeforge.core.domain.ai.AiEvent
import com.codeforge.core.domain.ai.AiProvider
import com.codeforge.core.domain.ai.AiProviderType
import com.codeforge.core.domain.ai.AiRole
import com.codeforge.core.domain.repository.AiRepository
import com.codeforge.libs.plugin_api.IdeAiApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.fold

/**
 * API 11: KI der App für Plugins. Nutzt den eingestellten Anbieter (Optionen aus [AiRepository]), prüft das Tageslimit
 * und zählt jede Anfrage. [check] prüft die Berechtigung `ai` vor jedem Aufruf.
 */
internal class HostAiApi(
    private val provider: () -> AiProvider?,
    private val repository: () -> AiRepository?,
    private val check: () -> Unit,
) : IdeAiApi {

    override suspend fun isConfigured(): Boolean {
        check()
        val options = repository()?.getAiOptions()?.first() ?: return false
        return provider() != null && configured(options)
    }

    override fun stream(prompt: String, system: String?): Flow<String> = flow {
        check()
        require(prompt.isNotBlank()) { "Leerer Auftrag" }
        val ai = provider() ?: error("Kein KI-Anbieter verfügbar")
        val repo = repository() ?: error("KI-Einstellungen nicht verfügbar")
        val options = repo.getAiOptions().first()
        if (!configured(options)) error("Kein KI-Anbieter eingerichtet (Einstellungen → KI)")
        val limit = repo.getDailyLimit().first()
        if (limit > 0 && repo.getTodayRequestCount().first() >= limit) error("Tageslimit für KI-Anfragen erreicht ($limit)")
        repo.incrementTodayRequestCount()
        val messages = buildList {
            if (!system.isNullOrBlank()) add(AiChatMessage(id = "system", role = AiRole.SYSTEM, content = system.take(MAX_SYSTEM)))
            add(AiChatMessage(id = "user", role = AiRole.USER, content = prompt.take(MAX_PROMPT)))
        }
        ai.streamChat(messages, options).collect { event ->
            when (event) {
                is AiEvent.TextDelta -> emit(event.text)
                is AiEvent.Error -> throw IllegalStateException(event.message, event.cause)
                else -> Unit
            }
        }
    }

    override suspend fun complete(prompt: String, system: String?): String =
        stream(prompt, system).fold(StringBuilder()) { acc, part -> acc.append(part) }.toString()

    private fun configured(options: AiChatOptions): Boolean =
        options.allKeys.isNotEmpty() || (options.provider.openAiCompatible && !options.baseUrl.isNullOrBlank()) ||
            options.provider.name in KEYLESS

    private companion object {
        const val MAX_PROMPT = 200_000
        const val MAX_SYSTEM = 20_000
        // Lokale Anbieter ohne Schlüssel (z. B. Ollama), falls vorhanden.
        val KEYLESS = AiProviderType.entries.map { it.name }.filter { it.contains("OLLAMA") || it.contains("LOCAL") }.toSet()
    }
}
