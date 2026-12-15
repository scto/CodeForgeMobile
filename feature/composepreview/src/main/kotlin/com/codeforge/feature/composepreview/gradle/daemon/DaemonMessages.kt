// Modul: :feature:composepreview
package com.codeforge.feature.composepreview.gradle.daemon

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** Meldung des Vorschau-Daemons (Protokoll v2 von compose-preview-daemon). */
sealed interface DaemonEvent {
    /** Startfortschritt (`bootProgress`); [phase] `ready`/`failed` schließt ab. */
    data class Boot(val phase: String, val readySlots: Int, val totalSlots: Int, val message: String?) : DaemonEvent
    /** Rendern einer Vorschau begonnen. */
    data class RenderStarted(val id: String) : DaemonEvent
    /** Vorschau fertig: PNG unter [pngPath]. */
    data class RenderFinished(val id: String, val pngPath: String, val tookMs: Long) : DaemonEvent
    /** Rendern gescheitert ([kind] z. B. `runtime`, `compile`, `sdkMismatch`). */
    data class RenderFailed(val id: String, val kind: String, val message: String, val suggestion: String?) :
        DaemonEvent
    /** Klassenpfad geändert: Der Daemon nimmt nichts mehr an und beendet sich gleich. */
    data class ClasspathDirty(val detail: String) : DaemonEvent
    /** Vorschauen hinzugekommen/entfernt. */
    data object DiscoveryUpdated : DaemonEvent
    /** Prozess beendet (Exit-Code, letzte Zeilen von stderr). */
    data class Exited(val code: Int, val log: String) : DaemonEvent
}

/** Fehlerstelle aus `compileSources`. */
data class DaemonCompileError(val file: String, val line: Int, val column: Int, val message: String)

/** Ergebnis von `compileSources`. */
sealed interface DaemonCompileOutcome {
    /** Kompiliert; der Daemon lädt die neuen Klassen. */
    data class Ok(val durationMs: Long) : DaemonCompileOutcome
    /** Fehler im Quelltext. */
    data class Errors(val errors: List<DaemonCompileError>) : DaemonCompileOutcome
    /** Nicht im Prozess möglich (KSP/KAPT, kein Compiler): über Gradle kompilieren. */
    data object Fallback : DaemonCompileOutcome
}

/** Antwort auf `renderNow`. */
data class DaemonRenderQueued(val queued: List<String>, val rejected: Map<String, String>)

/** Übersetzt Nachrichten des Daemons in [DaemonEvent] und Ergebnisse (rein, testbar). */
internal object DaemonMessages {

    private const val ID = "id"
    private const val MESSAGE = "message"

    /** Benachrichtigung [method] mit [params]; `null` für Unbekanntes oder Unwichtiges. */
    fun event(method: String, params: JsonObject?): DaemonEvent? {
        val p = params ?: JsonObject(emptyMap())
        val id = p.str(ID)
        return when (method) {
            "bootProgress" -> DaemonEvent.Boot(
                phase = p.str("phase") ?: "starting",
                readySlots = p.int("readySlots"),
                totalSlots = p.int("totalSlots"),
                message = p.str(MESSAGE)
            )
            "renderStarted" -> id?.let(DaemonEvent::RenderStarted)
            "renderFinished" -> finished(id, p)
            "renderFailed" -> failed(id, p["error"] as? JsonObject)
            "classpathDirty" -> DaemonEvent.ClasspathDirty(p.str("detail") ?: p.str("reason").orEmpty())
            "discoveryUpdated" -> DaemonEvent.DiscoveryUpdated
            else -> null
        }
    }

    private fun finished(id: String?, p: JsonObject): DaemonEvent? = id?.let { i ->
        p.str("pngPath")?.let { png -> DaemonEvent.RenderFinished(i, png, (p["tookMs"] as? JsonPrimitive)?.longOrNull ?: 0L) }
    }

    private fun failed(id: String?, error: JsonObject?): DaemonEvent? = id?.let {
        DaemonEvent.RenderFailed(
            id = it,
            kind = error?.str("kind") ?: "internal",
            message = error?.str(MESSAGE).orEmpty(),
            suggestion = error?.str("suggestion")
        )
    }

    /** Ergebnis von `compileSources` (`ok`, `compileError`, `fallback`). */
    fun compileOutcome(result: JsonElement?): DaemonCompileOutcome {
        val r = result as? JsonObject ?: return DaemonCompileOutcome.Fallback
        return when (r.str("result")) {
            "ok" -> DaemonCompileOutcome.Ok((r["durationMs"] as? JsonPrimitive)?.longOrNull ?: 0L)
            "compileError" -> DaemonCompileOutcome.Errors(
                (r["errors"] as? JsonArray).orEmpty().mapNotNull { e ->
                    (e as? JsonObject)?.let {
                        DaemonCompileError(it.str("file").orEmpty(), it.int("line"), it.int("column"), it.str(MESSAGE).orEmpty())
                    }
                }
            )
            else -> DaemonCompileOutcome.Fallback
        }
    }

    /** Ergebnis von `renderNow`. */
    fun renderQueued(result: JsonElement?): DaemonRenderQueued {
        val r = result as? JsonObject ?: return DaemonRenderQueued(emptyList(), emptyMap())
        val queued = (r["queued"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        val rejected = (r["rejected"] as? JsonArray).orEmpty().mapNotNull { e ->
            (e as? JsonObject)?.let { o -> o.str(ID)?.let { it to o.str("reason").orEmpty() } }
        }.toMap()
        return DaemonRenderQueued(queued, rejected)
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(key: String): Int = (this[key] as? JsonPrimitive)?.intOrNull ?: 0
}
