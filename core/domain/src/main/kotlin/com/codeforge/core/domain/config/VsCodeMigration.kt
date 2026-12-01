// Modul: :core:domain
package com.codeforge.core.domain.config

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Ergebnis der Übernahme einer VS-Code-`settings.json`. */
data class VsCodeMigrationResult(
    /** Neue CodeForge-`settings.json` (bestehende zusammengeführt). */
    val settingsJson: String,
    /** Neue `lsp.json` (bestehende zusammengeführt). */
    val lspJson: String,
    /** Übernommene VS-Code-Schlüssel. */
    val mapped: List<String>,
    /** Nicht zuordenbare Schlüssel (stehen in settings.json unter `vscode`). */
    val unmapped: List<String>,
)

/**
 * Übernimmt eine VS-Code-`settings.json` in die CodeForge-Dateien:
 *
 * - Sprachserver-Abschnitte (`rust-analyzer.*`, `java.*`, `python.*`, `yaml.*`, `gopls`, `dart.*`, `clangd.*`, …) →
 *   `lsp.json` → `settings` des passenden Servers (als verschachteltes Objekt, wie `workspace/configuration` es liefert)
 * - Pfade (`java.jdt.ls.java.home`, `dart.flutterSdkPath`, `rust-analyzer.server.path`, `clangd.path`, …) →
 *   `tools.env`/`tools.path` bzw. Server-Kommando
 * - Editor (`editor.fontSize`, `editor.tabSize`, `editor.wordWrap`, `editor.formatOnSave`, `editor.minimap.enabled`,
 *   `editor.fontFamily`, `editor.lineNumbers`) → Abschnitt `editor`
 * - Alles andere → Abschnitt `vscode` (unverändert, zum Nachschlagen)
 */
object VsCodeMigration {
    private const val RUST_ANALYZER = "rust-analyzer"
    private const val PYRIGHT = "pyright"
    private const val GOPLS = "gopls"
    private const val TS_SERVER = "typescript-language-server"
    private const val CLANGD = "clangd"
    private const val COMMAND = "command"
    private const val WORD_WRAP = "wordWrap"
    private const val LINE_NUMBERS = "lineNumbers"
    private const val OFF = "off"

    // VS-Code-Präfix → Server-ID in CodeForge
    private val SERVER_PREFIXES = mapOf(
        RUST_ANALYZER to RUST_ANALYZER,
        "java" to "jdtls",
        "python" to PYRIGHT,
        PYRIGHT to PYRIGHT,
        "ruff" to "ruff",
        "yaml" to "yaml-language-server",
        GOPLS to GOPLS,
        "go" to GOPLS,
        "dart" to "dart",
        "kotlin" to "kotlin-language-server",
        "typescript" to TS_SERVER,
        "javascript" to TS_SERVER,
        "json" to "vscode-json-language-server",
        "html" to "vscode-html-language-server",
        "css" to "vscode-css-language-server",
        "xml" to "lemminx",
        "bashIde" to "bash-language-server",
        "evenBetterToml" to "taplo",
        CLANGD to CLANGD,
        "cmake" to "neocmakelsp",
    )

    // VS-Code-Schlüssel → Abschnitt editor (Wert unverändert)
    private val EDITOR_KEYS = mapOf(
        "editor.fontSize" to "fontSize",
        "editor.tabSize" to "tabSize",
        "editor.fontFamily" to "fontFamily",
        "editor.formatOnSave" to "formatOnSave",
        "editor.minimap.enabled" to "minimap",
        "editor.stickyScroll.enabled" to "stickyScroll",
    )

    // VS-Code-Schlüssel mit "on"/"off" → Ja/Nein
    private val EDITOR_SWITCHES = mapOf("editor.wordWrap" to WORD_WRAP, "editor.lineNumbers" to LINE_NUMBERS)

    private val PRETTY = kotlinx.serialization.json.Json {
        prettyPrint = true
        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
        prettyPrintIndent = "  "
    }

    /**
     * Wandelt [vscode] (JSONC) um und führt mit [currentSettings]/[currentLsp] (CodeForge-Dateien, dürfen leer sein)
     * zusammen. Wirft [IllegalArgumentException], wenn [vscode] kein JSON-Objekt ist.
     */
    fun migrate(vscode: String, currentSettings: String = "", currentLsp: String = ""): VsCodeMigrationResult {
        val src = requireNotNull(IdeConfigParser.parseObject(vscode)) { "Keine gültige VS-Code-settings.json" }
        val acc = Accumulator()
        src.forEach { (key, value) -> acc.take(key, value) }
        val settings = deepMerge(IdeConfigParser.parseObject(currentSettings) ?: JsonObject(emptyMap()), acc.settings())
        val lsp = deepMerge(IdeConfigParser.parseObject(currentLsp) ?: JsonObject(emptyMap()), acc.lsp())
        return VsCodeMigrationResult(pretty(settings), pretty(lsp), acc.mapped, acc.unmapped)
    }

    private class Accumulator {
        val mapped = mutableListOf<String>()
        val unmapped = mutableListOf<String>()
        private val editor = linkedMapOf<String, JsonElement>()
        private val env = linkedMapOf<String, JsonElement>()
        private val path = mutableListOf<String>()
        private val toolPaths = linkedMapOf<String, JsonElement>()
        private val lspSettings = linkedMapOf<String, JsonObject>()
        private val lspCommand = linkedMapOf<String, JsonArray>()
        private val lspArgs = linkedMapOf<String, JsonArray>()
        private val rest = linkedMapOf<String, JsonElement>()

        fun take(key: String, value: JsonElement) {
            if (takeSpecial(key, value) || takeEditor(key, value) || takeServer(key, value)) {
                mapped += key
            } else {
                unmapped += key
                rest[key] = value
            }
        }

        private fun takeSpecial(key: String, value: JsonElement): Boolean {
            val text = (value as? JsonPrimitive)?.content
            when (key) {
                "java.jdt.ls.java.home", "java.home" -> text?.let { env["JAVA_HOME"] = JsonPrimitive(it) }
                "dart.flutterSdkPath" -> text?.let { env["FLUTTER_ROOT"] = JsonPrimitive(it); path += "$it/bin" }
                "dart.sdkPath" -> text?.let { path += "$it/bin" }
                "python.defaultInterpreterPath", "python.pythonPath" -> text?.let { toolPaths["python3"] = JsonPrimitive(it) }
                "$RUST_ANALYZER.server.path" -> text?.let { lspCommand[RUST_ANALYZER] = JsonArray(listOf(JsonPrimitive(it))) }
                "$CLANGD.path" -> text?.let { lspCommand[CLANGD] = JsonArray(listOf(JsonPrimitive(it))) }
                "$CLANGD.arguments" -> (value as? JsonArray)?.let { lspArgs[CLANGD] = it }
                "go.goroot" -> text?.let { env["GOROOT"] = JsonPrimitive(it) }
                else -> return false
            }
            return true
        }

        private fun takeEditor(key: String, value: JsonElement): Boolean {
            val plain = EDITOR_KEYS[key]
            val switch = EDITOR_SWITCHES[key]
            when {
                plain != null -> editor[plain] = value
                switch != null -> editor[switch] = JsonPrimitive((value as? JsonPrimitive)?.content != OFF)
            }
            return plain != null || switch != null
        }

        private fun takeServer(key: String, value: JsonElement): Boolean {
            val prefix = key.substringBefore('.')
            val server = SERVER_PREFIXES[prefix] ?: return false
            val nested = key.split('.').reversed().fold(value) { inner, part -> JsonObject(mapOf(part to inner)) } as JsonObject
            lspSettings[server] = deepMerge(lspSettings[server] ?: JsonObject(emptyMap()), nested)
            return true
        }

        fun settings(): JsonObject = buildJsonObject {
            if (editor.isNotEmpty()) put("editor", JsonObject(editor))
            tools()?.let { put("tools", it) }
            if (rest.isNotEmpty()) put("vscode", JsonObject(rest))
        }

        private fun tools(): JsonObject? = buildJsonObject {
            if (toolPaths.isNotEmpty()) put("paths", JsonObject(toolPaths))
            if (env.isNotEmpty()) put("env", JsonObject(env))
            if (path.isNotEmpty()) put("path", JsonArray(path.distinct().map(::JsonPrimitive)))
        }.takeIf { it.isNotEmpty() }

        fun lsp(): JsonObject = JsonObject(
            (lspSettings.keys + lspCommand.keys + lspArgs.keys).associateWith { id ->
                buildJsonObject {
                    lspCommand[id]?.let { put(COMMAND, it) }
                    lspArgs[id]?.let { put("args", it) }
                    lspSettings[id]?.let { put("settings", it) }
                }
            }
        )
    }

    /** JSON mit Einrückung (2 Leerzeichen). */
    fun pretty(o: JsonElement): String = PRETTY.encodeToString(JsonElement.serializer(), o) + "\n"
}
