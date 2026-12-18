/**
 * Modul: :core:domain
 * @author Thomas Schmid
 *
 * Einträge, die eine Sprach-Suite bei der Installation in settings.json, lsp.json und workspace.json bekommt, und das
 * Abgleichen dieser Dateien mit den installierten Suites (Einfügen bzw. Entfernen der markierten Blöcke).
 */
package com.codeforge.core.domain.config

import com.codeforge.core.domain.extension.LspServerContribution
import com.codeforge.core.domain.extension.PluginSettingItem
import com.codeforge.core.domain.extension.PluginSettingType
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/** Welche der drei Dateien. */
enum class IdeConfigFileKind { SETTINGS, LSP, WORKSPACE }

/** Was eine installierte Suite in die Dateien einträgt. */
data class SuiteConfigSource(
    val pluginId: String,
    val name: String,
    val settings: List<PluginSettingItem>,
    val lspServers: List<LspServerContribution>,
)

/** Ein Block: Objekt unter [path], Mitglieder, als Vorlage (Kommentar) oder wirksam. */
data class SuiteConfigBlock(val path: List<String>, val members: List<Pair<String, JsonElement>>, val commented: Boolean)

/**
 * Regeln für die Einträge:
 *
 * - **lsp.json:** je Sprachserver der Suite ein wirksamer Eintrag mit den `settings`, die der Server versteht
 *   (Startwerte aus [LspSettingsDefaults]); so lassen sie sich direkt anpassen.
 * - **settings.json:** die Einstellungen der Suite mit Vorgabewerten unter `plugins` – als Kommentar, denn ein
 *   wirksamer Eintrag hätte Vorrang vor der Einstellungsseite der Suite. Auskommentieren macht ihn wirksam.
 * - **workspace.json** (geöffnetes Projekt): dieselben Vorlagen unter `plugins` und `lsp` für Werte nur dieses Projekts.
 *
 * Alle Blöcke sind markiert (`// >>> <plugin-id>` … `// <<< <plugin-id>`) und verschwinden beim Deinstallieren.
 */
object SuiteConfigEntries {
    /** Hinweis in der Blockmarke. */
    const val NOTE = "von der Suite eingetragen, wird beim Deinstallieren entfernt"
    private const val PLUGINS = "plugins"
    private const val LSP = "lsp"
    private const val SETTINGS = "settings"

    /** Blöcke von [source] für die Datei [kind]. */
    fun blocks(source: SuiteConfigSource, kind: IdeConfigFileKind): List<SuiteConfigBlock> = when (kind) {
        IdeConfigFileKind.LSP -> listOf(SuiteConfigBlock(emptyList(), lspMembers(source), commented = false))
        IdeConfigFileKind.SETTINGS -> listOf(SuiteConfigBlock(listOf(PLUGINS), pluginMembers(source), commented = true))
        IdeConfigFileKind.WORKSPACE -> listOf(
            SuiteConfigBlock(listOf(PLUGINS), pluginMembers(source), commented = true),
            SuiteConfigBlock(listOf(LSP), lspMembers(source), commented = true),
        )
    }.filter { it.members.isNotEmpty() }

    /**
     * Gleicht [text] (Inhalt der Datei [kind]) ab: Blöcke von Plugins, die nicht mehr [installed] sind, werden entfernt;
     * aktive [sources] ohne Block bekommen einen. `null`, wenn der Text kein gültiges JSONC ist (dann nichts ändern).
     */
    fun sync(text: String, kind: IdeConfigFileKind, sources: List<SuiteConfigSource>, installed: Set<String>): String? {
        if (JsoncEdit.parse(text) == null) return null
        var out = text
        JsoncEdit.blockOwners(out).filter { it !in installed }.forEach { out = JsoncEdit.removeBlock(out, it) }
        for (source in sources) {
            if (JsoncEdit.hasBlock(out, source.pluginId)) continue
            for (block in blocks(source, kind)) {
                out = JsoncEdit.insertBlock(out, block.path, source.pluginId, NOTE, block.members, block.commented) ?: return null
            }
        }
        return out
    }

    private fun lspMembers(source: SuiteConfigSource): List<Pair<String, JsonElement>> =
        source.lspServers.map { server ->
            server.id to buildJsonObject {
                put(SETTINGS, LspSettingsDefaults.forServer(server.id) ?: JsonObject(emptyMap()))
            }
        }

    private fun pluginMembers(source: SuiteConfigSource): List<Pair<String, JsonElement>> {
        if (source.settings.isEmpty()) return emptyList()
        val values = buildJsonObject {
            source.settings.forEach { item -> put(item.key, item.jsonDefault()) }
        }
        return listOf(source.pluginId to values)
    }

    private fun PluginSettingItem.jsonDefault(): JsonElement = when (type) {
        PluginSettingType.BOOLEAN -> JsonPrimitive(default.toBooleanStrictOrNull() ?: false)
        PluginSettingType.NUMBER -> default.toIntOrNull()?.let(::JsonPrimitive) ?: JsonPrimitive(default)
        else -> JsonPrimitive(default)
    }

}
