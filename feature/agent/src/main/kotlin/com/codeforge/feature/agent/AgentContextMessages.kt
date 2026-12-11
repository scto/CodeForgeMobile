/**
 * Modul: :feature:agent
 * @author Thomas Schmid
 */
package com.codeforge.feature.agent

import com.codeforge.libs.agent.AgentAutoContext
import com.codeforge.libs.agent.AgentContextPart
import com.codeforge.libs.agent.AgentContextSection
import com.codeforge.libs.agent.AgentContextSettings
import com.codeforge.libs.agent.AgentContextSources
import com.codeforge.libs.agent.AgentMentions

/** Automatischer Kontext je Nachricht: Vorschau, Zusammenbau der Nachricht und Schalter. */
internal object AgentContextMessages {
    private const val SEPARATOR = "\n\n"

    /** Abschnitte, die bei [settings] mitgeschickt würden (Fehler = keine). */
    suspend fun preview(settings: AgentContextSettings, sources: AgentContextSources): List<AgentContextSectionUi> =
        runCatching { AgentAutoContext.sections(settings, sources) }.getOrDefault(emptyList()).map(::toUi)

    /**
     * Nachricht für das Modell: automatischer Kontext, aufgelöste Erwähnungen, dann [text]. Per `@file:` erwähnte Dateien
     * erscheinen nicht noch einmal als aktive Datei.
     *
     * @return Nachricht und die mitgeschickten Abschnitte
     */
    suspend fun compose(
        settings: AgentContextSettings,
        sources: AgentContextSources,
        text: String,
    ): Pair<String, List<AgentContextSectionUi>> {
        val mentioned = AgentMentions.parse(text)
            .filterIsInstance<AgentMentions.Mention.File>()
            .map { it.path }
            .toSet()
        val sections = runCatching { AgentAutoContext.sections(settings, sources, mentioned) }.getOrDefault(emptyList())
        val expanded = AgentMentions.expand(text, sources.workspace, sources.git, sources.ide, sources.problems)
        val message = listOf(AgentAutoContext.render(sections), expanded).filter { it.isNotBlank() }.joinToString(SEPARATOR)
        return message to sections.map(::toUi)
    }

    /** [settings] mit [part] ein- bzw. ausgeschaltet. */
    fun toggle(settings: AgentContextSettings, part: AgentContextPart, on: Boolean): AgentContextSettings = when (part) {
        AgentContextPart.CURRENT_FILE -> settings.copy(currentFile = on)
        AgentContextPart.OPEN_TABS -> settings.copy(openTabs = on)
        AgentContextPart.RELATED_FILES -> settings.copy(relatedFiles = on)
        AgentContextPart.PROJECT_FILES -> settings.copy(projectFiles = on)
        AgentContextPart.PROBLEMS -> settings.copy(problems = on)
        AgentContextPart.GIT_STATUS -> settings.copy(gitStatus = on)
    }

    private fun toUi(section: AgentContextSection) =
        AgentContextSectionUi(section.part, section.title, section.approxTokens, section.body)
}
