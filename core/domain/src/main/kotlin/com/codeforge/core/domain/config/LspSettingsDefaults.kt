/**
 * Modul: :core:domain
 * @author Thomas Schmid
 *
 * Startwerte für den Abschnitt `settings` je Sprachserver (Antwort auf `workspace/configuration`). Die Werte entsprechen
 * den Vorgaben der Server bzw. ihrer VS-Code-Erweiterungen; abweichend sind nur Code-Lens und verknüpftes Bearbeiten
 * eingeschaltet, damit der Editor alle Fähigkeiten nutzen kann. Grundlage für die Einträge der Suites und den grafischen Konfig-Editor.
 */
package com.codeforge.core.domain.config

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** Bekannte `settings` je Server-ID. */
object LspSettingsDefaults {
    private val RAW: Map<String, String> = mapOf(
        "jdtls" to """
            {"java":{"format":{"enabled":true},"signatureHelp":{"enabled":true},
            "inlayHints":{"parameterNames":{"enabled":"literals"}},"referencesCodeLens":{"enabled":true},
            "implementationsCodeLens":{"enabled":true},"configuration":{"updateBuildConfiguration":"interactive"}}}
        """.trimIndent(),
        "kotlin-language-server" to """
            {"kotlin":{"indexing":{"enabled":true},"completion":{"snippets":{"enabled":true}},
            "scripts":{"enabled":false,"buildScriptsEnabled":false},
            "diagnostics":{"enabled":true,"debounceTime":250},
            "inlayHints":{"typeHints":true,"parameterHints":true,"chainedHints":true}}}
        """.trimIndent(),
        "lemminx" to """
            {"xml":{"format":{"enabled":true,"maxLineWidth":100,"splitAttributes":"preserve",
            "emptyElements":"ignore","preserveEmptyContent":false,"preservedNewlines":2},
            "completion":{"autoCloseTags":true},"validation":{"enabled":true,"noGrammar":"hint",
            "schema":{"enabled":"always"}},"symbols":{"enabled":true},"codeLens":{"enabled":true},
            "linkedEditingEnabled":true,"catalogs":[],"fileAssociations":[]}}
        """.trimIndent(),
        "yaml-language-server" to """
            {"yaml":{"validate":true,"hover":true,"completion":true,
            "format":{"enable":true,"singleQuote":false,"proseWrap":"preserve","printWidth":80},
            "schemaStore":{"enable":true},"schemas":{},"customTags":[]}}
        """.trimIndent(),
        "vscode-json-language-server" to """
            {"json":{"validate":{"enable":true},"format":{"enable":true},"schemas":[]}}
        """.trimIndent(),
        "vscode-html-language-server" to """
            {"html":{"format":{"enable":true,"wrapLineLength":120,
            "wrapAttributes":"auto"},"autoClosingTags":true,"suggest":{"html5":true}}}
        """.trimIndent(),
        "vscode-css-language-server" to """
            {"css":{"validate":true},"scss":{"validate":true},"less":{"validate":true}}
        """.trimIndent(),
        "typescript-language-server" to """
            {"typescript":{"inlayHints":{"includeInlayParameterNameHints":"none",
            "includeInlayFunctionLikeReturnTypeHints":false,"includeInlayVariableTypeHints":false}},
            "javascript":{"inlayHints":{"includeInlayParameterNameHints":"none"}}}
        """.trimIndent(),
        "rust-analyzer" to """
            {"rust-analyzer":{"check":{"command":"check"},"cargo":{"buildScripts":{"enable":true}},
            "procMacro":{"enable":true},"inlayHints":{"typeHints":{"enable":true},"parameterHints":{"enable":true},
            "chainingHints":{"enable":true}},"lens":{"enable":true}}}
        """.trimIndent(),
        "gopls" to """
            {"gopls":{"staticcheck":false,"gofumpt":false,
            "codelenses":{"generate":true,"test":false,"tidy":true},"hints":{}}}
        """.trimIndent(),
        "pyright" to """
            {"python":{"analysis":{"typeCheckingMode":"standard","diagnosticMode":"openFilesOnly",
            "autoImportCompletions":true}}}
        """.trimIndent(),
        "bash-language-server" to """
            {"bashIde":{"shellcheckPath":"shellcheck","shellcheckArguments":"",
            "shfmt":{"path":"shfmt"}}}
        """.trimIndent(),
        "intelephense" to """
            {"intelephense":{"format":{"enable":true},"files":{"maxSize":1000000}}}
        """.trimIndent(),
        "taplo" to """
            {"evenBetterToml":{"formatter":{"alignEntries":false,"arrayTrailingComma":true,"columnWidth":80},
            "schema":{"enabled":true}}}
        """.trimIndent(),
        "zls" to """
            {"zls":{"enable_inlay_hints":true,"enable_snippets":true,"warn_style":false}}
        """.trimIndent(),
        "dart" to """
            {"dart":{"lineLength":80,"completeFunctionCalls":false,"showTodos":false,"enableSnippets":true}}
        """.trimIndent(),
        "dockerfile-language-server" to """
            {"docker":{"languageserver":{"formatter":{"ignoreMultilineInstructions":false}}}}
        """.trimIndent(),
        "vue-language-server" to """
            {"vue":{"inlayHints":{"missingProps":false,"inlineHandlerLeading":false}}}
        """.trimIndent(),
        "svelte-language-server" to """
            {"svelte":{"plugin":{"svelte":{"format":{"enable":true}}}}}
        """.trimIndent(),
    )

    private val parsed: Map<String, JsonObject> by lazy {
        RAW.mapValues { (_, v) -> Json.parseToJsonElement(v) as JsonObject }
    }

    /** Alle Server mit bekannten Einstellungen. */
    val servers: Set<String> get() = RAW.keys

    /** `settings` für [serverId] oder `null`, wenn der Server keine bekannten Einstellungen hat. */
    fun forServer(serverId: String): JsonObject? = parsed[serverId]
}
