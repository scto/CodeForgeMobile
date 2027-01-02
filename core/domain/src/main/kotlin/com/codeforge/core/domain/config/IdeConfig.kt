// Modul: :core:domain
package com.codeforge.core.domain.config

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Konfiguration in Textdateien, wie bei VS Code und Zed:
 *
 * - `~/.codeforge/settings.json` – Benutzer: `editor`, `plugins`, `tools`, `lsp` (Sprachserver), `workbench`
 * - `<projekt>/.codeforge/settings.json` – Workspace (wie `.vscode/settings.json`): dieselben Abschnitte, mit Vorrang;
 *   bei einer Workspace-Datei (`*.cfm-workspace`, wie `.code-workspace`) deren Abschnitt `settings`
 * - `<ordner>/.codeforge/settings.json` – Ordner-Ebene für Dateien darin
 *
 * Kommentare (`//`, `/* */`) und abschließende Kommas sind erlaubt (JSONC). Rangfolge:
 * Vorgabe < Plugin-Einstellungsseite < Benutzer < Workspace < Ordner. Frühere `lsp.json`/`workspace.json` werden beim
 * Lesen übernommen ([ConfigMigration]).
 */
data class IdeConfig(
    /** Plugin-ID → Einstellungsschlüssel → Wert (wie `contributes.settings`). */
    val plugins: Map<String, Map<String, String>> = emptyMap(),
    /** Server-ID oder Plugin-ID → Überschreibungen. */
    val lsp: Map<String, LspConfig> = emptyMap(),
    /** Programmname → absoluter Pfad (z. B. `"java": "/…/bin/java"`); ersetzt das erste Element von Kommandos. */
    val toolPaths: Map<String, String> = emptyMap(),
    /** Zusätzliche Umgebung für Sprachserver und Werkzeuge. */
    val toolEnv: Map<String, String> = emptyMap(),
    /** Ordner, die dem PATH von Sprachservern und Werkzeugen vorangestellt werden. */
    val extraPath: List<String> = emptyList(),
    /** Editor-Einstellungen der App (`editor.fontSize`, `tabSize`, `wordWrap`, `formatOnSave`, …). */
    val editor: Map<String, String> = emptyMap(),
    /** Anordnung der Werkbank (Abschnitt `workbench`: Layout-Vorlage, Rail-Reihenfolge, ausgeblendete Ansichten). */
    val workbench: WorkbenchLayoutConfig = WorkbenchLayoutConfig(),
    /**
     * Zusätzliche Wurzelordner des Workspace (Multi-Root, Abschnitt `folders` in workspace.json; relativ zum Projekt
     * oder absolut). Erscheinen im Dateibaum und als `workspaceFolders` der Sprachserver.
     */
    val folders: List<String> = emptyList(),
    /** Lesefehler je Datei (für die Anzeige). */
    val errors: List<String> = emptyList(),
)

/** Überschreibungen für einen Sprachserver: zuerst nach Server-ID, sonst nach Plugin-ID. */
fun IdeConfig.lspFor(serverId: String, pluginId: String?): LspConfig? = lsp[serverId] ?: pluginId?.let { lsp[it] }

/** [other] (z. B. workspace.json) überschreibt diese Konfiguration. */
fun IdeConfig.mergedWith(other: IdeConfig): IdeConfig = IdeConfig(
    plugins = (plugins.keys + other.plugins.keys).associateWith { plugins[it].orEmpty() + other.plugins[it].orEmpty() },
    lsp = (lsp.keys + other.lsp.keys).associateWith { k ->
        val a = lsp[k]
        val b = other.lsp[k]
        when {
            a == null -> b ?: LspConfig()
            b == null -> a
            else -> a.mergedWith(b)
        }
    },
    toolPaths = toolPaths + other.toolPaths,
    toolEnv = toolEnv + other.toolEnv,
    extraPath = other.extraPath + extraPath,
    editor = editor + other.editor,
    workbench = workbench.mergedWith(other.workbench),
    folders = (folders + other.folders).distinct(),
    errors = errors + other.errors,
)

/** Überschreibungen eines Sprachservers (`lsp.json` bzw. Abschnitt `lsp`). JSON-Werte als Text. */
data class LspConfig(
    /** `false` = Server nicht starten. */
    val enabled: Boolean? = null,
    /** Ersetzt das Kommando des Plugins (Platzhalter wie im Manifest). */
    val command: List<String>? = null,
    /** Zusätzliche Argumente hinter dem Kommando. */
    val args: List<String> = emptyList(),
    val env: Map<String, String> = emptyMap(),
    /** `initializationOptions` für `initialize` (JSON). */
    val initializationOptions: String? = null,
    /** Antwort auf `workspace/configuration` und Inhalt von `workspace/didChangeConfiguration` (JSON-Objekt). */
    val settings: String? = null,
)

/** [other] überschreibt diese Werte (Objekte werden zusammengeführt). */
fun LspConfig.mergedWith(other: LspConfig) = LspConfig(
    enabled = other.enabled ?: enabled,
    command = other.command ?: command,
    args = other.args.ifEmpty { args },
    env = env + other.env,
    initializationOptions = mergeJson(initializationOptions, other.initializationOptions),
    settings = mergeJson(settings, other.settings),
)

/** Gelesene Konfiguration samt Dateipfaden. */
interface IdeConfigRepository {
    /** Wirksame Konfiguration (global + Projekt). Ändert sich, wenn eine der Dateien gespeichert wird. */
    val config: StateFlow<IdeConfig>

    /** `~/.codeforge/settings.json`. */
    val settingsFile: String


    /** Workspace-Einstellungen: `*.cfm-workspace` oder `<projekt>/.codeforge/settings.json`; ohne Projekt `null`. */
    fun workspaceFile(): String?

    /** Legt [path] mit einer kommentierten Vorlage an, falls die Datei fehlt; liefert den Pfad. */
    suspend fun ensureFile(path: String): String

    /** Dateien sofort neu lesen. */
    suspend fun reload()

    /** Werte für [pluginId] aus den Dateien (überschreiben die Plugin-Einstellungsseite). */
    fun pluginValues(pluginId: String): Map<String, String> = config.value.plugins[pluginId].orEmpty()

    /**
     * Konfiguration für eine Datei oder einen Ordner [path] (Ordner-Ebene wie in VS Code): wie [config], zusätzlich
     * überschrieben von jeder `.codeforge/settings.json` in Unterordnern des Projekts zwischen Wurzel und [path]
     * (die nähere gewinnt). `null` oder ein Pfad außerhalb des Projekts liefern [config].
     */
    fun configFor(path: String?): IdeConfig = config.value
}

/** Liest settings.json, lsp.json und workspace.json (JSONC). */
object IdeConfigParser {
    private const val ZED_LSP = "lsp"
    private const val SETTINGS_KEY = "settings"
    private const val FOLDERS_KEY = "folders"
    private val ZED_ROOT_KEYS = setOf(ZED_LSP, "languages", "file_types", "\$schema")
    private val TRAILING_COMMA = Regex(""",(\s*[}\]])""")

    /**
     * settings.json (Benutzer, Workspace, Ordner) bzw. Workspace-Datei: Abschnitte `plugins`, `lsp`, `tools`, `editor`,
     * `workbench`, `folders`. Eine Workspace-Datei darf die Einstellungen wie VS Code unter `settings` führen.
     */
    fun parseSettings(text: String, source: String): IdeConfig {
        val top = parseObject(text) ?: return IdeConfig(errors = listOf("$source: kein gültiges JSON-Objekt"))
        val nested = (top[SETTINGS_KEY] as? JsonObject)?.takeIf { top.containsKey(FOLDERS_KEY) }
        val root = nested?.let { JsonObject(top + it) } ?: top
        val tools = root["tools"] as? JsonObject
        return IdeConfig(
            plugins = (root["plugins"] as? JsonObject)?.mapNotNull { (id, v) ->
                (v as? JsonObject)?.let { o -> id to o.mapNotNull { (k, x) -> scalar(x)?.let { k to it } }.toMap() }
            }?.toMap().orEmpty(),
            lsp = (root["lsp"] as? JsonObject)?.let(::parseLspSection).orEmpty(),
            toolPaths = (tools?.get("paths") as? JsonObject)?.mapNotNull { (k, v) -> scalar(v)?.let { k to it } }?.toMap().orEmpty(),
            toolEnv = (tools?.get("env") as? JsonObject)?.mapNotNull { (k, v) -> scalar(v)?.let { k to it } }?.toMap().orEmpty(),
            extraPath = strings(tools?.get("path")),
            editor = (root["editor"] as? JsonObject)?.mapNotNull { (k, v) -> scalar(v)?.let { k to it } }?.toMap().orEmpty(),
            workbench = WorkbenchLayout.parse(root["workbench"] as? JsonObject),
            folders = strings(root[FOLDERS_KEY]) + (root[FOLDERS_KEY] as? JsonArray).orEmpty()
                .mapNotNull { ((it as? JsonObject)?.get("path") as? JsonPrimitive)?.content },
        )
    }

    /**
     * lsp.json: Objekt Server-ID → Einstellungen. Eine ganze Zed-settings.json (`{"languages": …, "lsp": {…}}`) wird
     * ebenfalls gelesen: dann gilt nur ihr Abschnitt `lsp`.
     */
    fun parseLsp(text: String, source: String): IdeConfig {
        val root = parseObject(text) ?: return IdeConfig(errors = listOf("$source: kein gültiges JSON-Objekt"))
        val section = (root[ZED_LSP] as? JsonObject)?.takeIf { root.keys.all { it in ZED_ROOT_KEYS } } ?: root
        return IdeConfig(lsp = parseLspSection(section))
    }

    // Einträge wie in VS Code/CodeForge (`command`, `args`, `env`) oder wie in Zed
    // (`binary: { path, arguments, env }`, `initialization_options`); die CodeForge-Schlüssel haben Vorrang.
    private fun parseLspSection(o: JsonObject): Map<String, LspConfig> = o.mapNotNull { (id, v) ->
        val s = v as? JsonObject ?: return@mapNotNull null
        val binary = s["binary"] as? JsonObject
        val zedCommand = (binary?.get("path") as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }?.let(::listOf)
        id to LspConfig(
            enabled = (s["enabled"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull(),
            command = (s["command"] as? JsonArray)?.let(::strings)?.takeIf { it.isNotEmpty() } ?: zedCommand,
            args = strings(s["args"] ?: s["arguments"] ?: binary?.get("arguments")),
            env = envOf(binary?.get("env")) + envOf(s["env"]),
            initializationOptions = (s["initializationOptions"] ?: s["initialization_options"])
                ?.takeIf { it !is JsonNull }
                ?.toString(),
            settings = (s["settings"] as? JsonObject)?.toString(),
        )
    }.toMap()

    private fun envOf(e: JsonElement?): Map<String, String> =
        (e as? JsonObject)?.mapNotNull { (k, x) -> scalar(x)?.let { k to it } }?.toMap().orEmpty()

    /** JSONC → Objekt: Kommentare und abschließende Kommas entfernen; `null` bei Fehlern. */
    fun parseObject(text: String): JsonObject? = runCatching {
        kotlinx.serialization.json.Json.parseToJsonElement(stripJsonc(text)) as? JsonObject
    }.getOrNull()

    /** Entfernt `//`- und `/* */`-Kommentare außerhalb von Zeichenketten sowie Kommas vor `}`/`]`. */
    fun stripJsonc(text: String): String {
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            i = when {
                text[i] == '"' -> copyString(text, i, out)
                text.startsWith("//", i) -> text.indexOf('\n', i).let { if (it < 0) text.length else it }
                text.startsWith("/*", i) -> text.indexOf("*/", i + 2).let { if (it < 0) text.length else it + 2 }
                else -> out.append(text[i]).let { i + 1 }
            }
        }
        return out.toString().replace(TRAILING_COMMA, "$1")
    }

    // Zeichenkette ab [start] (öffnendes Anführungszeichen) unverändert kopieren; liefert die Position danach.
    private fun copyString(text: String, start: Int, out: StringBuilder): Int {
        var i = start + 1
        while (i < text.length && text[i] != '"') i += if (text[i] == '\\') 2 else 1
        val end = minOf(i + 1, text.length)
        out.append(text, start, end)
        return end
    }

    private fun scalar(e: JsonElement?): String? = when (e) {
        is JsonPrimitive -> e.content
        is JsonArray, is JsonObject -> e.toString()
        else -> null
    }

    private fun strings(e: JsonElement?): List<String> = (e as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
}

/** Öffentlich für Plugins/Resolver: wie [mergeJson] – zwei JSON-Objekte (als Text), [override] gewinnt. */
fun mergeJsonObjects(base: String?, override: String?): String? = mergeJson(base, override)

/** Führt zwei JSON-Objekte (als Text) zusammen; [b] gewinnt. Kein Objekt → [b] ?: [a]. */
internal fun mergeJson(a: String?, b: String?): String? {
    if (a == null || b == null) return b ?: a
    val oa = IdeConfigParser.parseObject(a) ?: return b
    val ob = IdeConfigParser.parseObject(b) ?: return b
    return deepMerge(oa, ob).toString()
}

/** Tiefe Zusammenführung zweier Objekte; [b] gewinnt. */
fun deepMerge(a: JsonObject, b: JsonObject): JsonObject = JsonObject(
    (a.keys + b.keys).associateWith { k ->
        val x = a[k]
        val y = b[k]
        if (x is JsonObject && y is JsonObject) deepMerge(x, y) else y ?: x!!
    }
)

/** Abschnitt [section] (Punkte trennen Ebenen, z. B. `rust-analyzer.cargo`) aus den LSP-`settings`; `null` = fehlt. */
fun lspSettingsSection(settings: String?, section: String?): JsonElement? {
    val root = settings?.let(IdeConfigParser::parseObject)
    // Zuerst als ganzer Schlüssel (VS Code: "rust-analyzer.cargo.features"), dann Ebene für Ebene.
    return when {
        root == null || section.isNullOrBlank() -> root
        root[section] != null -> root[section]
        else -> section.split('.').fold<String, JsonElement?>(root) { cur, part -> (cur as? JsonObject)?.get(part) }
    }
}
