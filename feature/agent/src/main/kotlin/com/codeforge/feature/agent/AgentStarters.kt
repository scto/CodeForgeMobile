/**
 * Modul: :feature:agent
 * @author Thomas Schmid
 */
package com.codeforge.feature.agent

import com.codeforge.core.domain.ai.AiChatOptions
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.libs.agent.AgentIdeState

/** Texte der Vorschläge im leeren Chat und Anzeige des aktiven Modells. */
internal object AgentStarters {
    private const val MAX_MODEL_CHARS = 40

    /** Nachricht bzw. vorbefüllte Eingabe für [starter]; „Datei überprüfen“ erwähnt die aktive Datei, falls offen. */
    suspend fun message(starter: AgentStarter, ide: AgentIdeState?): String = when (starter) {
        AgentStarter.STRUCTURE -> Res.string(R.string.agent_starter_structure_prompt)
        AgentStarter.REVIEW_FILE -> Res.string(R.string.agent_starter_review_prompt) + activeFileMention(ide)
        AgentStarter.BUILD_FAILED -> Res.string(R.string.agent_starter_build_prompt) + " @problems"
        AgentStarter.FIND_HANDLING -> Res.string(R.string.agent_starter_find_prefill) + " "
    }

    private suspend fun activeFileMention(ide: AgentIdeState?): String =
        runCatching { ide?.editor()?.activePath }.getOrNull()?.let { " @file:$it" }.orEmpty()

    /** „Anbieter · Modell“; lange Modellnamen werden gekürzt. */
    fun modelLabel(options: AiChatOptions): String {
        val model = options.model.substringAfterLast('/').ifBlank { options.provider.defaultModel }
        val short = if (model.length > MAX_MODEL_CHARS) model.take(MAX_MODEL_CHARS - 1) + "…" else model
        return options.provider.displayName + " · " + short
    }
}
