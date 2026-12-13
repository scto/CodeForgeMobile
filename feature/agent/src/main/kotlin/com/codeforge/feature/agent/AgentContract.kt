/**
 * Modul: :feature:agent
 * @author Thomas Schmid
 *
 * Zustand, Aktionen und Einmal-Effekte des KI-Agenten.
 */
package com.codeforge.feature.agent

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.agent.AgentAttachment
import com.codeforge.libs.agent.AgentContextPart
import com.codeforge.libs.agent.AgentContextSettings
import com.codeforge.libs.agent.PermissionMode
import com.codeforge.libs.agent.ToolRule
import com.codeforge.libs.mcp.McpStatus

/** Fortschritt eines Werkzeugaufrufs in der Chat-Liste. */
enum class ToolCallStatus { RUNNING, OK, ERROR, DENIED }

/** Eintrag der Chat-Liste; [id] ist je Sitzung eindeutig (stabile Keys in der `LazyColumn`). */
@Immutable
sealed interface AgentChatItem {
    /** Eindeutige ID. */
    val id: Long

    /** Nachricht des Nutzers. */
    data class User(override val id: Long, val text: String) : AgentChatItem

    /** Antwort des Agenten (wächst während des Streams). */
    data class Assistant(override val id: Long, val text: String) : AgentChatItem

    /** Werkzeugaufruf mit lesbarer Kurzfassung [summary] und gekürztem Ergebnis [detail]. */
    data class ToolCall(
        override val id: Long,
        val callId: String,
        val summary: String,
        val status: ToolCallStatus,
        val detail: String = "",
    ) : AgentChatItem

    /** Hinweis oder Fehler. */
    data class Notice(override val id: Long, val text: String, val isError: Boolean) : AgentChatItem

    /** Zusammenfassung der Dateiänderungen eines Zuges; [reverted] = bereits rückgängig gemacht. */
    data class Changes(
        override val id: Long,
        val turnId: Long,
        val files: List<ChangedFile>,
        val reverted: Boolean = false,
    ) : AgentChatItem {
        /** Pfade der geänderten Dateien. */
        val paths: List<String> get() = files.map { it.path }
    }
}

/** Geänderte Datei eines Zuges mit Unified-[diff] (leer bei Binär-/Riesendateien). */
@Immutable
data class ChangedFile(val path: String, val diff: String)

/** Offene Freigabeanfrage für einen schreibenden/ausführenden Werkzeugaufruf. */
@Immutable
data class PendingApproval(val toolName: String, val summary: String, val preview: String? = null)

/** Eintrag der Aufgabenliste des Agenten. */
@Immutable
data class AgentTodo(val content: String, val status: String)

/** Ein MCP-Server in der Verbindungsliste; [fromProject] = stammt aus der `.mcp.json` des Projekts. */
@Immutable
data class McpServerUi(
    val name: String,
    val target: String,
    val status: McpStatus,
    val toolCount: Int,
    val message: String?,
    val fromProject: Boolean,
    /** Anmeldung über den Browser möglich bzw. nötig. */
    val needsAuth: Boolean = false,
    /** Eine Anmeldung ist gespeichert. */
    val signedIn: Boolean = false,
)

/** Offene Rückfrage des Agenten (`ask_user`). */
@Immutable
data class PendingQuestion(val question: String, val options: List<String>)

/** Eigener MCP-Server für externe Agenten; [url] und [token] für deren Konfiguration. */
@Immutable
data class McpHostUi(
    val enabled: Boolean = false,
    val running: Boolean = false,
    val url: String = "",
    val token: String = "",
    val error: String? = null,
)

/** UI-Zustand des Agenten-Panels. */
@Immutable
data class AgentUiState(
    val items: List<AgentChatItem> = emptyList(),
    val input: String = "",
    val mode: PermissionMode = PermissionMode.ASK_EACH,
    val running: Boolean = false,
    val pendingApproval: PendingApproval? = null,
    val todos: List<AgentTodo> = emptyList(),
    val rootPath: String = "",
    val mcpServers: List<McpServerUi> = emptyList(),
    val showConnections: Boolean = false,
    val attachments: List<AgentAttachment> = emptyList(),
    /** Kurzbeschreibung gefundener, noch nicht freigegebener Projektregeln/Skills; `null` = nichts offen. */
    val untrustedContext: String? = null,
    /** Offene Rückfrage des Agenten. */
    val pendingQuestion: PendingQuestion? = null,
    /** Eigener MCP-Server. */
    val mcpHost: McpHostUi = McpHostUi(),
    /** Hinweis, wenn der Agent wegen des Anfragelimits wartet (Sekunden); `null` = wartet nicht. */
    val pacingSeconds: Int? = null,
    /** Einrichtung der API-Schlüssel; `null` = Chat anzeigen. */
    val keySetup: AgentKeySetupState? = null,
    /** Werkzeugliste mit Regeln anzeigen. */
    val showTools: Boolean = false,
    /** Alle Werkzeuge der aktuellen Sitzung (für die Werkzeugliste). */
    val tools: List<AgentToolUi> = emptyList(),
    /** Feste Regeln je Werkzeug; fehlender Eintrag = Modus entscheidet. */
    val toolRules: Map<String, ToolRule> = emptyMap(),
    /** Vorschläge für die angefangene Erwähnung (`@file:` …) am Ende der Eingabe. */
    val mentionSuggestions: List<String> = emptyList(),
    /** Gewählter Reiter. */
    val tab: AgentTab = AgentTab.CHAT,
    /** Was jeder Nachricht automatisch mitgegeben wird. */
    val contextSettings: AgentContextSettings = AgentContextSettings(),
    /** Vorschau bzw. zuletzt mitgeschickter automatischer Kontext. */
    val contextPreview: List<AgentContextSectionUi> = emptyList(),
    /** Die Vorschau wird gerade gebaut. */
    val contextLoading: Boolean = false,
    /** Aktiver Anbieter und Modell, z. B. „OpenRouter · free“; leer, solange unbekannt. */
    val modelLabel: String = "",
    /** Skills-Ansicht (null = geschlossen). */
    val skills: AgentSkillsState? = null,
) {
    /** Werkzeugaufrufe in zeitlicher Reihenfolge (Reiter „Aktivität“). */
    val activity: List<AgentChatItem.ToolCall> get() = items.filterIsInstance<AgentChatItem.ToolCall>()

    /** Änderungen aller Züge, neueste zuerst (Reiter „Änderungen“). */
    val changes: List<AgentChatItem.Changes> get() = items.filterIsInstance<AgentChatItem.Changes>().asReversed()
}

/** Vorschläge im leeren Chat; [send] = sofort senden, sonst nur die Eingabe vorbefüllen. */
enum class AgentStarter(val send: Boolean) { STRUCTURE(true), REVIEW_FILE(true), BUILD_FAILED(true), FIND_HANDLING(false) }

/** Reiter des Agenten-Panels. */
enum class AgentTab { CHAT, ACTIVITY, PLAN, CHANGES, CONTEXT }

/** Abschnitt des automatischen Kontexts in der Vorschau. */
@Immutable
data class AgentContextSectionUi(val part: AgentContextPart, val title: String, val approxTokens: Int, val body: String)

/** Werkzeug in der Werkzeugliste; [changes] = schreibend oder ausführend. */
@Immutable
data class AgentToolUi(val name: String, val description: String, val changes: Boolean)

/** Aktionen des Nutzers. */
sealed interface AgentUiEvent {
    /** Panel für das Projekt [rootPath] öffnen (wechselt der Pfad, beginnt ein neuer Chat). */
    data class Initialize(val rootPath: String) : AgentUiEvent

    /** Eingabetext geändert. */
    data class InputChanged(val value: String) : AgentUiEvent

    /** Eingabe senden. */
    data object Send : AgentUiEvent

    /** Lauf abbrechen. */
    data object Stop : AgentUiEvent

    /** Berechtigungsmodus wechseln. */
    data class ModeChanged(val mode: PermissionMode) : AgentUiEvent

    /** Freigabe erteilen ([allow] = true) oder ablehnen; [always] = Werkzeug künftig ohne Rückfrage erlauben. */
    data class Decide(val allow: Boolean, val always: Boolean = false) : AgentUiEvent

    /** Werkzeugliste öffnen/schließen. */
    data class ShowTools(val show: Boolean) : AgentUiEvent

    /** Regel für das Werkzeug [name] setzen; `null` = Modus entscheidet. */
    data class SetToolRule(val name: String, val rule: ToolRule?) : AgentUiEvent

    /** Erwähnung aus den Vorschlägen übernehmen (ersetzt das angefangene Wort). */
    data class PickMention(val mention: String) : AgentUiEvent

    /** Vorschlag aus dem leeren Chat übernehmen. */
    data class UseStarter(val starter: AgentStarter) : AgentUiEvent

    /** Reiter wechseln. */
    data class SelectTab(val tab: AgentTab) : AgentUiEvent

    /** Teil des automatischen Kontexts ein- oder ausschalten. */
    data class SetContextPart(val part: AgentContextPart, val enabled: Boolean) : AgentUiEvent

    /** Vorschau des automatischen Kontexts neu bauen. */
    data object RefreshContextPreview : AgentUiEvent

    /** Datei im Editor öffnen ([path] relativ zum Projekt). */
    data class OpenFile(val path: String) : AgentUiEvent

    /** Änderungen des Zuges [turnId] rückgängig machen. */
    data class Revert(val turnId: Long) : AgentUiEvent

    /** Neuen Chat beginnen (Verlauf verwerfen). */
    data object NewChat : AgentUiEvent

    /** Verbindungsliste (MCP) ein- oder ausblenden. */
    data class ShowConnections(val show: Boolean) : AgentUiEvent

    /**
     * MCP-Server hinzufügen: [target] ist eine URL (`https://…`, HTTP) oder eine Befehlszeile (stdio, durch Leerzeichen getrennt);
     * [token] wird bei URLs als `Authorization: Bearer …` gesendet.
     */
    data class AddMcpServer(val target: String, val name: String, val token: String) : AgentUiEvent

    /** App-Server entfernen. */
    data class RemoveMcpServer(val name: String) : AgentUiEvent

    /** App-Server aktivieren/deaktivieren. */
    data class ToggleMcpServer(val name: String) : AgentUiEvent

    /** Projekt-Server freigeben. */
    data class TrustMcpServer(val name: String) : AgentUiEvent

    /** Server neu verbinden. */
    data class ReconnectMcpServer(val name: String) : AgentUiEvent

    /** Auswahl/Datei aus dem Editor als Anhang der nächsten Nachricht vormerken. */
    data class Attach(val attachment: AgentAttachment) : AgentUiEvent

    /** Vorgemerkten Anhang entfernen. */
    data class RemoveAttachment(val index: Int) : AgentUiEvent

    /** Gefundene Projektregeln/Skills freigeben. */
    data object TrustContext : AgentUiEvent

    /** Rückfrage beantworten; `null` = verwerfen. */
    data class AnswerQuestion(val answer: String?) : AgentUiEvent

    /** Eigenen MCP-Server ein-/ausschalten. */
    data class ToggleMcpHost(val enabled: Boolean) : AgentUiEvent

    /** Beim MCP-Server [name] über den Browser anmelden. */
    data class SignInMcpServer(val name: String) : AgentUiEvent

    /** Gespeicherte Anmeldung beim MCP-Server [name] entfernen. */
    data class SignOutMcpServer(val name: String) : AgentUiEvent
}
