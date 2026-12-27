// Modul: :core:domain
package com.codeforge.core.domain.repository

import com.codeforge.core.domain.model.LspCodeAction
import com.codeforge.core.domain.model.LspCodeLens
import com.codeforge.core.domain.model.LspDocumentHighlight
import com.codeforge.core.domain.model.LspDocumentLink
import com.codeforge.core.domain.model.LspLinkedEditing
import com.codeforge.core.domain.model.LspCompletionItem
import com.codeforge.core.domain.model.LspDiagnostic
import com.codeforge.core.domain.model.LspDocumentSymbol
import com.codeforge.core.domain.model.LspFileRename
import com.codeforge.core.domain.model.LspHoverInfo
import com.codeforge.core.domain.model.LspFoldingRange
import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspLocation
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspSignatureHelp
import com.codeforge.core.domain.model.LspPrepareRenameResult
import com.codeforge.core.domain.model.LspRange
import com.codeforge.core.domain.model.LspServerCapabilities
import com.codeforge.core.domain.model.LspServerState
import com.codeforge.core.domain.model.LspWorkspaceEdit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * JSON-RPC-Bridge zum Language Server (LSP).
 * Implementiert in :libs:lsp-client, konsumiert von :feature:editor (EditorViewModel).
 *
 * Ein Server-Prozess pro Workspace/Sprache; der Server läuft als Subprozess,
 * die Kommunikation erfolgt über dessen stdin/stdout gemäß LSP-Spec
 * (Content-Length-Header + JSON-RPC 2.0 Body).
 */
interface LspClientRepository {
    /** Zustand des Sprachservers. */
    val serverState: StateFlow<LspServerState>
    /** Diagnosen je Datei (Pfad und Liste). */
    val diagnostics: Flow<Pair<String, List<LspDiagnostic>>>

    /** Meldet `workspace/inlayHint/refresh` eines Servers: Hinweise neu anfragen. Standard: nie. */
    val inlayHintRefresh: Flow<Unit> get() = kotlinx.coroutines.flow.emptyFlow()

    /** Meldet `workspace/semanticTokens/refresh`: Tokens neu anfragen. Standard: nie. */
    val semanticTokensRefresh: Flow<Unit> get() = kotlinx.coroutines.flow.emptyFlow()
    /** Fähigkeiten des Servers (`null`, solange nicht bekannt). */
    val serverCapabilities: StateFlow<LspServerCapabilities?>

    /**
     * Zustand aller laufenden Sitzungen nach Sitzungs-ID.
     */
    val sessionStates: StateFlow<Map<String, LspServerState>>
        get() = kotlinx.coroutines.flow.MutableStateFlow(emptyMap())

    /**
     * Liefert die Capabilities der für diesen Dateipfad zuständigen Sitzung.
     */
    fun capabilitiesFor(path: String): LspServerCapabilities? = serverCapabilities.value

    /**
     * Liefert den Zustand der für diesen Dateipfad zuständigen Sitzung.
     */
    fun stateFor(path: String): LspServerState = serverState.value

    /**
     * Setzt das aktuell im Editor aktive Dokument, wodurch [serverState] und [serverCapabilities]
     * auf die entsprechende Sitzung ausgerichtet werden.
     */
    fun setActiveDocument(path: String?) {}

    /** Aktuelle Diagnosen einer Datei (alle Sitzungen zusammengeführt); leer, wenn keine bekannt sind. */
    fun diagnosticsFor(path: String): List<LspDiagnostic> = emptyList()

    /**
     * Startet eine gezielte LSP-Sitzung für die gegebene [sessionId] und den [workspaceRootPath].
     */
    suspend fun startSession(
        sessionId: String,
        languageIds: Set<String>,
        serverCommand: List<String>,
        workspaceRootPath: String,
        extraProcessEnv: Map<String, String> = emptyMap(),
        initializationOptions: String? = null,
        settings: String? = null,
        workspaceFolders: List<String> = emptyList(),
    ): Result<Unit> = start(serverCommand, workspaceRootPath, extraProcessEnv)

    /**
     * Beendet die LSP-Sitzung mit der [sessionId].
     */
    suspend fun stopSession(sessionId: String) = stop()

    /**
     * Beendet alle aktiven LSP-Sitzungen.
     */
    suspend fun stopAll() = stop()

    /**
     * Liefert die Anzahl offener Dokumente in der Sitzung [sessionId].
     */
    fun getOpenDocumentCount(sessionId: String): Int = 0

    /**
     * Liefert den Zeitstempel (ms) der letzten Nutzung der Sitzung [sessionId].
     */
    fun getSessionLastUsed(sessionId: String): Long = 0L

    /**
     * Liefert alle aktuell registrierten Sitzungs-IDs.
     */
    fun getRunningSessionIds(): List<String> = emptyList()

    /** `true`, wenn [path] bei einem Server geöffnet ist (z. B. im Editor). */
    fun isDocumentOpen(path: String): Boolean = false

    /**
     * Handler für eingehende `workspace/applyEdit`-Anfragen vom Server.
     * Liefert true, wenn der WorkspaceEdit erfolgreich angewendet wurde.
     */
    var applyEditHandler: (suspend (LspWorkspaceEdit) -> Boolean)?

    /**
     * [extraProcessEnv] wird zusätzlich zur ererbten Prozessumgebung gesetzt — u.a. nötig
     * für die Termux-Umgebung (PREFIX, LD_LIBRARY_PATH, PATH).
     */
    suspend fun start(
        serverCommand: List<String>,
        workspaceRootPath: String,
        extraProcessEnv: Map<String, String> = emptyMap()
    ): Result<Unit>
    /** Beendet den Server. */
    suspend fun stop()

    /** Meldet ein geöffnetes Dokument. */
    suspend fun didOpen(path: String, languageId: String, content: String)
    /** Meldet eine Textänderung (voller Inhalt) mit aufsteigender Version. */
    suspend fun didChange(path: String, newContent: String, version: Int)
    /** Meldet das Schließen eines Dokuments. */
    suspend fun didClose(path: String)

    /**
     * Meldet Dateiänderungen außerhalb des Editors an alle Sitzungen unter [workspaceRootPath]
     * (`workspace/didChangeWatchedFiles`); [changes]: Pfad → 1 angelegt, 2 geändert, 3 gelöscht.
     */
    suspend fun didChangeWatchedFiles(workspaceRootPath: String, changes: List<Pair<String, Int>>) {}

    /** Fordert Vervollständigungen an. */
    suspend fun requestCompletion(path: String, position: LspPosition): Result<List<LspCompletionItem>>
    /** Fordert Hover-Informationen an. */
    suspend fun requestHover(path: String, position: LspPosition): Result<LspHoverInfo?>
    /** Formatiert das Dokument. */
    suspend fun requestFormat(path: String, content: String): Result<String>
    /** Formatiert einen Bereich. */
    suspend fun requestRangeFormat(path: String, content: String, range: LspRange): Result<String>

    /** Fordert Code-Aktionen/Quick-Fixes an. */
    suspend fun requestCodeActions(
        path: String,
        range: LspRange,
        diagnostics: List<LspDiagnostic> = emptyList()
    ): Result<List<LspCodeAction>>

    /**
     * Code-Actions nur der Arten [only] (`context.only`, z. B. `refactor`, `source.organizeImports`).
     * Standard: alle anfordern und nach Art filtern.
     */
    suspend fun requestCodeActionsOfKind(
        path: String,
        range: LspRange,
        only: List<String>
    ): Result<List<LspCodeAction>> = requestCodeActions(path, range).map { actions ->
        actions.filter { action -> val k = action.kind.orEmpty(); only.any { k == it || k.startsWith("$it.") } }
    }

    /**
     * `workspace/willRenameFiles` an alle Server, die es unterstützen; liefert die zusammengeführten Folgeänderungen
     * (anzuwenden *vor* dem Umbenennen) oder `null`, wenn kein Server etwas beiträgt.
     */
    suspend fun willRenameFiles(renames: List<LspFileRename>): Result<LspWorkspaceEdit?> = Result.success(null)

    /** `workspace/didRenameFiles` an alle Server, die es wünschen. */
    suspend fun didRenameFiles(renames: List<LspFileRename>) {}

    /** `true`, wenn mindestens ein laufender Server `willRenameFiles` unterstützt. */
    fun supportsWillRenameFiles(): Boolean = false

    /** Markiert eine Sitzung als zusätzlichen Server (antwortet nach dem Hauptserver derselben Sprache). */
    fun setSessionAlongside(sessionId: String, alongside: Boolean) {}

    /** Prüft, ob Umbenennen an der Position möglich ist. */
    suspend fun requestPrepareRename(
        path: String,
        position: LspPosition
    ): Result<LspPrepareRenameResult?>

    /** Fordert die Änderungen für ein Umbenennen an. */
    suspend fun requestRename(
        path: String,
        position: LspPosition,
        newName: String
    ): Result<LspWorkspaceEdit?>

    /** Fordert die Dokumentgliederung an. */
    suspend fun requestDocumentSymbols(path: String): Result<List<LspDocumentSymbol>>

    /** Fordert die Definition an. */
    suspend fun requestDefinition(path: String, position: LspPosition): Result<List<LspLocation>>

    /** `textDocument/typeDefinition` — Standard: nicht unterstützt (leere Liste). */
    suspend fun requestTypeDefinition(path: String, position: LspPosition): Result<List<LspLocation>> =
        Result.success(emptyList())

    /** `textDocument/implementation` — Standard: nicht unterstützt (leere Liste). */
    suspend fun requestImplementation(path: String, position: LspPosition): Result<List<LspLocation>> =
        Result.success(emptyList())

    /** `textDocument/signatureHelp` — Standard: nicht unterstützt (null). */
    suspend fun requestSignatureHelp(path: String, position: LspPosition): Result<LspSignatureHelp?> =
        Result.success(null)

    /** `textDocument/documentHighlight` an [position] — Standard: nicht unterstützt (leere Liste). */
    suspend fun requestDocumentHighlights(path: String, position: LspPosition): Result<List<LspDocumentHighlight>> =
        Result.success(emptyList())

    /** `textDocument/codeLens` (inkl. `codeLens/resolve`) — Standard: nicht unterstützt (leere Liste). */
    suspend fun requestCodeLenses(path: String): Result<List<LspCodeLens>> = Result.success(emptyList())

    /** Führt den Befehl einer Code-Lens aus (Argumente unverändert vom Server). Standard: ohne Argumente. */
    suspend fun executeCodeLens(lens: LspCodeLens): Result<Unit> =
        lens.command?.let { executeCommand(it) } ?: Result.success(Unit)

    /** `textDocument/documentLink` — Standard: nicht unterstützt (leere Liste). */
    suspend fun requestDocumentLinks(path: String): Result<List<LspDocumentLink>> = Result.success(emptyList())

    /** `textDocument/linkedEditingRange` an [position] — Standard: nicht unterstützt (`null`). */
    suspend fun requestLinkedEditingRanges(path: String, position: LspPosition): Result<LspLinkedEditing?> =
        Result.success(null)

    /** `textDocument/foldingRange` — Standard: nicht unterstützt (leere Liste). */
    suspend fun requestFoldingRanges(path: String): Result<List<LspFoldingRange>> =
        Result.success(emptyList())

    /** `textDocument/inlayHint` für [range] — Standard: nicht unterstützt (leere Liste). */
    suspend fun requestInlayHints(path: String, range: LspRange): Result<List<LspInlayHint>> =
        Result.success(emptyList())

    /** `textDocument/prepareCallHierarchy` — Standard: nicht unterstützt (leere Liste). */
    suspend fun prepareCallHierarchy(
        path: String,
        position: LspPosition,
    ): Result<List<com.codeforge.core.domain.model.LspCallHierarchyItem>> = Result.success(emptyList())

    /** `callHierarchy/incomingCalls` (Aufrufer von [item]) — Standard: leer. */
    suspend fun incomingCalls(
        item: com.codeforge.core.domain.model.LspCallHierarchyItem,
    ): Result<List<com.codeforge.core.domain.model.LspCallHierarchyCall>> = Result.success(emptyList())

    /** `callHierarchy/outgoingCalls` (von [item] Aufgerufene) — Standard: leer. */
    suspend fun outgoingCalls(
        item: com.codeforge.core.domain.model.LspCallHierarchyItem,
    ): Result<List<com.codeforge.core.domain.model.LspCallHierarchyCall>> = Result.success(emptyList())

    /** `textDocument/semanticTokens/full` — Standard: nicht unterstützt (leere Liste). */
    suspend fun requestSemanticTokens(path: String): Result<List<com.codeforge.core.domain.model.LspSemanticToken>> =
        Result.success(emptyList())

    /** `inlayHint/resolve` — Standard: der Hinweis unverändert. */
    suspend fun resolveInlayHint(path: String, hint: LspInlayHint): Result<LspInlayHint> = Result.success(hint)

    /** Sucht Referenzen. */
    suspend fun requestReferences(
        path: String,
        position: LspPosition,
        includeDeclaration: Boolean = true
    ): Result<List<LspLocation>>

    /** Führt ein Server-Kommando aus. */
    suspend fun executeCommand(
        command: String,
        arguments: List<Any?> = emptyList()
    ): Result<Unit>
}
