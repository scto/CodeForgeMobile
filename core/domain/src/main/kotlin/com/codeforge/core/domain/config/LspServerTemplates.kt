/**
 * Modul: :core:domain
 * @author Thomas Schmid
 *
 * Vorlagen der Einträge je Sprachserver (JSONC mit Kommentaren), wie sie eine Sprach-Suite bei der Installation in
 * lsp.json (wirksam) und workspace.json (als Kommentar) einträgt: `settings` mit allen wichtigen Schlüsseln der
 * VS-Code-Erweiterung des Servers, dazu `env`, `args` oder `initializationOptions`, wo sie etwas bewirken. Mögliche
 * Werte stehen als Kommentar daneben. Server ohne Vorlage bekommen einen leeren Eintrag.
 */
package com.codeforge.core.domain.config

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** Vorlage eines Servers: Kommentarzeile darüber und der Wert als JSONC-Text (letzte Zeile ohne Kommentar). */
data class LspServerTemplate(val comment: String, val value: String)

/** Vorlagen je Server-ID. */
object LspServerTemplates {
    private val LENIENT = Json { isLenient = true }

    private val RUST_LOG = """
        {
          "env": { "RUST_LOG": "warn" }   // error | warn | info | debug (Stufe der Suite-Einstellung hat Vorrang)
        }
    """.trimIndent()

    private val EMPTY = """
        {
          "args": [],   // zusätzliche Argumente für das Kommando
          "env": {}     // Umgebung, z. B. { "NODE_OPTIONS": "--max-old-space-size=768" }
        }
    """.trimIndent()

    private val TEMPLATES: Map<String, LspServerTemplate> = mapOf(
        "kotlin-lsp" to LspServerTemplate(
            "JetBrains Kotlin LSP (IntelliJ-Analyse, nur arm64)",
            """
                {
                  "env": { "KOTLIN_LSP_OPTS": "-Xmx1536m -XX:ReservedCodeCacheSize=256m" },
                  "settings": {
                    "intellij": {
                      "dataSharing": "none",                 // full | anonymous | none
                      "region": "europe",
                      "buildTool": "gradle",                 // null = automatisch, "" = kein Import
                      "completion": { "caseSensitivity": "firstLetter" },   // none | firstLetter | all
                      "jdkForSymbolResolution": "/data/data/com.codeforge.app/files/usr/lib/jvm/java-21-openjdk",
                      "workspace": { "reloadOnBuildFileSave": "always" },
                      "additionalJvmArgs": []
                    },
                    "jetbrains": {
                      "kotlin": {
                        "hints": {
                          "type": { "property": false, "variable": true, "function": { "return": false, "parameter": false } },
                          "lambda": { "return": true, "receivers": { "parameters": true } },
                          "parameters": true,
                          "call": { "chains": false }
                        }
                      }
                    }
                  }
                }
            """.trimIndent(),
        ),
        // Optionen laut kmp-lsp docs/features.md: nur indexingOptions; die Fähigkeiten (Hover, Vervollständigung,
        // Typ-Hinweise, Signaturhilfe, Umbenennen …) sind immer an und haben keine Schalter.
        "kmp-lsp" to LspServerTemplate(
            "kmp-lsp (Rust, schnell, wenig Speicher) – Fähigkeiten immer aktiv, einstellbar ist nur die Indexierung",
            """
                {
                  // "args": ["--stdio"],   // wie in der Zed-Vorlage des Autors; stdio ist ohnehin Standard
                  "env": {
                    "JDK_JAVA_OPTIONS": "-Xmx768m"   // JVM des Bibliotheks-Indexers (kmp-jar-indexer)
                    // "KMP_LSP_WORKSPACE_ROOT": "/pfad",    // fester Projektordner (sonst rootUri des Editors)
                    // "KMP_LSP_MAX_FILES": "20000",         // Obergrenze eager indexierter Dateien (Standard: alle)
                    // "KMP_LSP_PARSE_WORKERS": "2",         // parallele Parser (Standard: halbe Kernzahl) – weniger = weniger RAM
                    // "KMP_LSP_LOG_FILE": "/data/data/com.codeforge.app/files/home/kmp-lsp.log",   // DEBUG-Protokoll in Datei
                    // "KMP_LSP_KTFMT_JAR": "/pfad/ktfmt.jar"   // Formatierer (die Kotlin Suite setzt ihn auf ihr ktfmt)
                  },
                  "initializationOptions": {
                    "indexingOptions": {
                      "ignorePatterns": [],   // gitignore-Globs, z. B. "bazel-*", "build/**", "third-party/**"
                      "jarPaths": []          // JARs/AARs oder Ordner ohne Gradle-Cache, z. B. "<WORKSPACE>/build/libs" (zusätzlich zum Cache)
                      // "sourcePaths": ["buildSrc/src"]   // eigene Quellen/Stubs (Hover, Vervollständigung; nicht Umbenennen)
                    }
                  }
                  // Projektbezogen liest kmp-lsp außerdem <projekt>/workspace.json (JetBrains-Format, nicht .codeforge/):
                  // "sourcePaths", "jarPaths", "sourceJarPatterns" – dort schaltet "sourcePaths": [] die Bibliotheksquellen ab.
                }
            """.trimIndent(),
        ),
        "kotlin-language-server" to LspServerTemplate(
            "Kotlin Language Server (fwcd, JVM)",
            """
                {
                  "env": { "KOTLIN_LANGUAGE_SERVER_OPTS": "-Xmx1024m" },
                  "settings": {
                    "kotlin": {
                      "compiler": { "jvm": { "target": "17" } },
                      "indexing": { "enabled": true },
                      "completion": { "snippets": { "enabled": true } },
                      "diagnostics": { "enabled": true, "level": "hint", "debounceTime": 400 },   // level: error | warning | information | hint
                      "inlayHints": { "typeHints": true, "parameterHints": true, "chainedHints": true },   // wie Android Studio
                      "externalSources": { "useKlsScheme": true, "autoConvertToKotlin": false }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "jdtls" to LspServerTemplate(
            "Eclipse JDT LS (Java)",
            """
                {
                  "settings": {
                    "java": {
                      "import": { "gradle": { "enabled": true }, "maven": { "enabled": true } },
                      "configuration": { "updateBuildConfiguration": "automatic" },   // disabled | interactive | automatic
                      "maxConcurrentBuilds": 1,
                      "format": { "enabled": true, "insertSpaces": true, "tabSize": 4 },
                      "signatureHelp": { "enabled": true },
                      "inlayHints": { "parameterNames": { "enabled": "literals" } },   // none | literals | all
                      "referencesCodeLens": { "enabled": true },        // Code-Lens „n references“
                      "implementationsCodeLens": { "enabled": true },   // Code-Lens „n implementations“
                      "saveActions": { "organizeImports": false },
                      "completion": {
                        "importOrder": ["java", "javax", "android", "androidx", "com", "org"],
                        "favoriteStaticMembers": ["org.junit.Assert.*", "org.mockito.Mockito.*"]
                      }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "java-language-server" to LspServerTemplate(
            "java-language-server (Java, JVM)",
            """
                {
                  "settings": {
                    "java": {
                      "classPath": [],         // zusätzliche JARs
                      "externalDependencies": []   // z. B. "junit:junit:4.13.2"
                    }
                  }
                }
            """.trimIndent(),
        ),
        "lemminx" to LspServerTemplate(
            "LemMinX (XML): Vervollständigung, XSD/DTD/RelaxNG-Prüfung, Formatieren, Gliederung, Faltung, " +
                "Umbenennen, verknüpftes Bearbeiten, Code-Lens, Links",
            """
                {
                  "settings": {
                    "xml": {
                      "format": {
                        "enabled": true,
                        "maxLineWidth": 120,
                        "splitAttributes": "preserve",        // preserve | splitNewLine | alignWithFirstAttr
                        "splitAttributesIndentSize": 2,
                        "closingBracketNewLine": false,
                        "emptyElements": "ignore",            // ignore | collapse | expand
                        "spaceBeforeEmptyCloseTag": true,
                        "preserveEmptyContent": false,
                        "preservedNewlines": 2,
                        "joinCDATALines": false,
                        "joinCommentLines": false,
                        "joinContentLines": false,
                        "xsiSchemaLocationSplit": "onPair",   // none | onElement | onPair
                        "trimFinalNewlines": true,
                        "insertFinalNewline": true
                      },
                      "completion": {
                        "autoCloseTags": true,                // „<View>“ → „</View>“ automatisch
                        "autoCloseRemovesContent": true
                      },
                      "validation": {
                        "enabled": true,
                        "noGrammar": "ignore",                // ignore | hint | info | warning | error
                        "schema": { "enabled": "always" },    // always | never | onValidSchema
                        "namespaces": { "enabled": "always" },
                        "resolveExternalEntities": false,
                        "disallowDocTypeDecl": false
                      },
                      "symbols": { "enabled": true, "maxItemsComputed": 5000 },
                      "codeLens": { "enabled": true },        // z. B. Verwendungen von Grammatik-Elementen
                      "foldings": { "includeClosingTagInFold": false },
                      "preferences": { "quoteStyle": "double", "showSchemaDocumentationType": "all" },   // double | single
                      "linkedEditingEnabled": true,
                      "catalogs": [],                         // XML-Kataloge, z. B. "~/.codeforge/xml/catalog.xml"
                      "fileAssociations": [],                 // { "pattern": "**/res/layout/*.xml", "systemId": "…/layout.xsd" }
                      "server": { "workDir": "~/.lemminx" }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "gradle-language-server" to LspServerTemplate(
            "Gradle Language Server",
            """
                {
                  "settings": {
                    "gradleWrapperEnabled": true,   // Gradle-Wrapper des Projekts verwenden
                    "gradleVersion": null,          // feste Version, null = Wrapper
                    "gradleHome": null,
                    "gradleUserHome": null
                  }
                }
            """.trimIndent(),
        ),
        "groovy-language-server" to LspServerTemplate(
            "Groovy Language Server (Rust)",
            """
                {
                  "settings": {
                    "groovy": {
                      "classpath": [],          // zusätzliche JARs/Ordner
                      "java": { "home": null }  // JDK für die JDK-Klassen, null = JAVA_HOME bzw. java im PATH
                    }
                  }
                }
            """.trimIndent(),
        ),
        "properties-lsp" to LspServerTemplate("properties-lsp (CodeForge, Rust)", RUST_LOG),
        "aidl-lsp" to LspServerTemplate("aidl-lsp (CodeForge, Rust)", RUST_LOG),
        "log-lsp" to LspServerTemplate("log-lsp (CodeForge, Rust)", RUST_LOG),
        "smali-lsp" to LspServerTemplate("smali-lsp (surendrajat, Java)", EMPTY),
        "light-json-lsp" to LspServerTemplate("light-json-lsp (JSON, schnell)", EMPTY),
        "vscode-json-language-server" to LspServerTemplate(
            "VS Code JSON Language Server",
            """
                {
                  "settings": {
                    "json": {
                      "validate": { "enable": true },
                      "format": { "enable": true, "keepLines": false },
                      "schemas": [
                        { "fileMatch": ["package.json"], "url": "https://json.schemastore.org/package.json" },
                        { "fileMatch": ["google-services.json"], "url": "https://json.schemastore.org/google-services.json" }
                      ],
                      "schemaDownload": { "enable": true }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "yaml-language-server" to LspServerTemplate(
            "YAML Language Server",
            """
                {
                  "settings": {
                    "yaml": {
                      "validate": true,
                      "hover": true,
                      "completion": true,
                      "format": { "enable": true, "singleQuote": false, "bracketSpacing": true, "proseWrap": "preserve", "printWidth": 100 },   // proseWrap: preserve | always | never
                      "schemaStore": { "enable": true },
                      "schemas": {
                        "https://json.schemastore.org/github-workflow.json": ".github/workflows/*.{yml,yaml}"
                      },
                      "customTags": [],
                      "keyOrdering": false
                    }
                  }
                }
            """.trimIndent(),
        ),
        "taplo" to LspServerTemplate(
            "Taplo (TOML)",
            """
                {
                  "settings": {
                    "evenBetterToml": {
                      "formatter": { "alignEntries": false, "arrayTrailingComma": true, "columnWidth": 100, "reorderKeys": false },
                      "schema": { "enabled": true, "catalogs": ["https://www.schemastore.org/api/json/catalog.json"] }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "marksman" to LspServerTemplate(
            "marksman (Markdown) – weitere Einstellungen in .marksman.toml im Projekt",
            EMPTY,
        ),
        "vscode-markdown-language-server" to LspServerTemplate(
            "VS Code Markdown Language Server",
            """
                {
                  "settings": {
                    "markdown": {
                      "validate": { "enabled": true, "fileLinks": { "enabled": "warning" } },   // ignore | warning | error
                      "suggest": { "paths": { "enabled": true } },
                      "occurrencesHighlight": { "enabled": true }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "vscode-html-language-server" to LspServerTemplate(
            "VS Code HTML Language Server",
            """
                {
                  "settings": {
                    "html": {
                      "format": { "enable": true, "wrapLineLength": 120, "wrapAttributes": "auto", "indentInnerHtml": false },   // wrapAttributes: auto | force | force-aligned | aligned-multiple
                      "autoClosingTags": true,
                      "suggest": { "html5": true },
                      "validate": { "scripts": true, "styles": true },
                      "hover": { "documentation": true, "references": true }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "vscode-css-language-server" to LspServerTemplate(
            "VS Code CSS Language Server",
            """
                {
                  "settings": {
                    "css": { "validate": true, "lint": { "duplicateProperties": "warning", "zeroUnits": "ignore", "unknownProperties": "warning" } },   // ignore | warning | error
                    "scss": { "validate": true },
                    "less": { "validate": true }
                  }
                }
            """.trimIndent(),
        ),
        "typescript-language-server" to LspServerTemplate(
            "TypeScript/JavaScript Language Server",
            """
                {
                  "initializationOptions": {
                    "preferences": { "importModuleSpecifierPreference": "relative", "quotePreference": "single" }   // shortest | relative | non-relative; auto | single | double
                  },
                  "settings": {
                    "typescript": {
                      "inlayHints": {
                        "includeInlayParameterNameHints": "literals",   // none | literals | all
                        "includeInlayFunctionLikeReturnTypeHints": true,
                        "includeInlayVariableTypeHints": false
                      },
                      "format": { "semicolons": "ignore" }   // ignore | insert | remove
                    },
                    "javascript": { "inlayHints": { "includeInlayParameterNameHints": "literals" } }
                  }
                }
            """.trimIndent(),
        ),
        "vue-language-server" to LspServerTemplate(
            "Vue Language Server (Volar)",
            """
                {
                  "settings": {
                    "vue": {
                      "inlayHints": { "missingProps": true, "inlineHandlerLeading": false, "optionsWrapper": false },
                      "autoInsert": { "dotValue": true }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "svelte-language-server" to LspServerTemplate(
            "Svelte Language Server",
            """
                {
                  "settings": {
                    "svelte": {
                      "plugin": {
                        "svelte": { "format": { "enable": true }, "compilerWarnings": {} },
                        "css": { "enable": true },
                        "typescript": { "enable": true }
                      }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "astro-language-server" to LspServerTemplate("Astro Language Server", EMPTY),
        "clangd" to LspServerTemplate(
            "clangd (C/C++) – Suite-Einstellungen für Index, clang-tidy und Header gelten zusätzlich",
            """
                {
                  // weitere: "--background-index", "--clang-tidy", "--header-insertion=iwyu|never", "--function-arg-placeholders",
                  // "--all-scopes-completion", "-j=2", "--log=error", "--query-driver=/data/data/com.codeforge.app/files/usr/bin/*"
                  "args": ["--completion-style=detailed", "--pch-storage=memory"],   // completion-style: detailed | bundled
                  "initializationOptions": {
                    "fallbackFlags": [],          // Flags ohne compile_commands.json, z. B. "-std=c++17", "-Iinclude"
                    "clangdFileStatus": true      // Index-/Parse-Status je Datei melden
                    // "compilationDatabasePath": "build"   // Ordner mit compile_commands.json (sonst Suche aufwärts)
                  }
                }
            """.trimIndent(),
        ),
        "rust-analyzer" to LspServerTemplate(
            "rust-analyzer (Rust)",
            """
                {
                  "settings": {
                    "rust-analyzer": {
                      "check": { "command": "check" },   // check | clippy (Clippy muss installiert sein)
                      "cargo": { "buildScripts": { "enable": true }, "features": [] },   // features: "all" oder Liste
                      "procMacro": { "enable": true },
                      "inlayHints": { "typeHints": { "enable": true }, "parameterHints": { "enable": true }, "chainingHints": { "enable": false } },
                      "lens": { "enable": true, "run": { "enable": true }, "references": { "method": { "enable": false } } }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "gopls" to LspServerTemplate(
            "gopls (Go)",
            """
                {
                  "settings": {
                    "gopls": {
                      "staticcheck": true,
                      "gofumpt": false,
                      "usePlaceholders": true,
                      "codelenses": { "generate": true, "test": true, "tidy": true },
                      "hints": { "parameterNames": true, "assignVariableTypes": false }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "zls" to LspServerTemplate(
            "ZLS (Zig)",
            """
                {
                  "settings": { "zls": { "enable_inlay_hints": true, "enable_snippets": true, "warn_style": true, "enable_build_on_save": false } }
                }
            """.trimIndent(),
        ),
        "emmylua_ls" to LspServerTemplate("EmmyLua Analyzer (Lua) – weitere Einstellungen in .emmyrc.json im Projekt", EMPTY),
        "dart" to LspServerTemplate(
            "Dart Analysis Server (Dart, Flutter)",
            """
                {
                  "settings": {
                    "dart": { "lineLength": 100, "completeFunctionCalls": true, "showTodos": true, "enableSnippets": true, "documentation": "full" }   // documentation: none | summary | full
                  }
                }
            """.trimIndent(),
        ),
        "pyright" to LspServerTemplate(
            "Pyright (Python)",
            """
                {
                  "settings": {
                    "python": {
                      "analysis": {
                        "typeCheckingMode": "basic",           // off | basic | standard | strict
                        "diagnosticMode": "openFilesOnly",     // openFilesOnly | workspace
                        "autoImportCompletions": true,
                        "inlayHints": { "variableTypes": false, "functionReturnTypes": true }
                      }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "bash-language-server" to LspServerTemplate(
            "Bash Language Server",
            """
                {
                  "settings": {
                    "bashIde": {
                      "shellcheckPath": "shellcheck",
                      "shellcheckArguments": "",
                      "shfmt": { "path": "shfmt", "indentSize": 2 },
                      "explainshellEndpoint": ""
                    }
                  }
                }
            """.trimIndent(),
        ),
        "intelephense" to LspServerTemplate(
            "Intelephense (PHP)",
            """
                {
                  "settings": {
                    "intelephense": {
                      "environment": { "phpVersion": "8.5.1" },
                      "format": { "enable": true, "braces": "psr12" },   // psr12 | allman | k&r
                      "files": { "maxSize": 1000000 }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "sql-language-server" to LspServerTemplate(
            "SQL Language Server",
            """
                {
                  "settings": {
                    "sqlLanguageServer": {
                      "connections": [],   // { "name": "lokal", "adapter": "sqlite3", "filename": "app.db" }
                      "lint": { "rules": {} }
                    }
                  }
                }
            """.trimIndent(),
        ),
        "dockerfile-language-server" to LspServerTemplate(
            "Dockerfile Language Server",
            """
                {
                  "settings": { "docker": { "languageserver": { "formatter": { "ignoreMultilineInstructions": true } } } }
                }
            """.trimIndent(),
        ),
        "protols" to LspServerTemplate("protols (Protocol Buffers)", EMPTY),
    )

    /** Alle Server mit Vorlage. */
    val servers: Set<String> get() = TEMPLATES.keys

    /** Vorlage für [serverId] oder `null`. */
    fun forServer(serverId: String): LspServerTemplate? = TEMPLATES[serverId]

    /** Abschnitt `settings` der Vorlage von [serverId] als JSON (Kommentare entfernt) oder `null`. */
    fun settingsOf(serverId: String): JsonObject? = TEMPLATES[serverId]?.let { t ->
        runCatching { LENIENT.parseToJsonElement(IdeConfigParser.stripJsonc(t.value)).jsonObject["settings"] as? JsonObject }
            .getOrNull()
    }
}
