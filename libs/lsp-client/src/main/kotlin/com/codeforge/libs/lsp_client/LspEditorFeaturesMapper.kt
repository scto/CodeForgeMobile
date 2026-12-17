/**
 * Modul: :libs:lsp-client
 * @author Thomas Schmid
 *
 * JSON → Modelle für Hervorhebungen, Code-Lens, Dokument-Links und verknüpftes Bearbeiten.
 */
package com.codeforge.libs.lsp_client

import com.codeforge.core.domain.model.LspCodeLens
import com.codeforge.core.domain.model.LspDocumentHighlight
import com.codeforge.core.domain.model.LspDocumentLink
import com.codeforge.core.domain.model.LspLinkedEditing
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** `DocumentHighlight[]`; Art 3 (Write) wird als schreibender Zugriff markiert. */
internal fun parseDocumentHighlights(result: JsonElement?): List<LspDocumentHighlight> =
    (result as? JsonArray).orEmpty().mapNotNull { e ->
        val obj = e as? JsonObject ?: return@mapNotNull null
        val range = parseRange(obj[KEY_RANGE]) ?: return@mapNotNull null
        LspDocumentHighlight(range, write = (obj["kind"] as? JsonPrimitive)?.intOrNull == HIGHLIGHT_WRITE)
    }

/** Eine `CodeLens`; ohne Befehl (noch nicht aufgelöst) bleibt der Titel leer. */
internal fun parseCodeLens(element: JsonElement?): LspCodeLens? {
    val obj = element as? JsonObject ?: return null
    val range = parseRange(obj[KEY_RANGE]) ?: return null
    val command = obj["command"] as? JsonObject
    return LspCodeLens(
        range = range,
        title = (command?.get("title") as? JsonPrimitive)?.contentOrNull.orEmpty(),
        command = (command?.get("command") as? JsonPrimitive)?.contentOrNull,
        argumentsJson = command?.get("arguments")?.toString(),
    )
}

/** `CodeLens[]`. */
internal fun parseCodeLenses(result: JsonElement?): List<LspCodeLens> =
    (result as? JsonArray).orEmpty().mapNotNull(::parseCodeLens)

/** `DocumentLink[]`. */
internal fun parseDocumentLinks(result: JsonElement?): List<LspDocumentLink> =
    (result as? JsonArray).orEmpty().mapNotNull { e ->
        val obj = e as? JsonObject ?: return@mapNotNull null
        val range = parseRange(obj[KEY_RANGE]) ?: return@mapNotNull null
        LspDocumentLink(
            range,
            (obj["target"] as? JsonPrimitive)?.contentOrNull,
            (obj["tooltip"] as? JsonPrimitive)?.contentOrNull,
        )
    }

/** `LinkedEditingRanges` oder `null`, wenn es an der Stelle nichts gemeinsam zu bearbeiten gibt. */
internal fun parseLinkedEditing(result: JsonElement?): LspLinkedEditing? {
    val obj = result as? JsonObject ?: return null
    val ranges = (obj["ranges"] as? JsonArray).orEmpty().mapNotNull(::parseRange)
    return if (ranges.size < 2) null else LspLinkedEditing(ranges, (obj["wordPattern"] as? JsonPrimitive)?.contentOrNull)
}

private const val HIGHLIGHT_WRITE = 3

private const val KEY_RANGE = "range"
