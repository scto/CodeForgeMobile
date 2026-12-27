// Modul: :libs:lsp-client
package com.codeforge.libs.lsp_client

import com.codeforge.core.domain.model.LspCodeAction
import com.codeforge.core.domain.model.LspCodeLens
import com.codeforge.core.domain.model.LspDocumentHighlight
import com.codeforge.core.domain.model.LspDocumentLink
import com.codeforge.core.domain.model.LspLinkedEditing
import com.codeforge.core.domain.model.LspCompletionItem
import com.codeforge.core.domain.model.LspDiagnostic
import com.codeforge.core.domain.model.LspDocumentSymbol
import com.codeforge.core.domain.model.LspFeature
import com.codeforge.core.domain.model.LspFileRename
import com.codeforge.core.domain.model.LspFoldingRange
import com.codeforge.core.domain.model.LspHoverInfo
import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspLocation
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspPrepareRenameResult
import com.codeforge.core.domain.model.LspRange
import com.codeforge.core.domain.model.LspServerCapabilities
import com.codeforge.core.domain.model.LspServerState
import com.codeforge.core.domain.model.LspSignatureHelp
import com.codeforge.core.domain.model.LspWorkspaceEdit
import com.codeforge.core.domain.repository.LspClientRepository
import com.codeforge.core.domain.repository.LspSettingsRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Multi-Session Router für LSP-Sitzungen.
 * Hält mehrere [LspServerSession]s gleichzeitig (je eine pro Server/Workspace-Kombination).
 * Leitet pfadbasierte Anfragen an die zuständige Sitzung weiter.
 */
@Singleton
class LspClientRepositoryImpl(
    /** Ob eine Fähigkeit für einen Server (Server-ID) genutzt werden darf. */
    private val allows: (serverId: String, feature: LspFeature) -> Boolean
) : LspClientRepository {

    @Inject constructor(settings: LspSettingsRepository) : this(settings::allows)

    /** Ohne Einstellungen: alles erlaubt (Tests). */
    constructor() : this({ _, _ -> true })

    private fun LspServerSession.allows(feature: LspFeature): Boolean = allows(serverId, feature)

    /** Diagnosen nur weiterreichen, wenn sie für den Server eingeschaltet sind (sonst leeren). */
    private fun publish(sessionId: String, path: String, diags: List<LspDiagnostic>) {
        val serverId = sessions[sessionId]?.serverId ?: sessionId.substringBefore('@')
        val shown = if (allows(serverId, LspFeature.DIAGNOSTICS)) diags else emptyList()
        diagnosticsBySession.computeIfAbsent(sessionId) { ConcurrentHashMap() }[path] = shown
        _diagnostics.tryEmit(path to mergedDiagnostics(path))
    }

    private val sessions = ConcurrentHashMap<String, LspServerSession>()
    // Legt gleiche Anfragen zusammen und merkt sich Antworten, bis sich ein Dokument ändert.
    private val coalescer = LspRequestCoalescer()

    // Generation der Inlay-Hints; steigt bei workspace/inlayHint/refresh und umgeht so den Zwischenspeicher.
    @Volatile
    private var inlayGeneration = 0

    private val _inlayHintRefresh = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )

    override val inlayHintRefresh: kotlinx.coroutines.flow.Flow<Unit> get() = _inlayHintRefresh

    @Volatile
    private var semanticGeneration = 0

    private val _semanticTokensRefresh = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )

    override val semanticTokensRefresh: kotlinx.coroutines.flow.Flow<Unit> get() = _semanticTokensRefresh
    private val documentToSession = ConcurrentHashMap<String, String>()
    private val documentSessions = ConcurrentHashMap<String, List<String>>()
    private val alongsideSessions: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val startOrder = java.util.concurrent.atomic.AtomicLong()
    private val startedAt = ConcurrentHashMap<String, Long>()
    private val diagnosticsBySession = ConcurrentHashMap<String, ConcurrentHashMap<String, List<LspDiagnostic>>>()

    private val _sessionStates = MutableStateFlow<Map<String, LspServerState>>(emptyMap())
    override val sessionStates: StateFlow<Map<String, LspServerState>> = _sessionStates.asStateFlow()

    private val _activeDocumentPath = MutableStateFlow<String?>(null)

    private val _serverState = MutableStateFlow(LspServerState.STOPPED)
    override val serverState: StateFlow<LspServerState> = _serverState.asStateFlow()

    private val _serverCapabilities = MutableStateFlow<LspServerCapabilities?>(null)
    override val serverCapabilities: StateFlow<LspServerCapabilities?> = _serverCapabilities.asStateFlow()

    private val _diagnostics = MutableSharedFlow<Pair<String, List<LspDiagnostic>>>(extraBufferCapacity = 64)
    override val diagnostics: Flow<Pair<String, List<LspDiagnostic>>> = _diagnostics.asSharedFlow()

    override var applyEditHandler: (suspend (LspWorkspaceEdit) -> Boolean)? = null

    /** Ermöglicht Injection einer bestehenden Verbindung für Tests. */
    internal fun attachConnection(rpcConnection: LspRpcConnection, sessionId: String = "default") {
        val session = LspServerSession(
            sessionId = sessionId,
            serverId = sessionId,
            workspaceRootPath = "",
            onDiagnostics = ::publish,
            onApplyEdit = { edit -> applyEditHandler?.invoke(edit) ?: false },
            onInlayHintRefresh = ::refreshInlayHints,
            onSemanticTokensRefresh = ::refreshSemanticTokens,
        )
        session.attachConnection(rpcConnection)
        sessions[sessionId] = session
        updateSessionStates()
        updateActiveSessionState()
    }

    /**
     * Hängt eine bereits erzeugte Sitzung ein (Tests und Wiederverwendung).
     *
     * @param session die zu verwaltende Sitzung.
     */
    internal fun attachSession(session: LspServerSession) {
        coalescer.invalidate()
        sessions[session.sessionId] = session
        updateSessionStates()
        updateActiveSessionState()
    }

    override fun setActiveDocument(path: String?) {
        _activeDocumentPath.value = path
        updateActiveSessionState()
    }

    override fun capabilitiesFor(path: String): LspServerCapabilities? =
        sessionForPath(path)?.serverCapabilities?.value

    override fun stateFor(path: String): LspServerState =
        sessionForPath(path)?.serverState?.value ?: LspServerState.STOPPED

    override suspend fun startSession(
        sessionId: String,
        languageIds: Set<String>,
        serverCommand: List<String>,
        workspaceRootPath: String,
        extraProcessEnv: Map<String, String>,
        initializationOptions: String?,
        settings: String?,
        workspaceFolders: List<String>,
    ): Result<Unit> {
        val existing = sessions[sessionId]
        if (existing != null && (existing.serverState.value == LspServerState.RUNNING || existing.serverState.value == LspServerState.STARTING)) {
            updateActiveSessionState()
            return Result.success(Unit)
        }

        val serverId = sessionId.substringBefore('@')
        val session = LspServerSession(
            sessionId = sessionId,
            serverId = serverId,
            workspaceRootPath = workspaceRootPath,
            languageIds = languageIds,
            extraWorkspaceFolders = workspaceFolders,
            onDiagnostics = ::publish,
            onApplyEdit = { edit -> applyEditHandler?.invoke(edit) ?: false },
            onInlayHintRefresh = ::refreshInlayHints,
            onSemanticTokensRefresh = ::refreshSemanticTokens,
        )
        sessions[sessionId] = session
        startedAt[sessionId] = startOrder.incrementAndGet()
        updateSessionStates()

        val result = session.start(serverCommand, extraProcessEnv, initializationOptions, settings)
        updateSessionStates()
        updateActiveSessionState()
        return result
    }

    override suspend fun stopSession(sessionId: String) {
        val session = sessions.remove(sessionId) ?: return
        coalescer.invalidate()
        startedAt.remove(sessionId)
        session.stop()
        documentSessions.replaceAll { _, ids -> ids - sessionId }

        // Diagnosen dieser Sitzung leeren
        val sessionDiags = diagnosticsBySession.remove(sessionId)
        if (sessionDiags != null) {
            for (path in sessionDiags.keys) {
                _diagnostics.tryEmit(path to emptyList())
            }
        }

        // Dokumentzuordnungen dieser Sitzung entfernen
        val iterator = documentToSession.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.value == sessionId) {
                iterator.remove()
            }
        }

        updateSessionStates()
        updateActiveSessionState()
    }

    override suspend fun stopAll() {
        val allIds = sessions.keys.toList()
        for (id in allIds) {
            stopSession(id)
        }
    }

    override suspend fun start(
        serverCommand: List<String>,
        workspaceRootPath: String,
        extraProcessEnv: Map<String, String>
    ): Result<Unit> = startSession(
        sessionId = "default",
        languageIds = emptySet(),
        serverCommand = serverCommand,
        workspaceRootPath = workspaceRootPath,
        extraProcessEnv = extraProcessEnv
    )

    override suspend fun stop() {
        stopAll()
    }

    override fun isDocumentOpen(path: String): Boolean = documentToSession.containsKey(path)

    override suspend fun didOpen(path: String, languageId: String, content: String) {
        val targets = sessionsForOpen(path, languageId)
        if (targets.isEmpty()) return
        documentToSession[path] = targets.first().sessionId
        documentSessions[path] = targets.map { it.sessionId }
        coalescer.invalidate()
        targets.forEach { it.didOpen(path, languageId, content) }
        updateActiveSessionState()
    }

    override suspend fun didChange(path: String, newContent: String, version: Int) {
        coalescer.invalidate()
        sessionsForPath(path).forEach { it.didChange(path, newContent, version) }
    }

    override suspend fun didClose(path: String) {
        coalescer.invalidate()
        sessionsForPath(path).forEach { it.didClose(path) }
        documentToSession.remove(path)
        documentSessions.remove(path)
        updateActiveSessionState()
    }

    override suspend fun didChangeWatchedFiles(workspaceRootPath: String, changes: List<Pair<String, Int>>) {
        val root = java.io.File(workspaceRootPath).absoluteFile.normalize().path
        sessions.values
            .filter { java.io.File(it.workspaceRootPath).absoluteFile.normalize().path == root }
            .forEach { it.didChangeWatchedFiles(changes) }
    }

    override fun setSessionAlongside(sessionId: String, alongside: Boolean) {
        if (alongside) alongsideSessions += sessionId else alongsideSessions -= sessionId
    }

    override suspend fun requestCompletion(path: String, position: LspPosition): Result<List<LspCompletionItem>> =
        merged(path, LspFeature.COMPLETION, { it.completionProvider }) { it.requestCompletion(path, position) }
            .map { items -> items.distinctBy { it.label to it.insertText } }

    override suspend fun requestHover(path: String, position: LspPosition): Result<LspHoverInfo?> =
        firstUseful(path, LspFeature.HOVER, { it.hoverProvider }, null, memo = "hover:$position", useful = { it != null }) {
            it.requestHover(path, position)
        }

    override suspend fun requestFormat(path: String, content: String): Result<String> {
        if (sessionsForPath(path).isEmpty()) return Result.failure(noServer())
        val session = route(path, LspFeature.FORMATTING) { it.formattingProvider }
            ?: return Result.failure(IllegalStateException(Res.string(R.string.lsp_formatting_disabled)))
        return session.requestFormat(path, content)
    }

    override suspend fun requestRangeFormat(path: String, content: String, range: LspRange): Result<String> {
        if (sessionsForPath(path).isEmpty()) return Result.failure(noServer())
        val session = route(path, LspFeature.FORMATTING) { it.rangeFormattingProvider }
            ?: return Result.failure(IllegalStateException(Res.string(R.string.lsp_formatting_disabled)))
        return session.requestRangeFormat(path, content, range)
    }

    override suspend fun requestCodeActions(
        path: String,
        range: LspRange,
        diagnostics: List<LspDiagnostic>
    ): Result<List<LspCodeAction>> =
        merged(path, LspFeature.CODE_ACTIONS, { it.codeActionProvider }) { it.requestCodeActions(path, range, diagnostics) }

    override suspend fun requestCodeActionsOfKind(
        path: String,
        range: LspRange,
        only: List<String>
    ): Result<List<LspCodeAction>> =
        // `only` ist für Server nur ein Hinweis – manche liefern trotzdem alles, daher zusätzlich filtern.
        merged(path, LspFeature.CODE_ACTIONS, { it.codeActionProvider }) { it.requestCodeActions(path, range, emptyList(), only) }
            .map { actions -> actions.filter { a -> val k = a.kind.orEmpty(); only.any { k == it || k.startsWith("$it.") } } }

    override fun supportsWillRenameFiles(): Boolean =
        sessions.values.any { it.serverCapabilities.value?.willRenameFiles == true }

    override suspend fun willRenameFiles(renames: List<LspFileRename>): Result<LspWorkspaceEdit?> = runCatching {
        val edits = sessions.values
            .filter { it.serverCapabilities.value?.willRenameFiles == true }
            .mapNotNull { it.willRenameFiles(renames).getOrNull() }
        if (edits.isEmpty()) {
            null
        } else {
            LspWorkspaceEdit(
                changes = edits.flatMap { it.changes.entries }.groupBy({ it.key }, { it.value }).mapValues { it.value.flatten() },
                documentChanges = edits.flatMap { it.documentChanges }
            ).takeIf { it.changes.isNotEmpty() || it.documentChanges.isNotEmpty() }
        }
    }

    override suspend fun didRenameFiles(renames: List<LspFileRename>) {
        coalescer.invalidate()
        sessions.values.filter { it.serverCapabilities.value?.didRenameFiles == true }.forEach { it.didRenameFiles(renames) }
    }

    override suspend fun requestPrepareRename(path: String, position: LspPosition): Result<LspPrepareRenameResult?> =
        first(path, LspFeature.RENAME, { it.renameProvider }, null, memo = "prepareRename:$position") { it.requestPrepareRename(path, position) }

    override suspend fun requestRename(path: String, position: LspPosition, newName: String): Result<LspWorkspaceEdit?> =
        first(path, LspFeature.RENAME, { it.renameProvider }, null) { it.requestRename(path, position, newName) }

    override suspend fun requestDocumentSymbols(path: String): Result<List<LspDocumentSymbol>> =
        first(path, LspFeature.NAVIGATION, { it.documentSymbolProvider }, emptyList(), memo = "symbols") { it.requestDocumentSymbols(path) }

    override suspend fun requestDefinition(path: String, position: LspPosition): Result<List<LspLocation>> =
        firstUseful(path, LspFeature.NAVIGATION, { it.definitionProvider }, emptyList(), memo = "definition:$position", useful = { it.isNotEmpty() }) {
            it.requestDefinition(path, position)
        }

    override suspend fun requestTypeDefinition(path: String, position: LspPosition): Result<List<LspLocation>> =
        firstUseful(path, LspFeature.NAVIGATION, { it.typeDefinitionProvider }, emptyList(), memo = "typeDefinition:$position", useful = { it.isNotEmpty() }) {
            it.requestTypeDefinition(path, position)
        }

    override suspend fun requestImplementation(path: String, position: LspPosition): Result<List<LspLocation>> =
        firstUseful(path, LspFeature.NAVIGATION, { it.implementationProvider }, emptyList(), memo = "implementation:$position", useful = { it.isNotEmpty() }) {
            it.requestImplementation(path, position)
        }

    override suspend fun requestSignatureHelp(path: String, position: LspPosition): Result<LspSignatureHelp?> =
        firstUseful(path, LspFeature.SIGNATURE_HELP, { it.signatureHelpProvider }, null, memo = "signature:$position", cacheable = false, useful = { it != null }) {
            it.requestSignatureHelp(path, position)
        }

    override suspend fun requestDocumentHighlights(path: String, position: LspPosition): Result<List<LspDocumentHighlight>> =
        first(path, LspFeature.HIGHLIGHTS, { it.documentHighlightProvider }, emptyList(), memo = "highlight:$position") {
            it.requestDocumentHighlights(path, position)
        }

    override suspend fun requestCodeLenses(path: String): Result<List<LspCodeLens>> =
        first(path, LspFeature.CODE_LENS, { it.codeLensProvider }, emptyList(), memo = "codeLens") { session ->
            session.requestCodeLenses(path, resolve = session.serverCapabilities.value?.codeLensResolve == true)
        }

    override suspend fun executeCodeLens(lens: LspCodeLens): Result<Unit> {
        val command = lens.command ?: return Result.success(Unit)
        val args = lens.argumentsJson
            ?.let { runCatching { kotlinx.serialization.json.Json.parseToJsonElement(it) }.getOrNull() }
            as? kotlinx.serialization.json.JsonArray
        return executeCommand(command, args.orEmpty().toList())
    }

    override suspend fun requestDocumentLinks(path: String): Result<List<LspDocumentLink>> =
        first(path, LspFeature.DOCUMENT_LINKS, { it.documentLinkProvider }, emptyList(), memo = "links") {
            it.requestDocumentLinks(path)
        }

    override suspend fun requestLinkedEditingRanges(path: String, position: LspPosition): Result<LspLinkedEditing?> =
        first(path, LspFeature.LINKED_EDITING, { it.linkedEditingRangeProvider }, null, memo = "linked:$position") {
            it.requestLinkedEditingRanges(path, position)
        }

    override suspend fun requestFoldingRanges(path: String): Result<List<LspFoldingRange>> =
        first(path, null, { it.foldingRangeProvider }, emptyList(), memo = "folding") { it.requestFoldingRanges(path) }

    override suspend fun requestInlayHints(path: String, range: LspRange): Result<List<LspInlayHint>> =
        first(path, LspFeature.INLAY_HINTS, { it.inlayHintProvider }, emptyList(), memo = "inlay:$range:$inlayGeneration") {
            it.requestInlayHints(path, range)
        }

    override suspend fun resolveInlayHint(path: String, hint: LspInlayHint): Result<LspInlayHint> =
        first(path, LspFeature.INLAY_HINTS, { it.inlayHintResolveProvider }, hint) { it.resolveInlayHint(hint) }

    override suspend fun prepareCallHierarchy(
        path: String,
        position: LspPosition,
    ): Result<List<com.codeforge.core.domain.model.LspCallHierarchyItem>> =
        first(path, LspFeature.NAVIGATION, { it.callHierarchyProvider }, emptyList(), cacheable = false) {
            it.prepareCallHierarchy(path, position)
        }

    override suspend fun incomingCalls(
        item: com.codeforge.core.domain.model.LspCallHierarchyItem,
    ): Result<List<com.codeforge.core.domain.model.LspCallHierarchyCall>> =
        first(item.path, LspFeature.NAVIGATION, { it.callHierarchyProvider }, emptyList(), cacheable = false) {
            it.callHierarchyCalls(item, incoming = true)
        }

    override suspend fun outgoingCalls(
        item: com.codeforge.core.domain.model.LspCallHierarchyItem,
    ): Result<List<com.codeforge.core.domain.model.LspCallHierarchyCall>> =
        first(item.path, LspFeature.NAVIGATION, { it.callHierarchyProvider }, emptyList(), cacheable = false) {
            it.callHierarchyCalls(item, incoming = false)
        }

    // Ohne Zwischenspeicher: das Ergebnis hängt vom aktuellen Text ab (der Editor fragt nach jeder Änderung neu).
    override suspend fun requestSemanticTokens(path: String): Result<List<com.codeforge.core.domain.model.LspSemanticToken>> =
        first(path, LspFeature.SEMANTIC_TOKENS, { it.semanticTokensProvider }, emptyList(),
            memo = "semantic:$semanticGeneration", cacheable = false) { it.requestSemanticTokens(path) }

    private fun refreshSemanticTokens() {
        semanticGeneration++
        _semanticTokensRefresh.tryEmit(Unit)
    }

    // workspace/inlayHint/refresh: neue Generation (umgeht den Zwischenspeicher) und Editor benachrichtigen.
    private fun refreshInlayHints() {
        inlayGeneration++
        _inlayHintRefresh.tryEmit(Unit)
    }

    override suspend fun requestReferences(
        path: String,
        position: LspPosition,
        includeDeclaration: Boolean
    ): Result<List<LspLocation>> =
        first(path, LspFeature.NAVIGATION, { it.referencesProvider }, emptyList(), memo = "references:$position:$includeDeclaration") {
            it.requestReferences(path, position, includeDeclaration)
        }

    // ---- Routing auf mehrere Server je Datei ----
    // Hauptserver zuerst, dann die zusätzlichen; je Funktion antwortet der erste Server, der sie darf (Einstellungen)
    // und kann (Fähigkeiten; unbekannt = kann). Vervollständigung und Code-Actions werden zusammengeführt.

    private fun noServer() = IllegalStateException(Res.string(R.string.lsp_lsp_server_nicht_gestartet))

    private fun sessionsForPath(path: String): List<LspServerSession> {
        val listed = documentSessions[path]?.mapNotNull { sessions[it] }.orEmpty()
        return listed.ifEmpty { listOfNotNull(sessionForPath(path)) }
    }

    private fun capable(session: LspServerSession, feature: LspFeature?, capability: (LspServerCapabilities) -> Boolean) =
        (feature == null || session.allows(feature)) && session.serverCapabilities.value?.let(capability) != false

    private fun route(
        path: String,
        feature: LspFeature?,
        capability: (LspServerCapabilities) -> Boolean
    ): LspServerSession? = sessionsForPath(path).firstOrNull { capable(it, feature, capability) }

    private suspend fun <T> first(
        path: String,
        feature: LspFeature?,
        capability: (LspServerCapabilities) -> Boolean,
        disabled: T,
        memo: String? = null,
        cacheable: Boolean = true,
        call: suspend (LspServerSession) -> Result<T>
    ): Result<T> {
        if (sessionsForPath(path).isEmpty()) return Result.failure(noServer())
        val session = route(path, feature, capability) ?: return Result.success(disabled)
        if (memo == null) return call(session)
        return coalescer.run("${session.sessionId}|$path|$memo", cache = cacheable) { call(session) }
    }

    // Wie first(), aber bei mehreren Servern der Reihe nach: liefert einer nichts Brauchbares (useful), nicht
    // rechtzeitig oder einen Fehler, fragt der nächste (z. B. Hover von kmp-lsp, wenn ein anderer leer antwortet).
    private suspend fun <T> firstUseful(
        path: String,
        feature: LspFeature?,
        capability: (LspServerCapabilities) -> Boolean,
        disabled: T,
        memo: String,
        cacheable: Boolean = true,
        useful: (T) -> Boolean,
        call: suspend (LspServerSession) -> Result<T>
    ): Result<T> {
        val all = sessionsForPath(path)
        if (all.isEmpty()) return Result.failure(noServer())
        val targets = all.filter { capable(it, feature, capability) }
        var answer: Result<T>? = null
        var last: Result<T> = Result.success(disabled)
        for ((index, session) in targets.withIndex()) {
            if (answer != null) break
            val attempt: suspend () -> Result<T> = { coalescer.run("${session.sessionId}|$path|$memo", cache = cacheable) { call(session) } }
            val result = if (index == targets.lastIndex) attempt() else withTimeoutOrNull(FALLBACK_TIMEOUT_MS) { attempt() }
            when {
                result == null -> Unit
                result.isSuccess && useful(result.getOrThrow()) -> answer = result
                else -> last = result
            }
        }
        return answer ?: last.takeIf { it.isSuccess } ?: Result.success(disabled)
    }

    private suspend fun <T> merged(
        path: String,
        feature: LspFeature,
        capability: (LspServerCapabilities) -> Boolean,
        call: suspend (LspServerSession) -> Result<List<T>>
    ): Result<List<T>> {
        val all = sessionsForPath(path)
        if (all.isEmpty()) return Result.failure(noServer())
        val targets = all.filter { capable(it, feature, capability) }
        // Ein langsamer Server (z. B. jdtls beim Import) darf die Antworten der anderen nicht blockieren:
        // mit mehreren Servern zählt, was innerhalb des Zeitlimits ankommt.
        val results = coroutineScope {
            targets.map { s ->
                async {
                    if (targets.size == 1) call(s) else withTimeoutOrNull(MERGE_TIMEOUT_MS) { call(s) } ?: Result.failure(TimeoutException(s.serverId))
                }
            }.awaitAll()
        }
        // Fehlschlag nur, wenn alle scheitern; sonst zählen die Antworten der übrigen.
        val ok = results.filter { it.isSuccess }
        return if (ok.isEmpty() && results.isNotEmpty()) results.first() else Result.success(ok.flatMap { it.getOrThrow() })
    }

    override suspend fun executeCommand(command: String, arguments: List<Any?>): Result<Unit> {
        // Zuerst der Server, der den Befehl gemeldet hat (bei mehreren Sitzungen nicht zwingend der aktive).
        val session = sessions.values.firstOrNull { command in it.serverCapabilities.value?.executeCommands.orEmpty() }
            ?: sessionForPath(_activeDocumentPath.value ?: "")
            ?: sessions.values.firstOrNull()
            ?: return Result.failure(IllegalStateException(Res.string(R.string.lsp_lsp_server_nicht_gestartet)))
        coalescer.invalidate() // Befehle können Dateien oder den Serverzustand ändern
        return session.executeCommand(command, arguments)
    }

    /**
     * Beendet Sitzungen, die gerade nicht gebraucht werden, und liefert ihre Anzahl. Die Sitzung des aktiven Dokuments
     * bleibt immer. Ohne [includeOpenDocuments] nur Sitzungen ohne offene Datei; sonst auch solche mit offenen, aber
     * nicht aktiven Dateien (der Editor startet sie beim Wechsel auf die Datei neu).
     */
    suspend fun releaseUnusedSessions(includeOpenDocuments: Boolean): Int {
        val activeSessionId = _activeDocumentPath.value?.let { documentToSession[it] }
        val victims = sessions.values.filter { session ->
            session.sessionId != activeSessionId && (includeOpenDocuments || getOpenDocumentCount(session.sessionId) == 0)
        }
        victims.forEach { stopSession(it.sessionId) }
        return victims.size
    }

    override fun getOpenDocumentCount(sessionId: String): Int =
        sessions[sessionId]?.openDocumentCount ?: 0

    override fun getSessionLastUsed(sessionId: String): Long =
        sessions[sessionId]?.lastUsedTimestamp ?: 0L

    override fun getRunningSessionIds(): List<String> =
        sessions.keys.toList()

    /**
     * Liefert eine Sitzung nach ID.
     *
     * @param sessionId Sitzungs-ID (Server und Workspace-Wurzel).
     * @return die Sitzung oder `null`.
     */
    fun getSession(sessionId: String): LspServerSession? = sessions[sessionId]

    /** Liefert alle aktuell verwalteten Sitzungen. */
    fun getAllSessions(): List<LspServerSession> = sessions.values.toList()

    // Alle Sitzungen für eine neu geöffnete Datei: passende Sprache, Hauptserver vor zusätzlichen, sonst Startreihenfolge.
    private fun sessionsForOpen(path: String, languageId: String): List<LspServerSession> {
        val lang = languageId.lowercase()
        val matching = sessions.values.filter { s ->
            lang in s.languageIds || (s.serverId == "clangd" && (lang == "c" || lang == "cpp"))
        }
        if (matching.isEmpty()) return listOfNotNull(findOrCreateRoutingForOpen(path, languageId))
        return matching.sortedWith(compareBy({ it.sessionId in alongsideSessions }, { startedAt[it.sessionId] ?: Long.MAX_VALUE }))
    }

    // Nur Sitzungen, deren Server die Sprache kann (oder eine Sitzung ohne Sprachliste aus `start`). Früher bekam
    // sonst die einzige/aktive Sitzung jede Datei – z. B. kmp-lsp eine gradle.properties und meldete Kotlin-Fehler.
    private fun findOrCreateRoutingForOpen(path: String, languageId: String): LspServerSession? {
        documentToSession[path]?.let { sessions[it] }?.let { return it }
        return sessions.values.firstOrNull { it.accepts(languageId) }
    }

    private fun LspServerSession.accepts(languageId: String): Boolean {
        val lang = languageId.lowercase()
        return languageIds.isEmpty() || lang in languageIds || (serverId == "clangd" && (lang == "c" || lang == "cpp"))
    }

    // Sitzung, der die Datei gehört; für nie geöffnete Dateien nur eine Sitzung ohne Sprachliste (kein Raten).
    private fun sessionForPath(path: String): LspServerSession? {
        documentToSession[path]?.let { sessions[it] }?.let { return it }
        sessions.values.firstOrNull { it.hasDocument(path) }?.let { session ->
            documentToSession[path] = session.sessionId
            return session
        }
        // Noch nicht geöffnet: Sprache aus der Dateiendung (kt → kotlin); properties & Co. finden so keinen Kotlin-Server.
        val language = com.codeforge.core.domain.extension.ActivationEvents.languageOf(path)
        return sessions.values.firstOrNull { s -> language != null && s.languageIds.isNotEmpty() && s.accepts(language) }
            ?: sessions.values.firstOrNull { it.languageIds.isEmpty() }
    }

    private fun updateSessionStates() {
        _sessionStates.value = sessions.mapValues { it.value.serverState.value }
    }

    private fun updateActiveSessionState() {
        val activePath = _activeDocumentPath.value
        val activeSession = if (activePath != null) {
            val sId = documentToSession[activePath]
            if (sId != null) sessions[sId] else null
        } else null

        if (activeSession != null) {
            _serverState.value = activeSession.serverState.value
            _serverCapabilities.value = activeSession.serverCapabilities.value
        } else {
            val single = if (sessions.size == 1) sessions.values.first() else null
            if (single != null) {
                _serverState.value = single.serverState.value
                _serverCapabilities.value = single.serverCapabilities.value
            } else {
                _serverState.value = LspServerState.STOPPED
                _serverCapabilities.value = null
            }
        }
    }

    // Mehrere Server je Datei: Hauptserver zuerst, Auflösungsfehler zusätzlicher Server nur mit Bestätigung durch
    // den Hauptserver (sonst „unresolved“-Flut eines Servers ohne Android-Classpath); Doppelte nur einmal.
    override fun diagnosticsFor(path: String): List<LspDiagnostic> = mergedDiagnostics(path)

    private fun mergedDiagnostics(path: String): List<LspDiagnostic> {
        val order = documentSessions[path].orEmpty()
        val reporting = diagnosticsBySession.filterValues { it.containsKey(path) }.keys
        val ordered = order.filter { it in reporting } + reporting.filter { it !in order }
        if (ordered.isEmpty()) return emptyList()
        val primaryReported = order.firstOrNull()?.let { it in reporting } ?: true
        return DiagnosticsMerger.merge(ordered.map { diagnosticsBySession[it]?.get(path).orEmpty() }, primaryReported)
    }

    private companion object {
        // Nächster Server, wenn der erste nicht rechtzeitig antwortet (Hover, Definition, Signatur).
        const val FALLBACK_TIMEOUT_MS = 2_500L
        // Zusammengeführte Antworten (Vervollständigung, Code-Actions): langsame Server nicht abwarten.
        const val MERGE_TIMEOUT_MS = 4_000L
    }
}
