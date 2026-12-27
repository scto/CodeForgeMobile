// Modul: :libs:lsp-client
package com.codeforge.libs.lsp_client

import com.codeforge.core.domain.runtime.LinuxProcess
import com.codeforge.core.domain.model.LspCodeAction
import com.codeforge.core.domain.model.LspCompletionItem
import com.codeforge.core.domain.model.LspDiagnostic
import com.codeforge.core.domain.model.LspFileRename
import com.codeforge.core.domain.model.LspDocumentSymbol
import com.codeforge.core.domain.model.LspHoverInfo
import com.codeforge.core.domain.model.LspLocation
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspFoldingRange
import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.core.domain.model.LspRange
import com.codeforge.core.domain.model.LspSignatureHelp
import com.codeforge.core.domain.model.LspPrepareRenameResult
import com.codeforge.core.domain.model.LspServerCapabilities
import com.codeforge.core.domain.model.LspServerState
import com.codeforge.core.domain.model.LspWorkspaceEdit
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap

/**
 * Führt genau eine LSP-Sitzung für eine bestimmte (ServerId, WorkspaceRoot)-Kombination.
 * Nicht-Singleton: Wird dynamisch vom [LspClientRepositoryImpl]-Router instanziiert.
 */
class LspServerSession(
    val sessionId: String,
    val serverId: String,
    val workspaceRootPath: String,
    val languageIds: Set<String> = emptySet(),
    /** Zusätzliche Wurzelordner des Workspace (Multi-Root). */
    private val extraWorkspaceFolders: List<String> = emptyList(),
    private val onDiagnostics: (sessionId: String, path: String, diagnostics: List<LspDiagnostic>) -> Unit = { _, _, _ -> },
    private val onApplyEdit: (suspend (LspWorkspaceEdit) -> Boolean)? = null,
    /** Server bittet um neue Inlay-Hints (`workspace/inlayHint/refresh`). */
    private val onInlayHintRefresh: (() -> Unit)? = null,
    /** Server bittet um neue Semantic Tokens (`workspace/semanticTokens/refresh`). */
    private val onSemanticTokensRefresh: (() -> Unit)? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Pull-Diagnosen (LSP 3.17) für Server mit diagnosticProvider; Ergebnis läuft über onDiagnostics wie bei Push.
    private val pullDiagnostics = LspPullDiagnostics(
        scope = scope,
        request = { path ->
            val params = buildJsonObject { put("textDocument", buildJsonObject { put("uri", "file://$path") }) }
            connection?.sendRequest("textDocument/diagnostic", params)?.get("result")
        },
        publish = { path, list -> onDiagnostics(sessionId, path, list) },
    )

    private val pullsDiagnostics: Boolean
        get() = _serverCapabilities.value?.diagnosticProvider == true && _serverState.value != LspServerState.FAILED

    // Einstellungen (JSON-Objekt) aus lsp.json/workspace.json für workspace/configuration.
    @Volatile private var configSettings: String? = null

    private companion object {
        const val TAG = "CF-LSP"
        const val STDERR_TAIL_LINES = 40
    }

    private var process: Process? = null
    private var connection: LspRpcConnection? = null
    private val unsupported = LspUnsupported.Tracker()
    private val documentVersions = ConcurrentHashMap<String, Int>()

    private val _serverState = MutableStateFlow(LspServerState.STOPPED)
    /** Zustand des Serverprozesses (gestartet, laufend, gestoppt, ausgefallen). */
    val serverState: StateFlow<LspServerState> = _serverState.asStateFlow()

    private val _serverCapabilities = MutableStateFlow<LspServerCapabilities?>(null)
    /** Vom Server gemeldete Fähigkeiten; `null`, solange nicht initialisiert oder nach einem Ausfall. */
    val serverCapabilities: StateFlow<LspServerCapabilities?> = _serverCapabilities.asStateFlow()

    /** Zeitpunkt (ms) der letzten Nutzung; dient dem Beenden ungenutzter Sitzungen. */
    @Volatile
    var lastUsedTimestamp: Long = System.currentTimeMillis()
        private set

    /** Zeitpunkt, zu dem der Serverprozess gestartet wurde (Epoch-ms); `null`, solange keiner läuft. */
    @Volatile
    var startedAtMillis: Long? = null
        private set

    /** PID des Serverprozesses (Reflection: `Process.pid()` ist nicht auf allen Android-Versionen verfügbar). */
    fun processId(): Long? {
        val p = process ?: return null
        return runCatching { Process::class.java.getMethod("pid").invoke(p) as Long }.getOrNull()
            ?: runCatching {
                val f = p.javaClass.getDeclaredField("pid").apply { isAccessible = true }
                (f.get(p) as Number).toLong()
            }.getOrNull()
    }

    /** Anzahl der aktuell geöffneten Dokumente. */
    val openDocumentCount: Int
        get() = documentVersions.size

    /** Pfade der aktuell geöffneten Dokumente. */
    val openDocuments: Set<String>
        get() = documentVersions.keys

    /** Prüft, ob das Dokument an den Server gemeldet (geöffnet) ist. */
    fun hasDocument(path: String): Boolean = documentVersions.containsKey(path)

    /** Markiert die Sitzung als soeben genutzt. */
    fun touch() {
        lastUsedTimestamp = System.currentTimeMillis()
    }

    /** Ermöglicht Injection einer bestehenden Verbindung (z. B. für Mock-/Pipes-Tests). */
    internal fun attachConnection(rpcConnection: LspRpcConnection) {
        touch()
        connection = rpcConnection
        rpcConnection.start(scope, ::handleNotification, ::handleServerRequest)
        _serverState.value = LspServerState.RUNNING
    }

    /**
     * Startet den Serverprozess und führt `initialize`/`initialized` aus. Protokolliert Kommando, stderr und das Ende im Logcat (Tag `CF-LSP`).
     *
     * @param serverCommand Kommando mit Argumenten.
     * @param extraProcessEnv zusätzliche Umgebungsvariablen.
     * @param initializationOptions JSON für initialize, aus lsp.json bzw. workspace.json.
     * @param serverSettings JSON-Objekt, das der Server über workspace/configuration abfragt.
     * @return Erfolg oder der Startfehler.
     */
    suspend fun start(
        serverCommand: List<String>,
        extraProcessEnv: Map<String, String> = emptyMap(),
        initializationOptions: String? = null,
        serverSettings: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        touch()
        configSettings = serverSettings
        runCatching {
            _serverState.value = LspServerState.STARTING

            logI("Starte LSP-Server ($workspaceRootPath): ${serverCommand.joinToString(" ")}")
            // Aktive Linux-Umgebung: in Ubuntu (PRoot) eingewickelt, sonst direkt.
            val processBuilder = LinuxProcess.builder(serverCommand, extraProcessEnv).redirectErrorStream(false)
            val startedProcess = processBuilder.start()
            process = startedProcess
            startedAtMillis = System.currentTimeMillis()
            drainStderr(startedProcess, serverCommand.firstOrNull().orEmpty())
            watchExit(startedProcess, serverCommand.firstOrNull().orEmpty())

            val rpcConnection = LspRpcConnection(startedProcess)
            connection = rpcConnection
            rpcConnection.start(scope, ::handleNotification, ::handleServerRequest)

            val initializeParams = buildJsonObject {
                // null statt PID: Server mit Elternprozess-Wächter (lemminx, JDT LS) prüfen die PID per ProcessHandle;
                // im JVM auf Android ist der App-Prozess dort nicht sichtbar → Selbstbeendigung (Exit 1) nach ~60 s.
                // Die Server enden trotzdem mit der App, weil stdin geschlossen wird.
                put("processId", JsonNull)
                put("rootUri", "file://$workspaceRootPath")
                put("workspaceFolders", workspaceFoldersJson(workspaceRootPath, extraWorkspaceFolders))
                // lsp.json / workspace.json → "initializationOptions"
                initializationOptions?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() }
                    ?.let { put("initializationOptions", it) }
                put("capabilities", clientCapabilities())
            }
            val initResponse = rpcConnection.sendRequest("initialize", initializeParams)
            _serverCapabilities.value = parseServerCapabilities(initResponse["result"])
            rpcConnection.sendNotification("initialized", buildJsonObject { })
            // Einstellungen aus lsp.json/workspace.json gleich mitteilen (Server ohne workspace/configuration).
            serverSettings?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() }?.let { s ->
                rpcConnection.sendNotification("workspace/didChangeConfiguration", buildJsonObject { put("settings", s) })
            }

            _serverState.value = LspServerState.RUNNING
            LspAppMessages.started(serverId, System.currentTimeMillis() - (startedAtMillis ?: System.currentTimeMillis()))
        }.onFailure {
            logE("LSP-Start fehlgeschlagen: ${it.javaClass.simpleName}: ${it.message}" + stderrTailSuffix())
            LspAppMessages.startFailed(serverId, it.message ?: it.javaClass.simpleName, stderrTailLines())
            _serverState.value = LspServerState.FAILED
        }
    }

    private val stderrTail = ArrayDeque<String>()


    // Android-Log; in JVM-Unit-Tests ohne Android-Stubs ein No-op.
    private fun logI(msg: String) { runCatching { Log.i(TAG, msg) } }
    private fun logW(msg: String) { runCatching { Log.w(TAG, msg) } }
    private fun logE(msg: String) { runCatching { Log.e(TAG, msg) } }

    private fun stderrTailLines(): List<String> = synchronized(stderrTail) { stderrTail.toList() }

    private fun stderrTailSuffix(): String = synchronized(stderrTail) {
        if (stderrTail.isEmpty()) "" else "\nstderr (letzte ${stderrTail.size} Zeilen):\n" + stderrTail.joinToString("\n")
    }

    /**
     * Liest stderr des Servers fortlaufend: schreibt jede Zeile ins Logcat (Tag [TAG]) und hält die letzten
     * [STDERR_TAIL_LINES] Zeilen für Fehlermeldungen vor. Ungelesen kann ein voller Pipe-Puffer den Server blockieren.
     */
    private fun drainStderr(proc: Process, name: String) {
        Thread({
            runCatching {
                proc.errorStream.bufferedReader().forEachLine { line ->
                    logW("[$name] stderr: $line")
                    synchronized(stderrTail) {
                        if (stderrTail.size >= STDERR_TAIL_LINES) stderrTail.removeFirst()
                        stderrTail.addLast(line)
                    }
                }
            }
        }, "lsp-stderr").apply { isDaemon = true }.start()
    }

    /** Protokolliert das Ende des Serverprozesses mit Exit-Code und Laufzeit; ein unerwartetes Ende setzt FAILED. */
    private fun watchExit(proc: Process, name: String) {
        Thread({
            val code = runCatching { proc.waitFor() }.getOrNull() ?: return@Thread
            val ranMs = startedAtMillis?.let { System.currentTimeMillis() - it }
            val expected = _serverState.value == LspServerState.STOPPED || process !== proc
            if (expected) {
                logI("LSP-Server [$name] beendet (Exit $code, gestoppt)")
            } else {
                logE("LSP-Server [$name] unerwartet beendet: Exit $code nach ${ranMs ?: -1} ms" + stderrTailSuffix())
                LspAppMessages.crashed(serverId, code, stderrTailLines())
                _serverState.value = LspServerState.FAILED
                _serverCapabilities.value = null
            }
        }, "lsp-exit-watch").apply { isDaemon = true }.start()
    }

    /** Beendet den Server (`shutdown`/`exit`), schließt die Verbindung und setzt den Zustand zurück. */
    suspend fun stop(): Unit = withContext(Dispatchers.IO) {
        runCatching {
            connection?.sendNotification("shutdown", buildJsonObject { })
            connection?.sendNotification("exit", buildJsonObject { })
        }
        connection?.close()
        process?.destroy()
        connection = null
        process = null
        startedAtMillis = null
        pullDiagnostics.clear()
        documentVersions.clear()
        _serverCapabilities.value = null
        _serverState.value = LspServerState.STOPPED
    }

    /**
     * Sendet eine Benachrichtigung, ohne den Aufrufer zu gefährden: Ist der Serverprozess beendet (Eingabestrom
     * geschlossen), wirft das Schreiben eine IOException — bei Tastatureingaben im Hauptthread war das ein App-Absturz
     * ("Stream closed"). Stattdessen wird der Server als ausgefallen markiert; weitere Benachrichtigungen entfallen.
     */
    private fun notifySafely(method: String, params: kotlinx.serialization.json.JsonObject) {
        val active = connection ?: return
        if (_serverState.value == LspServerState.FAILED) return
        try {
            active.sendNotification(method, params)
        } catch (e: java.io.IOException) {
            _serverState.value = LspServerState.FAILED
            _serverCapabilities.value = null
        }
    }

    /**
     * Meldet ein geöffnetes Dokument (`textDocument/didOpen`).
     *
     * @param path absoluter Pfad.
     * @param languageId LSP-Sprachkennung.
     * @param content vollständiger Text.
     */
    suspend fun didOpen(path: String, languageId: String, content: String) {
        touch()
        documentVersions[path] = 1
        notifySafely(
            "textDocument/didOpen",
            buildJsonObject {
                put(
                    "textDocument",
                    buildJsonObject {
                        put("uri", "file://$path")
                        put("languageId", languageId)
                        put("version", 1)
                        put("text", content)
                    }
                )
            }
        )
        if (pullsDiagnostics) pullDiagnostics.schedule(path, immediate = true, retryWhenEmpty = true)
    }

    /**
     * Meldet eine Textänderung (`textDocument/didChange`, voller Inhalt). Ist der Server ausgefallen, wird nichts gesendet.
     *
     * @param path absoluter Pfad.
     * @param newContent neuer Gesamttext.
     * @param version aufsteigende Dokumentversion.
     */
    suspend fun didChange(path: String, newContent: String, version: Int) {
        touch()
        documentVersions[path] = version
        notifySafely(
            "textDocument/didChange",
            buildJsonObject {
                put(
                    "textDocument",
                    buildJsonObject {
                        put("uri", "file://$path")
                        put("version", version)
                    }
                )
                put(
                    "contentChanges",
                    buildJsonArray {
                        add(buildJsonObject { put("text", newContent) })
                    }
                )
            }
        )
        if (pullsDiagnostics) pullDiagnostics.schedule(path)
    }

    /**
     * Meldet Dateiänderungen außerhalb des Editors (`workspace/didChangeWatchedFiles`).
     * [changes]: absoluter Pfad → Art (1 = angelegt, 2 = geändert, 3 = gelöscht).
     */
    fun didChangeWatchedFiles(changes: List<Pair<String, Int>>) {
        if (changes.isEmpty()) return
        touch()
        notifySafely("workspace/didChangeWatchedFiles", watchedFilesParams(changes))
    }

    /** Meldet das Schließen eines Dokuments (`textDocument/didClose`). */
    suspend fun didClose(path: String) {
        touch()
        documentVersions.remove(path)
        pullDiagnostics.forget(path)
        notifySafely(
            "textDocument/didClose",
            buildJsonObject {
                put("textDocument", buildJsonObject { put("uri", "file://$path") })
            }
        )
    }

    /**
     * Fordert Vervollständigungen an (`textDocument/completion`).
     *
     * @param path absoluter Dateipfad.
     * @param position Cursorposition (nullbasiert: Zeile, Zeichen).
     * @return Ergebnis oder Fehler, wenn der Server nicht antwortet oder die Anfrage nicht unterstützt.
     */
    suspend fun requestCompletion(path: String, position: LspPosition): Result<List<LspCompletionItem>> =
        runCatching {
            touch()
            val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
            val response = activeConnection.sendRequest(
                "textDocument/completion",
                buildJsonObject {
                    put("textDocument", buildJsonObject { put("uri", "file://$path") })
                    put("position", positionToJson(position))
                }
            )
            parseCompletionResult(response["result"])
        }

    /**
     * Fordert Hover-Informationen an (`textDocument/hover`).
     *
     * @param path absoluter Dateipfad.
     * @param position Cursorposition (nullbasiert: Zeile, Zeichen).
     * @return Ergebnis oder Fehler, wenn der Server nicht antwortet oder die Anfrage nicht unterstützt.
     */
    suspend fun requestHover(path: String, position: LspPosition): Result<LspHoverInfo?> =
        runCatching {
            touch()
            val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
            val response = activeConnection.sendRequest(
                "textDocument/hover",
                buildJsonObject {
                    put("textDocument", buildJsonObject { put("uri", "file://$path") })
                    put("position", positionToJson(position))
                }
            )
            parseHoverResult(response["result"])
        }

    /**
     * Formatiert das ganze Dokument (`textDocument/formatting`).
     *
     * @param path absoluter Pfad.
     * @param content aktueller Text.
     * @return der formatierte Text oder Fehler.
     */
    suspend fun requestFormat(path: String, content: String): Result<String> =
        runCatching {
            touch()
            val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
            val response = activeConnection.sendRequest(
                "textDocument/formatting",
                buildJsonObject {
                    put("textDocument", buildJsonObject { put("uri", "file://$path") })
                    put(
                        "options",
                        buildJsonObject {
                            put("tabSize", 4)
                            put("insertSpaces", true)
                        }
                    )
                }
            )
            applyTextEdits(content, response["result"])
        }

    /**
     * Formatiert einen Bereich (`textDocument/rangeFormatting`).
     *
     * @param path absoluter Pfad.
     * @param content aktueller Text.
     * @param range zu formatierender Bereich.
     * @return der Text nach dem Formatieren oder Fehler.
     */
    suspend fun requestRangeFormat(path: String, content: String, range: LspRange): Result<String> =
        runCatching {
            touch()
            val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
            val response = activeConnection.sendRequest(
                "textDocument/rangeFormatting",
                buildJsonObject {
                    put("textDocument", buildJsonObject { put("uri", "file://$path") })
                    put("range", rangeToJson(range))
                    put(
                        "options",
                        buildJsonObject {
                            put("tabSize", 4)
                            put("insertSpaces", true)
                        }
                    )
                }
            )
            applyTextEdits(content, response["result"])
        }

    /** Fordert Code-Aktionen/Quick-Fixes für einen Bereich an (`textDocument/codeAction`). */
    suspend fun requestCodeActions(
        path: String,
        range: LspRange,
        diagnostics: List<LspDiagnostic>,
        only: List<String>? = null
    ): Result<List<LspCodeAction>> = runCatching {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val params = buildJsonObject {
            put("textDocument", buildJsonObject { put("uri", "file://$path") })
            put("range", rangeToJson(range))
            put("context", buildJsonObject {
                put("diagnostics", buildJsonArray {
                    diagnostics.forEach { add(diagnosticToJson(it)) }
                })
                if (!only.isNullOrEmpty()) put("only", buildJsonArray { only.forEach { add(JsonPrimitive(it)) } })
            })
        }
        val response = activeConnection.sendRequest("textDocument/codeAction", params)
        parseCodeActions(response["result"])
    }

    /** Prüft, ob an der Position umbenannt werden kann (`textDocument/prepareRename`). */
    suspend fun requestPrepareRename(
        path: String,
        position: LspPosition
    ): Result<LspPrepareRenameResult?> = runCatching {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val params = buildJsonObject {
            put("textDocument", buildJsonObject { put("uri", "file://$path") })
            put("position", positionToJson(position))
        }
        val response = activeConnection.sendRequest("textDocument/prepareRename", params)
        parsePrepareRename(response["result"])
    }

    /** Fordert ein `WorkspaceEdit` für das Umbenennen an (`textDocument/rename`). */
    suspend fun requestRename(
        path: String,
        position: LspPosition,
        newName: String
    ): Result<LspWorkspaceEdit?> = runCatching {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val params = buildJsonObject {
            put("textDocument", buildJsonObject { put("uri", "file://$path") })
            put("position", positionToJson(position))
            put("newName", newName)
        }
        val response = activeConnection.sendRequest("textDocument/rename", params)
        parseWorkspaceEdit(response["result"])
    }

    /** Fordert die Gliederung des Dokuments an (`textDocument/documentSymbol`). */
    suspend fun requestDocumentSymbols(path: String): Result<List<LspDocumentSymbol>> = runCatching {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val params = buildJsonObject {
            put("textDocument", buildJsonObject { put("uri", "file://$path") })
        }
        val response = activeConnection.sendRequest("textDocument/documentSymbol", params)
        parseDocumentSymbols(response["result"])
    }

    /**
     * Springt zur Definition (`textDocument/definition`).
     *
     * @param path absoluter Dateipfad.
     * @param position Cursorposition (nullbasiert: Zeile, Zeichen).
     * @return Ergebnis oder Fehler, wenn der Server nicht antwortet oder die Anfrage nicht unterstützt.
     */
    suspend fun requestDefinition(path: String, position: LspPosition): Result<List<LspLocation>> =
        runCatching {
            touch()
            val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
            val params = buildJsonObject {
                put("textDocument", buildJsonObject { put("uri", "file://$path") })
                put("position", positionToJson(position))
            }
            val response = activeConnection.sendRequest("textDocument/definition", params)
            parseLocations(response["result"])
        }

    /**
     * Springt zur Typdefinition (`textDocument/typeDefinition`).
     *
     * @param path absoluter Dateipfad.
     * @param position Cursorposition (nullbasiert: Zeile, Zeichen).
     * @return Ergebnis oder Fehler, wenn der Server nicht antwortet oder die Anfrage nicht unterstützt.
     */
    suspend fun requestTypeDefinition(path: String, position: LspPosition): Result<List<LspLocation>> =
        requestLocations("textDocument/typeDefinition", path, position)

    /**
     * Sucht Implementierungen (`textDocument/implementation`).
     *
     * @param path absoluter Dateipfad.
     * @param position Cursorposition (nullbasiert: Zeile, Zeichen).
     * @return Ergebnis oder Fehler, wenn der Server nicht antwortet oder die Anfrage nicht unterstützt.
     */
    suspend fun requestImplementation(path: String, position: LspPosition): Result<List<LspLocation>> =
        requestLocations("textDocument/implementation", path, position)

    private suspend fun requestLocations(method: String, path: String, position: LspPosition): Result<List<LspLocation>> =
        runCatching {
            touch()
            val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
            val response = activeConnection.sendRequest(
                method,
                buildJsonObject {
                    put("textDocument", buildJsonObject { put("uri", "file://$path") })
                    put("position", positionToJson(position))
                }
            )
            parseLocations(response["result"])
        }

    /**
     * Fordert die Signaturhilfe an (`textDocument/signatureHelp`).
     *
     * @param path absoluter Dateipfad.
     * @param position Cursorposition (nullbasiert: Zeile, Zeichen).
     * @return Ergebnis oder Fehler, wenn der Server nicht antwortet oder die Anfrage nicht unterstützt.
     */
    suspend fun requestSignatureHelp(path: String, position: LspPosition): Result<LspSignatureHelp?> =
        runCatching {
            touch()
            val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
            val response = activeConnection.sendRequest(
                "textDocument/signatureHelp",
                buildJsonObject {
                    put("textDocument", buildJsonObject { put("uri", "file://$path") })
                    put("position", positionToJson(position))
                }
            )
            parseSignatureHelp(response["result"])
        }

    /**
     * Fordert Faltbereiche an (`textDocument/foldingRange`); ohne Serverunterstützung eine leere Liste.
     *
     * @param path absoluter Pfad.
     */
    suspend fun requestFoldingRanges(path: String): Result<List<LspFoldingRange>> = runCatching {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val response = activeConnection.sendRequest(
            "textDocument/foldingRange",
            buildJsonObject { put("textDocument", buildJsonObject { put("uri", "file://$path") }) }
        )
        parseFoldingRanges(response["result"])
    }

    /** Anfrage mit Dokument und Position; liefert `result`. */
    internal suspend fun positionRequest(method: String, path: String, position: LspPosition): JsonElement? {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        return unsupported.request(
            activeConnection,
            method,
            buildJsonObject {
                put("textDocument", buildJsonObject { put("uri", "file://$path") })
                put("position", buildJsonObject {
                    put("line", position.line)
                    put("character", position.character)
                })
            }
        )
    }

    /** Anfrage nur mit Dokument; liefert `result`. */
    internal suspend fun documentRequest(method: String, path: String): JsonElement? {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        return unsupported.request(
            activeConnection,
            method,
            buildJsonObject { put("textDocument", buildJsonObject { put("uri", "file://$path") }) }
        )
    }

    /** Beliebige Anfrage mit fertigen Parametern; liefert `result`. */
    internal suspend fun rawRequest(method: String, params: JsonObject): JsonElement? {
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        return unsupported.request(activeConnection, method, params)
    }

    /**
     * Fordert Inlay-Hints für einen Bereich an (`textDocument/inlayHint`); ohne Serverunterstützung eine leere Liste.
     *
     * @param path absoluter Pfad.
     * @param range sichtbarer Bereich.
     */
    suspend fun requestInlayHints(path: String, range: LspRange): Result<List<LspInlayHint>> = runCatching {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val response = activeConnection.sendRequest(
            "textDocument/inlayHint",
            buildJsonObject {
                put("textDocument", buildJsonObject { put("uri", "file://$path") })
                put("range", buildJsonObject {
                    put("start", positionToJson(range.start))
                    put("end", positionToJson(range.end))
                })
            }
        )
        parseInlayHints(response["result"])
    }

    /** Lädt Tooltip, Ziele und Änderungen eines Hinweises nach (`inlayHint/resolve`); ohne Rohdaten unverändert. */
    suspend fun resolveInlayHint(hint: LspInlayHint): Result<LspInlayHint> = runCatching {
        val raw = hint.raw ?: return@runCatching hint
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val params = Json.parseToJsonElement(raw) as? JsonObject ?: return@runCatching hint
        parseInlayHint(activeConnection.sendRequest("inlayHint/resolve", params)["result"]) ?: hint
    }

    /** Sucht Referenzen (`textDocument/references`). */
    suspend fun requestReferences(
        path: String,
        position: LspPosition,
        includeDeclaration: Boolean
    ): Result<List<LspLocation>> = runCatching {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val params = buildJsonObject {
            put("textDocument", buildJsonObject { put("uri", "file://$path") })
            put("position", positionToJson(position))
            put("context", buildJsonObject {
                put("includeDeclaration", includeDeclaration)
            })
        }
        val response = activeConnection.sendRequest("textDocument/references", params)
        parseLocations(response["result"])
    }

    /**
     * Führt ein Server-Kommando aus (`workspace/executeCommand`).
     *
     * @param command Kommando-ID.
     * @param arguments Argumente (JSON-serialisierbar).
     */
    suspend fun executeCommand(command: String, arguments: List<Any?>): Result<Unit> = runCatching {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val params = buildJsonObject {
            put("command", command)
            put("arguments", buildJsonArray {
                arguments.forEach { arg ->
                    when (arg) {
                        // JSON aus dem Server (z. B. Code-Lens-Argumente) unverändert zurückgeben.
                        is JsonElement -> add(arg)
                        is Number -> add(JsonPrimitive(arg))
                        is Boolean -> add(JsonPrimitive(arg))
                        is String -> add(JsonPrimitive(arg))
                        else -> add(JsonPrimitive(arg?.toString() ?: ""))
                    }
                }
            })
        }
        activeConnection.sendRequest("workspace/executeCommand", params)
        Unit
    }

    /** `workspace/willRenameFiles`: Folgeänderungen des Servers, anzuwenden vor dem Umbenennen. */
    suspend fun willRenameFiles(renames: List<LspFileRename>): Result<LspWorkspaceEdit?> = runCatching {
        touch()
        val activeConnection = connection ?: error(Res.string(R.string.lsp_lsp_server_nicht_gestartet))
        val response = activeConnection.sendRequest("workspace/willRenameFiles", renameFilesParams(renames))
        parseWorkspaceEdit(response["result"])
    }

    /** `workspace/didRenameFiles` (Benachrichtigung nach dem Umbenennen). */
    fun didRenameFiles(renames: List<LspFileRename>) {
        connection?.sendNotification("workspace/didRenameFiles", renameFilesParams(renames))
    }

    private fun renameFilesParams(renames: List<LspFileRename>) = buildJsonObject {
        put("files", buildJsonArray {
            renames.forEach { r ->
                add(buildJsonObject {
                    put("oldUri", "file://${r.oldPath}")
                    put("newUri", "file://${r.newPath}")
                })
            }
        })
    }

    private fun handleNotification(method: String, params: JsonObject?) {
        if (method == "window/showMessage" || method == "window/logMessage") {
            LspAppMessages.serverMessage(serverId, method, params)
            return
        }
        if (method != "textDocument/publishDiagnostics" || params == null) return

        val uri = (params["uri"] as? JsonPrimitive)?.content ?: return
        val path = uri.removePrefix("file://")
        val diagnosticsList = parseDiagnostics(params["diagnostics"] as? JsonArray)
        onDiagnostics(sessionId, path, diagnosticsList)
    }

    private suspend fun handleServerRequest(method: String, id: JsonElement, params: JsonObject?): JsonElement? {
        if (method == "workspace/configuration") {
            // Je angefragtem Abschnitt den Wert aus lsp.json/workspace.json → "settings" (sonst null).
            val items = (params?.get("items") as? JsonArray).orEmpty()
            return JsonArray(items.map { item ->
                val section = ((item as? JsonObject)?.get("section") as? JsonPrimitive)?.content
                com.codeforge.core.domain.config.lspSettingsSection(configSettings, section) ?: JsonNull
            })
        }
        if (method == "workspace/workspaceFolders") return workspaceFoldersJson(workspaceRootPath, extraWorkspaceFolders)
        // Server bittet um neue Hinweise, Tokens oder Diagnosen (z. B. nach der Indizierung).
        if (method.endsWith("/refresh")) {
            if (method == "workspace/inlayHint/refresh") onInlayHintRefresh?.invoke()
            if (method == "workspace/semanticTokens/refresh") onSemanticTokensRefresh?.invoke()
            if (method == "workspace/diagnostic/refresh" && pullsDiagnostics) pullDiagnostics.refresh(documentVersions.keys)
            return JsonNull
        }
        if (method == "workspace/applyEdit" && params != null) {
            val edit = parseWorkspaceEdit(params["edit"])
            val applied = if (edit != null) {
                onApplyEdit?.invoke(edit) ?: false
            } else false
            return buildJsonObject {
                put("applied", applied)
            }
        }
        return null
    }
}
