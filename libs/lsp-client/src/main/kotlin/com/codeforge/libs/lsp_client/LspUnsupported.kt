// Modul: :libs:lsp-client
package com.codeforge.libs.lsp_client

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** Erkennt Fehlerantworten „Methode nicht umgesetzt“ (MethodNotFound, NotImplementedError, UnsupportedOperationException). */
internal object LspUnsupported {
    private const val METHOD_NOT_FOUND = -32_601
    private val MARKERS = listOf("NotImplementedError", "not implemented", "UnsupportedOperationException", "Unsupported request")

    /** Ob [error] (das `error`-Objekt einer Antwort) eine nicht umgesetzte Methode meldet. */
    fun matches(error: JsonObject): Boolean {
        if ((error["code"] as? JsonPrimitive)?.intOrNull == METHOD_NOT_FOUND) return true
        val text = buildString {
            append((error["message"] as? JsonPrimitive)?.content.orEmpty())
            append(' ')
            append(error["data"]?.toString().orEmpty())
        }
        return MARKERS.any { text.contains(it, ignoreCase = true) }
    }

    /**
     * Merkt sich je Sitzung Methoden, die der Server trotz gemeldeter Fähigkeit nicht umsetzt (kotlin-language-server:
     * codeLens „not implemented“, documentLink UnsupportedOperationException) und fragt sie danach nicht mehr – sonst
     * füllt jede Bearbeitung das Server-Protokoll mit Stacktraces.
     */
    class Tracker {
        private val methods: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

        /** Sendet [method] (außer sie ist als nicht umgesetzt bekannt) und liefert `result`. */
        suspend fun request(connection: LspRpcConnection, method: String, params: JsonObject): JsonElement? {
            if (method in methods) return null
            val response = connection.sendRequest(method, params)
            (response["error"] as? JsonObject)?.takeIf(::matches)?.let { methods += method }
            return response["result"]
        }
    }
}
