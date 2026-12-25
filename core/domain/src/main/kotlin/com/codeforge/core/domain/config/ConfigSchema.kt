/**
 * Modul: :core:domain
 * @author Thomas Schmid
 *
 * Beschreibung aller Einstellungen der drei Konfigurationsdateien für den grafischen Editor (wie die Einstellungs-
 * oberfläche von VS Code): Editor- und Werkzeug-Einstellungen, die Einstellungen der installierten Plugins und je
 * Sprachserver Schalter, Argumente, Umgebung und die bekannten `settings`. Die Datei enthält nur, was vom Vorgabewert
 * abweicht; Zurücksetzen entfernt den Eintrag.
 */
package com.codeforge.core.domain.config

import com.codeforge.core.domain.extension.LspServerContribution
import com.codeforge.core.domain.extension.PluginSettingItem
import com.codeforge.core.domain.extension.PluginSettingType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

/** Art des Werts und damit des Bedienelements. */
enum class ConfigValueType { BOOLEAN, NUMBER, TEXT, CHOICE, JSON }

/** Auswahlmöglichkeit einer [ConfigValueType.CHOICE]-Einstellung. */
data class ConfigOption(val value: String, val label: String)

/** Art einer Gruppe; Titel für [EDITOR] und [TOOLS] setzt die Oberfläche (übersetzt). */
enum class ConfigGroupKind { EDITOR, TOOLS, PLUGIN, SERVER }

/** Gruppe der Einstellungen (Abschnitt in der Oberfläche). */
data class ConfigGroup(val kind: ConfigGroupKind, val id: String, val title: String = "")

/** Eine Einstellung: Pfad in der Datei, Bedienelement, Vorgabe. [title] leer = aus dem Pfad ableiten. */
data class ConfigSettingDef(
    val path: List<String>,
    val group: ConfigGroup,
    val type: ConfigValueType,
    val default: JsonElement? = null,
    val title: String = "",
    val description: String = "",
    val options: List<ConfigOption> = emptyList(),
) {
    /** Eindeutige ID (Pfad mit `/`). */
    val id: String get() = path.joinToString("/")

    /** Pfad ohne die Gruppenteile, für einen abgeleiteten Titel (`format.enabled`). */
    val localKey: String get() = path.drop(groupDepth).joinToString(".")

    // Wie viele Pfadteile die Gruppe ausmachen (z. B. plugins.<id> oder <server>.settings).
    private val groupDepth: Int
        get() = when (group.kind) {
            ConfigGroupKind.EDITOR, ConfigGroupKind.TOOLS -> 1
            ConfigGroupKind.PLUGIN -> 2
            ConfigGroupKind.SERVER -> path.indexOf(group.id) + if (path.getOrNull(path.indexOf(group.id) + 1) == SETTINGS) 2 else 1
        }

    private companion object {
        const val SETTINGS = "settings"
    }
}

/** Eingaben für das Schema: Plugins mit Einstellungen und Sprachserver. */
data class ConfigSchemaInput(
    val plugins: List<SuiteConfigSource> = emptyList(),
    val servers: List<LspServerContribution> = emptyList(),
)

/** Baut das Schema einer Datei und liest bzw. wandelt Werte. */
object ConfigSchema {
    private const val EDITOR = "editor"
    private const val TOOLS = "tools"
    private const val PLUGINS = "plugins"
    private const val SETTINGS = "settings"
    private val LENIENT = Json { isLenient = true }

    /** Alle Einstellungen der Datei [kind]. */
    fun build(kind: IdeConfigFileKind, input: ConfigSchemaInput): List<ConfigSettingDef> = when (kind) {
        IdeConfigFileKind.SETTINGS -> editor() + tools() + plugins(input.plugins)
        IdeConfigFileKind.LSP -> servers(input.servers, prefix = emptyList())
        IdeConfigFileKind.WORKSPACE, IdeConfigFileKind.FOLDER ->
            editor() + tools() + plugins(input.plugins) + servers(input.servers, listOf("lsp"))
    }

    /** Wert von [def] in [text] (nur wenn er dort steht) oder `null`. */
    fun read(text: String, def: ConfigSettingDef): JsonElement? =
        JsoncEdit.valueText(text, def.path)?.let { raw ->
            runCatching { LENIENT.parseToJsonElement(IdeConfigParser.stripJsonc(raw)) }.getOrNull()
        }

    /** Eingabe [raw] aus der Oberfläche als Wert für [type]; `null` bei ungültiger Eingabe. */
    fun parseInput(type: ConfigValueType, raw: String): JsonElement? = when (type) {
        ConfigValueType.BOOLEAN -> raw.trim().toBooleanStrictOrNull()?.let(::JsonPrimitive)
        ConfigValueType.NUMBER -> raw.trim().toLongOrNull()?.let(::JsonPrimitive) ?: raw.trim().toDoubleOrNull()?.let(::JsonPrimitive)
        ConfigValueType.TEXT, ConfigValueType.CHOICE -> JsonPrimitive(raw)
        ConfigValueType.JSON -> runCatching { LENIENT.parseToJsonElement(IdeConfigParser.stripJsonc(raw)) }.getOrNull()
    }

    /** Anzeige-Text eines Werts (Zeichenketten ohne Anführungszeichen). */
    fun display(value: JsonElement?): String = when (value) {
        null, JsonNull -> ""
        is JsonPrimitive -> value.content
        else -> value.toString()
    }

    /** Wahrheitswert von [value] oder [fallback]. */
    fun bool(value: JsonElement?, fallback: Boolean): Boolean = (value as? JsonPrimitive)?.booleanOrNull ?: fallback

    private fun editor(): List<ConfigSettingDef> {
        val g = ConfigGroup(ConfigGroupKind.EDITOR, EDITOR)
        // Gleiche Tabelle wie Datei-Vorlage und Übernahme in die App (EditorConfigKeys).
        return EditorConfigKeys.ALL.map { entry ->
            val default = runCatching { LENIENT.parseToJsonElement(entry.default) }.getOrDefault(JsonPrimitive(entry.default))
            ConfigSettingDef(
                path = listOf(EDITOR, entry.key),
                group = g,
                type = when (entry.type) {
                    EditorKeyType.BOOLEAN -> ConfigValueType.BOOLEAN
                    EditorKeyType.NUMBER -> ConfigValueType.NUMBER
                    EditorKeyType.TEXT -> ConfigValueType.TEXT
                    EditorKeyType.CHOICE -> ConfigValueType.CHOICE
                },
                default = default,
                title = entry.title,
                description = entry.range?.let { "${it.first}–${it.last}" }.orEmpty(),
                options = entry.options.map { ConfigOption(it, it) },
            )
        }
    }

    private fun tools(): List<ConfigSettingDef> {
        val g = ConfigGroup(ConfigGroupKind.TOOLS, TOOLS)
        return listOf(
            ConfigSettingDef(listOf(TOOLS, "paths"), g, ConfigValueType.JSON, JsonObject(emptyMap())),
            ConfigSettingDef(listOf(TOOLS, "env"), g, ConfigValueType.JSON, JsonObject(emptyMap())),
            ConfigSettingDef(listOf(TOOLS, "path"), g, ConfigValueType.JSON, JsonArray(emptyList())),
        )
    }

    private fun plugins(plugins: List<SuiteConfigSource>): List<ConfigSettingDef> = plugins.flatMap { p ->
        val g = ConfigGroup(ConfigGroupKind.PLUGIN, p.pluginId, p.name)
        p.settings.map { item -> pluginDef(p.pluginId, item, g) }
    }

    private fun pluginDef(pluginId: String, item: PluginSettingItem, g: ConfigGroup): ConfigSettingDef {
        val type = when (item.type) {
            PluginSettingType.BOOLEAN -> ConfigValueType.BOOLEAN
            PluginSettingType.NUMBER -> ConfigValueType.NUMBER
            PluginSettingType.CHOICE -> ConfigValueType.CHOICE
            PluginSettingType.TEXT -> ConfigValueType.TEXT
        }
        return ConfigSettingDef(
            path = listOf(PLUGINS, pluginId, item.key),
            group = g,
            type = type,
            default = parseInput(type, item.default) ?: JsonPrimitive(item.default),
            title = item.title,
            description = item.description,
            options = item.options.map { ConfigOption(it.value, it.label) },
        )
    }

    private fun servers(servers: List<LspServerContribution>, prefix: List<String>): List<ConfigSettingDef> =
        servers.distinctBy { it.id }.flatMap { s ->
            val g = ConfigGroup(ConfigGroupKind.SERVER, s.id, s.label.ifBlank { s.id })
            val base = prefix + s.id
            listOf(
                ConfigSettingDef(base + "enabled", g, ConfigValueType.BOOLEAN, JsonPrimitive(true)),
                ConfigSettingDef(base + "args", g, ConfigValueType.JSON, JsonArray(emptyList())),
                ConfigSettingDef(base + "env", g, ConfigValueType.JSON, JsonObject(emptyMap())),
                ConfigSettingDef(base + "initializationOptions", g, ConfigValueType.JSON, JsonObject(emptyMap())),
            ) + leaves(LspServerTemplates.settingsOf(s.id) ?: LspSettingsDefaults.forServer(s.id), base + SETTINGS, g)
        }

    // Blätter der bekannten `settings`: Wahrheitswerte, Zahlen, Text; Listen und Objekte als JSON.
    private fun leaves(obj: JsonObject?, path: List<String>, g: ConfigGroup): List<ConfigSettingDef> =
        obj?.flatMap { (key, value) ->
            val p = path + key
            when (value) {
                is JsonObject -> if (value.isEmpty()) listOf(ConfigSettingDef(p, g, ConfigValueType.JSON, value)) else leaves(value, p, g)
                is JsonArray -> listOf(ConfigSettingDef(p, g, ConfigValueType.JSON, value))
                is JsonPrimitive -> listOf(ConfigSettingDef(p, g, primitiveType(value), value))
            }
        }.orEmpty()

    private fun primitiveType(v: JsonPrimitive): ConfigValueType = when {
        v.isString -> ConfigValueType.TEXT
        v.booleanOrNull != null -> ConfigValueType.BOOLEAN
        v.intOrNull != null || v.content.toDoubleOrNull() != null -> ConfigValueType.NUMBER
        else -> ConfigValueType.TEXT
    }

}
