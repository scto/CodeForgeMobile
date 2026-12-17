/**
 * Modul: :libs:lsp-client
 * @author Thomas Schmid
 */
package com.codeforge.libs.lsp_client

import com.codeforge.core.domain.model.LspDiagnostic
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement

/**
 * Pull-Diagnosen (LSP 3.17, `textDocument/diagnostic`) für Server ohne `publishDiagnostics`, z. B. JetBrains Kotlin LSP.
 * Je Dokument läuft höchstens eine Anfrage; eine neue Änderung bricht die alte ab (Entprellung [debounceMs]).
 * Antworten `unchanged` oder Fehler lassen die bisherige Anzeige stehen. Manche Server (JetBrains Kotlin LSP) antworten
 * direkt nach dem Öffnen noch leer und melden kein `workspace/diagnostic/refresh`; dafür fragt [schedule] mit
 * `retryWhenEmpty` nach den Wartezeiten [emptyRetryDelaysMs] erneut, solange das Ergebnis leer ist.
 */
internal class LspPullDiagnostics(
    private val scope: CoroutineScope,
    private val request: suspend (path: String) -> JsonElement?,
    private val publish: (path: String, diagnostics: List<LspDiagnostic>) -> Unit,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
    private val emptyRetryDelaysMs: List<Long> = DEFAULT_EMPTY_RETRIES_MS,
) {
    private val jobs = ConcurrentHashMap<String, Job>()

    /** Anzahl laufender Anfragen (Tests). */
    val pending: Int get() = jobs.size

    /**
     * Fragt die Diagnosen von [path] ab; ohne [immediate] erst nach [debounceMs] Ruhe. Mit [retryWhenEmpty] (nach dem
     * Öffnen) wird bei leerem Ergebnis nach [emptyRetryDelaysMs] erneut gefragt; eine Änderung bricht das ab.
     */
    fun schedule(path: String, immediate: Boolean = false, retryWhenEmpty: Boolean = false) {
        val job = scope.launch {
            if (!immediate) delay(debounceMs)
            val waits = ArrayDeque(if (retryWhenEmpty) emptyRetryDelaysMs else emptyList())
            var done = false
            while (!done) {
                val list = parseDocumentDiagnosticReport(runCatching { request(path) }.getOrNull())
                list?.let { publish(path, it) }
                done = !list.isNullOrEmpty() || waits.isEmpty()
                if (!done) delay(waits.removeFirst())
            }
        }
        jobs.put(path, job)?.cancel()
        job.invokeOnCompletion { jobs.remove(path, job) }
    }

    /** Fragt alle [paths] sofort neu ab (`workspace/diagnostic/refresh`). */
    fun refresh(paths: Collection<String>) = paths.toList().forEach { schedule(it, immediate = true) }

    /** Bricht die Anfrage für ein geschlossenes Dokument ab. */
    fun forget(path: String) {
        jobs.remove(path)?.cancel()
    }

    /** Bricht alle Anfragen ab (Server gestoppt). */
    fun clear() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
    }

    private companion object {
        const val DEFAULT_DEBOUNCE_MS = 400L
        val DEFAULT_EMPTY_RETRIES_MS = listOf(5_000L, 10_000L, 20_000L)
    }
}
