// Modul: :feature:composepreview
package com.codeforge.feature.composepreview.gradle.daemon

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** Fehler einer Anfrage an den Daemon. */
class DaemonRpcException(val code: Int, message: String) : Exception(message)

/**
 * Ein laufender Vorschau-Daemon (JVM mit warmem Robolectric-Renderer) eines Gradle-Moduls. Spricht JSON-RPC 2.0 über
 * stdin/stdout ([DaemonFraming]); stderr ist freies Log. Nach dem Start bleibt der Renderer warm, sodass ein erneutes
 * Rendern nur Bruchteile eines Gradle-Laufs kostet.
 */
class PreviewDaemon private constructor(
    private val process: Process,
    val descriptor: DaemonLaunchDescriptor,
    private val argfileDir: File
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val output: OutputStream = process.outputStream
    private val nextId = AtomicLong(1)
    private val pending = ConcurrentHashMap<Long, CompletableDeferred<JsonElement?>>()
    private val stderrTail = ArrayDeque<String>()
    // Kleiner Replay-Puffer: `bootProgress` folgt direkt auf die Antwort von `initialize`, noch bevor jemand sammelt.
    private val _events = MutableSharedFlow<DaemonEvent>(replay = 8, extraBufferCapacity = 256)

    /** Meldungen des Daemons (Fortschritt, Ergebnisse, Ende). */
    val events: SharedFlow<DaemonEvent> = _events.asSharedFlow()

    /** Prozess läuft noch. */
    val isAlive: Boolean get() = process.isAlive

    /** Letzte Zeilen von stderr (Fehlersuche). */
    fun log(): String = synchronized(stderrTail) { stderrTail.joinToString("\n") }

    private fun startReaders() {
        Thread({
            val input = process.inputStream
            var text = runCatching { DaemonFraming.read(input) }.getOrNull()
            while (text != null) {
                runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()?.let(::dispatch)
                text = runCatching { DaemonFraming.read(input) }.getOrNull()
            }
            val code = runCatching { process.waitFor() }.getOrDefault(-1)
            pending.values.forEach { it.completeExceptionally(DaemonRpcException(-1, "daemon exited ($code)")) }
            pending.clear()
            _events.tryEmit(DaemonEvent.Exited(code, log()))
            argfileDir.deleteRecursively()
        }, "cf-preview-daemon-out").apply { isDaemon = true; start() }
        Thread({
            // kill()/stop() schließt den Strom aus einem anderen Thread → InterruptedIOException; ohne runCatching
            // beendet die ungefangene Ausnahme die ganze App.
            runCatching {
                process.errorStream.bufferedReader().useLines { lines ->
                    lines.forEach { line ->
                        synchronized(stderrTail) {
                            stderrTail.addLast(line)
                            while (stderrTail.size > STDERR_LINES) stderrTail.removeFirst()
                        }
                    }
                }
            }
        }, "cf-preview-daemon-err").apply { isDaemon = true; start() }
    }

    private fun dispatch(msg: JsonObject) {
        val id = (msg[ID] as? JsonPrimitive)?.longOrNull
        val method = (msg[METHOD] as? JsonPrimitive)?.contentOrNull
        when {
            method == null && id != null -> pending.remove(id)?.let { complete(it, msg) }
            method != null && id != null -> send(
                message(id = id) {
                    put("error", buildJsonObject { put("code", METHOD_NOT_FOUND); put(MESSAGE, "unsupported: $method") })
                }
            )
            method != null -> DaemonMessages.event(method, msg[PARAMS] as? JsonObject)?.let { _events.tryEmit(it) }
            else -> Unit
        }
    }

    private fun complete(waiter: CompletableDeferred<JsonElement?>, msg: JsonObject) {
        val error = msg["error"] as? JsonObject
        if (error == null) {
            waiter.complete(msg["result"])
        } else {
            val code = (error["code"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: INTERNAL_ERROR
            val text = (error[MESSAGE] as? JsonPrimitive)?.contentOrNull ?: "error $code"
            waiter.completeExceptionally(DaemonRpcException(code, text))
        }
    }

    // JSON-RPC-Hülle mit Version, optional ID, Methode und Parametern.
    private fun message(
        id: Long? = null,
        method: String? = null,
        params: JsonElement = JsonNull,
        extra: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit = {}
    ): JsonObject = buildJsonObject {
        put("jsonrpc", "2.0")
        id?.let { put(ID, it) }
        method?.let { put(METHOD, it) }
        if (params != JsonNull) put(PARAMS, params)
        extra()
    }

    private fun send(message: JsonObject) {
        val bytes = DaemonFraming.encode(message.toString())
        synchronized(output) {
            output.write(bytes)
            output.flush()
        }
    }

    /** Anfrage mit Antwort. */
    suspend fun request(method: String, params: JsonElement = JsonNull, timeoutMs: Long = REQUEST_TIMEOUT_MS): JsonElement? {
        val id = nextId.getAndIncrement()
        val waiter = CompletableDeferred<JsonElement?>()
        pending[id] = waiter
        withContext(Dispatchers.IO) { send(message(id = id, method = method, params = params)) }
        return try {
            withTimeout(timeoutMs) { waiter.await() }
        } finally {
            pending.remove(id)
        }
    }

    /** Benachrichtigung ohne Antwort. */
    suspend fun notify(method: String, params: JsonElement = JsonNull) = withContext(Dispatchers.IO) {
        runCatching { send(message(method = method, params = params)) }
    }

    /** Rendert [ids] (leer = alle sichtbaren, veralteten). */
    suspend fun renderNow(ids: List<String>, full: Boolean = false, reason: String = "codeforge"): DaemonRenderQueued =
        DaemonMessages.renderQueued(
            request("renderNow", buildJsonObject {
                put("previews", ids.toJsonArray())
                put("tier", if (full) "full" else "fast")
                put("reason", reason)
            })
        )

    /** Kompiliert [sources] im Daemon (Build Tools API); [modified] sind die geänderten Dateien. */
    suspend fun compileSources(sources: List<String>, modified: List<String>): DaemonCompileOutcome =
        runCatching {
            DaemonMessages.compileOutcome(
                request("compileSources", buildJsonObject {
                    put("sources", sources.toJsonArray())
                    put("changes", buildJsonObject {
                        put("modified", modified.toJsonArray())
                        put("removed", JsonArray(emptyList()))
                    })
                }, timeoutMs = COMPILE_TIMEOUT_MS)
            )
        }.getOrElse { DaemonCompileOutcome.Fallback }

    /** Wärmt den In-Prozess-Compiler vor (unbekannte Methode wird ignoriert). */
    suspend fun compileWarmUp(sources: List<String>) {
        runCatching { request("compileWarmUp", buildJsonObject { put("sources", sources.toJsonArray()) }, COMPILE_TIMEOUT_MS) }
    }

    /** Datei geändert (nach einem Gradle-Kompilieren: `source` lädt die Klassen neu). */
    suspend fun fileChanged(path: String, kind: String = "source") = notify("fileChanged", buildJsonObject {
        put("path", path); put("kind", kind); put("changeType", "modified")
    })

    /** Sichtbare und fokussierte Vorschauen (Reihenfolge der Warteschlange). */
    suspend fun setFocus(visible: List<String>, focused: List<String>) {
        notify("setVisible", buildJsonObject { put("ids", visible.toJsonArray()) })
        notify("setFocus", buildJsonObject { put("ids", focused.toJsonArray()) })
    }

    /** Beendet den Daemon geordnet, notfalls hart. */
    suspend fun shutdown() {
        if (process.isAlive) {
            runCatching { request("shutdown", timeoutMs = SHUTDOWN_TIMEOUT_MS) }
            notify("exit")
            withContext(Dispatchers.IO) {
                runCatching { output.close() }
                if (!process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)) process.destroyForcibly()
            }
        }
        argfileDir.deleteRecursively()
    }

    /** Beendet den Prozess sofort. */
    fun kill() {
        runCatching { process.destroyForcibly() }
        argfileDir.deleteRecursively()
    }

    private fun List<String>.toJsonArray() = buildJsonArray { forEach { add(JsonPrimitive(it)) } }

    /** Ergebnis von `initialize`. */
    data class Handshake(val booting: Boolean, val backend: String?, val previewCount: Int)

    companion object {
        private const val PROTOCOL_VERSION = 2
        private const val CLIENT_VERSION = "codeforge-mobile"
        private const val STDERR_LINES = 200
        private const val REQUEST_TIMEOUT_MS = 30_000L
        private const val INIT_TIMEOUT_MS = 180_000L
        private const val COMPILE_TIMEOUT_MS = 180_000L
        private const val SHUTDOWN_TIMEOUT_MS = 5_000L
        private const val LOG_CHARS = 2_000
        private const val ID = "id"
        private const val METHOD = "method"
        private const val PARAMS = "params"
        private const val MESSAGE = "message"
        private const val METHOD_NOT_FOUND = -32_601
        private const val INTERNAL_ERROR = -32_603

        // Schaltet teure Zusatzauswertungen nach jeder Aufnahme ab (wie die VS-Code-Erweiterung).
        private val EDITOR_DEFAULTS = mapOf("composeai.daemon.postCaptureKinds" to "none")

        private fun initializeParams(descriptor: DaemonLaunchDescriptor, workspaceRoot: String) = buildJsonObject {
            put("protocolVersion", PROTOCOL_VERSION)
            put("clientVersion", CLIENT_VERSION)
            put("workspaceRoot", workspaceRoot)
            put("moduleId", descriptor.modulePath)
            put("moduleProjectDir", descriptor.workingDirectory)
            put("capabilities", buildJsonObject { put("visibility", true); put("metrics", false); put("bootProgress", true) })
        }

        /**
         * Startet den Daemon mit [java] und Umgebung [env] und führt `initialize`/`initialized` aus. Antwortet der
         * Daemon vor dem Hochfahren (`booting`), folgen [DaemonEvent.Boot]-Meldungen bis `ready`.
         * [extraProperties] kommen als `-D` dazu (z. B. Pfade für das Linux-JRE).
         */
        suspend fun start(
            descriptor: DaemonLaunchDescriptor,
            java: String,
            env: Map<String, String>,
            workspaceRoot: String,
            tmpDir: File,
            extraProperties: Map<String, String> = emptyMap()
        ): Pair<PreviewDaemon, Handshake> {
            val argDir = File(tmpDir, "cf-preview-daemon-${System.nanoTime()}").apply { mkdirs() }
            val argfile = File(argDir, "classpath.argfile").apply { writeText(descriptor.argfileContent()) }
            val command = listOf(java) + descriptor.javaArguments(argfile, EDITOR_DEFAULTS + extraProperties)
            val process = withContext(Dispatchers.IO) {
                ProcessBuilder(command)
                    .directory(File(descriptor.workingDirectory).takeIf { it.isDirectory })
                    .also { it.environment().clear(); it.environment().putAll(env) }
                    .start()
            }
            val daemon = PreviewDaemon(process, descriptor, argDir)
            daemon.startReaders()
            val result = runCatching {
                daemon.request("initialize", initializeParams(descriptor, workspaceRoot), INIT_TIMEOUT_MS) as? JsonObject
            }.getOrElse { e ->
                val log = daemon.log()
                daemon.kill()
                throw DaemonRpcException(-1, listOfNotNull(e.message, log.takeLast(LOG_CHARS).ifBlank { null }).joinToString("\n"))
            }
            daemon.notify("initialized")
            val caps = result?.get("capabilities") as? JsonObject
            val manifest = result?.get("manifest") as? JsonObject
            return daemon to Handshake(
                booting = (result?.get("booting") as? JsonPrimitive)?.contentOrNull == "true",
                backend = (caps?.get("backend") as? JsonPrimitive)?.contentOrNull,
                previewCount = (manifest?.get("previewCount") as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0
            )
        }

    }
}
