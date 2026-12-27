/*
 * Modul: :libs:lsp-client
 * @author Thomas Schmid
 *
 * Zusätzliche Editor-Anfragen einer Sitzung: Hervorhebungen, verknüpftes Bearbeiten, Dokument-Links und Code-Lens.
 */
package com.codeforge.libs.lsp_client

import com.codeforge.core.domain.model.LspCodeLens
import com.codeforge.core.domain.model.LspDocumentHighlight
import com.codeforge.core.domain.model.LspDocumentLink
import com.codeforge.core.domain.model.LspLinkedEditing
import com.codeforge.core.domain.model.LspPosition
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** `textDocument/documentHighlight` an [position]. */
suspend fun LspServerSession.requestDocumentHighlights(
    path: String,
    position: LspPosition,
): Result<List<LspDocumentHighlight>> = runCatching { parseDocumentHighlights(positionRequest("textDocument/documentHighlight", path, position)) }

/** `textDocument/linkedEditingRange` an [position]. */
suspend fun LspServerSession.requestLinkedEditingRanges(
    path: String,
    position: LspPosition,
): Result<LspLinkedEditing?> = runCatching { parseLinkedEditing(positionRequest("textDocument/linkedEditingRange", path, position)) }

/** `textDocument/documentLink`. */
suspend fun LspServerSession.requestDocumentLinks(path: String): Result<List<LspDocumentLink>> =
    runCatching { parseDocumentLinks(documentRequest("textDocument/documentLink", path)) }

/**
 * `textDocument/codeLens`; mit [resolve] wird jede Lens ohne Befehl über `codeLens/resolve` nachgeladen (erst dann
 * hat sie einen Titel). Nicht auflösbare Linsen entfallen.
 */
suspend fun LspServerSession.requestCodeLenses(path: String, resolve: Boolean): Result<List<LspCodeLens>> = runCatching {
    val raw = (documentRequest("textDocument/codeLens", path) as? JsonArray).orEmpty()
    raw.mapNotNull { element ->
        val lens = parseCodeLens(element) ?: return@mapNotNull null
        if (lens.command != null || !resolve) return@mapNotNull lens.takeIf { it.title.isNotBlank() }
        val resolved = runCatching { rawRequest("codeLens/resolve", element as JsonObject) }.getOrNull()
        parseCodeLens(resolved)?.takeIf { it.title.isNotBlank() }
    }
}

/** Semantic Tokens des ganzen Dokuments (`textDocument/semanticTokens/full`), dekodiert mit der Legende des Servers. */
suspend fun LspServerSession.requestSemanticTokens(path: String): Result<List<com.codeforge.core.domain.model.LspSemanticToken>> =
    runCatching {
        val caps = serverCapabilities.value ?: return@runCatching emptyList()
        com.codeforge.core.domain.model.SemanticTokenDecoder.decode(
            parseSemanticTokenData(documentRequest("textDocument/semanticTokens/full", path)),
            caps.semanticTokenTypes,
            caps.semanticTokenModifiers,
        )
    }

/** `textDocument/prepareCallHierarchy` an [position]. */
suspend fun LspServerSession.prepareCallHierarchy(
    path: String,
    position: LspPosition,
): Result<List<com.codeforge.core.domain.model.LspCallHierarchyItem>> = runCatching {
    (positionRequest("textDocument/prepareCallHierarchy", path, position) as? JsonArray).orEmpty()
        .mapNotNull { parseCallHierarchyItem(it) }
}

/** `callHierarchy/incomingCalls` bzw. `outgoingCalls` für [item] ([incoming] wählt die Richtung). */
suspend fun LspServerSession.callHierarchyCalls(
    item: com.codeforge.core.domain.model.LspCallHierarchyItem,
    incoming: Boolean,
): Result<List<com.codeforge.core.domain.model.LspCallHierarchyCall>> = runCatching {
    val params = kotlinx.serialization.json.buildJsonObject {
        put("item", kotlinx.serialization.json.Json.parseToJsonElement(item.raw))
    }
    val method = if (incoming) "callHierarchy/incomingCalls" else "callHierarchy/outgoingCalls"
    parseCallHierarchyCalls(rawRequest(method, params), if (incoming) "from" else "to")
}
