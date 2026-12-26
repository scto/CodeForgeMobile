/**
 * Modul: :libs:lsp-client
 * @author Thomas Schmid
 *
 * JSON für Workspace-Ordner und beobachtete Dateien (ausgelagert aus [LspServerSession]).
 */
@file:Suppress("StringLiteralDuplication") // JSON-Schlüssel des LSP-Protokolls wiederholen sich naturgemäß.

package com.codeforge.libs.lsp_client

import java.io.File
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** `workspaceFolders` mit dem Projektordner als einzigem Ordner. */
internal fun workspaceFoldersJson(rootPath: String, extra: List<String> = emptyList()): JsonArray = buildJsonArray {
    (listOf(rootPath) + extra).distinct().forEach { path ->
        add(buildJsonObject {
            put("uri", fileUri(path))
            put("name", File(path).name)
        })
    }
}

/** Parameter von `workspace/didChangeWatchedFiles`: Pfad → Art (1 angelegt, 2 geändert, 3 gelöscht). */
internal fun watchedFilesParams(changes: List<Pair<String, Int>>): JsonObject = buildJsonObject {
    put("changes", buildJsonArray {
        changes.forEach { (path, type) ->
            add(buildJsonObject {
                put("uri", fileUri(path))
                put("type", type)
            })
        }
    })
}

/** Fähigkeiten des Clients für `initialize` (ausgelagert, damit die Sitzungsklasse überschaubar bleibt). */
@Suppress("LongMethod")
internal fun clientCapabilities(): JsonObject = buildJsonObject {
    put("textDocument", buildJsonObject {
        put("synchronization", buildJsonObject {
            put("dynamicRegistration", true)
            put("willSave", false)
            put("willSaveWaitUntil", false)
            put("didSave", false)
        })
        put("completion", buildJsonObject {
            put("dynamicRegistration", true)
            put("completionItem", buildJsonObject {
                put("snippetSupport", true)
            })
        })
        // Pull-Diagnosen (LSP 3.17): z. B. JetBrains Kotlin LSP meldet Fehler nur auf Anfrage.
        put("diagnostic", buildJsonObject {
            put("dynamicRegistration", false)
            put("relatedDocumentSupport", false)
        })
        put("hover", buildJsonObject {
            put("contentFormat", buildJsonArray {
                add(JsonPrimitive("markdown"))
                add(JsonPrimitive("plaintext"))
            })
        })
        put("codeAction", buildJsonObject {
            put("dynamicRegistration", true)
            put("codeActionLiteralSupport", buildJsonObject {
                put("codeActionKind", buildJsonObject {
                    put("valueSet", buildJsonArray {
                        add(JsonPrimitive(""))
                        add(JsonPrimitive("quickfix"))
                        add(JsonPrimitive("refactor"))
                        add(JsonPrimitive("refactor.extract"))
                        add(JsonPrimitive("refactor.inline"))
                        add(JsonPrimitive("refactor.rewrite"))
                        add(JsonPrimitive("source"))
                        add(JsonPrimitive("source.organizeImports"))
                    })
                })
            })
        })
        put("rename", buildJsonObject {
            put("dynamicRegistration", true)
            put("prepareSupport", true)
        })
        put("documentHighlight", buildJsonObject { put("dynamicRegistration", false) })
        put("codeLens", buildJsonObject { put("dynamicRegistration", false) })
        put("documentLink", buildJsonObject {
            put("dynamicRegistration", false)
            put("tooltipSupport", true)
        })
        put("linkedEditingRange", buildJsonObject { put("dynamicRegistration", false) })
        put("documentSymbol", buildJsonObject {
            put("hierarchicalDocumentSymbolSupport", true)
        })
        put("definition", buildJsonObject {
            put("dynamicRegistration", true)
        })
        put("references", buildJsonObject {
            put("dynamicRegistration", true)
        })
        put("foldingRange", buildJsonObject {
            put("lineFoldingOnly", true)
        })
        put("semanticTokens", semanticTokensCapability())
        put("inlayHint", buildJsonObject {
            put("dynamicRegistration", false)
            // Tooltip, Ziele und Änderungen darf der Server erst beim Antippen liefern (inlayHint/resolve).
            put("resolveSupport", buildJsonObject {
                put("properties", JsonArray(listOf("tooltip", "textEdits", "label.tooltip", "label.location", "label.command").map(::JsonPrimitive)))
            })
        })
    })
    // Ein einziger "workspace"-Block: ein zweiter put() überschreibt den ersten (früher gingen so
    // configuration/didChangeConfiguration verloren).
    put("workspace", buildJsonObject {
        put("configuration", true)
        // Server darf neue Inlay-Hints anstoßen (z. B. nach der Indizierung): workspace/inlayHint/refresh.
        put("inlayHint", buildJsonObject { put("refreshSupport", true) })
        put("semanticTokens", buildJsonObject { put("refreshSupport", true) })
        put("didChangeConfiguration", buildJsonObject { put("dynamicRegistration", false) })
        put("workspaceFolders", true)
        // Dateiänderungen von außen (Terminal, Git, Agent) meldet der Projektindex.
        put("didChangeWatchedFiles", buildJsonObject { put("dynamicRegistration", true) })
        put("applyEdit", true)
        put("executeCommand", buildJsonObject { put("dynamicRegistration", false) })
        put("fileOperations", buildJsonObject {
            put("dynamicRegistration", false)
            put("willRename", true)
            put("didRename", true)
        })
        put("workspaceEdit", buildJsonObject {
            put("documentChanges", true)
            put("resourceOperations", buildJsonArray {
                add(JsonPrimitive("create"))
                add(JsonPrimitive("rename"))
                add(JsonPrimitive("delete"))
            })
        })
    })
}

private fun fileUri(path: String): String = "file://$path"

// Färbung nach Bedeutung: nur `full` (ohne Delta), relative Positionen; Standard-Arten und -Modifikatoren aus LSP 3.17
// (Server dürfen eigene ergänzen, maßgeblich ist die Legende des Servers).
private fun semanticTokensCapability(): JsonObject = buildJsonObject {
    put("dynamicRegistration", false)
    put("requests", buildJsonObject {
        put("full", true)
        put("range", false)
    })
    put("tokenTypes", JsonArray(SEMANTIC_TOKEN_TYPES.map(::JsonPrimitive)))
    put("tokenModifiers", JsonArray(SEMANTIC_TOKEN_MODIFIERS.map(::JsonPrimitive)))
    put("formats", JsonArray(listOf(JsonPrimitive("relative"))))
    put("overlappingTokenSupport", false)
    put("multilineTokenSupport", false)
}

private val SEMANTIC_TOKEN_TYPES = listOf(
    "namespace", "type", "class", "enum", "interface", "struct", "typeParameter", "parameter", "variable", "property",
    "enumMember", "event", "function", "method", "macro", "keyword", "modifier", "comment", "string", "number",
    "regexp", "operator", "decorator",
)
private val SEMANTIC_TOKEN_MODIFIERS = listOf(
    "declaration", "definition", "readonly", "static", "deprecated", "abstract", "async", "modification",
    "documentation", "defaultLibrary",
)
