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
import kotlinx.serialization.json.JsonPrimitive

/** Welche der drei Dateien. */
enum class IdeConfigFileKind {
    /** Benutzer: `~/.codeforge/settings.json`. */
    SETTINGS,

    /** Sprachserver: `~/.codeforge/lsp.json`. */
    LSP,

    /** Workspace: `*.cfm-workspace` bzw. `<ordner>/.codeforge/workspace.json`. */
    WORKSPACE,

    /** Ordner eines Workspace: `<ordner>/.codeforge/workspace.json` (überschreibt die Workspace-Ebene). */
    FOLDER,
}

/** Was eine installierte Suite in die Dateien einträgt. */
data class SuiteConfigSource(
    val pluginId: String,
    val name: String,
    val settings: List<PluginSettingItem>,
    val lspServers: List<LspServerContribution>,
)

/** Ein Block: Objekt unter [path], Mitglieder als JSONC-Text, als Vorlage (Kommentar) oder wirksam. */
data class SuiteConfigBlock(val path: List<String>, val members: List<RawMember>, val commented: Boolean)

/**
 * Regeln für die Einträge:
 *
 * - **lsp.json:** je Sprachserver der Suite (auch die zur Wahl stehenden) ein wirksamer Eintrag aus
 *   [LspServerTemplates]: `settings` mit allen wichtigen Schlüsseln, `env`/`args`, mögliche Werte als Kommentar.
 * - **settings.json:** die Einstellungen der Suite mit Vorgabewerten, Titel und möglichen Werten unter `plugins` –
 *   als Kommentar, denn ein wirksamer Eintrag hätte Vorrang vor der Einstellungsseite der Suite. Entfernen der
 *   Kommentarzeichen macht ihn wirksam.
 * - **workspace.json** (geöffnetes Projekt): dieselben Vorlagen unter `plugins` und `lsp` für Werte nur dieses Projekts.
 *
 * Alle Blöcke sind markiert (`// >>> <plugin-id>` … `// <<< <plugin-id>`) und verschwinden beim Deinstallieren.
 */
object SuiteConfigEntries {
    /** Stand der Vorlagen; ältere Blöcke werden beim Abgleich ersetzt. */
    const val VERSION = 3

    /** Hinweis in der Blockmarke (mit Stand). */
    const val NOTE = "v$VERSION · von der Suite eingetragen, wird beim Deinstallieren entfernt"
    private const val PLUGINS = "plugins"
    private const val LSP = "lsp"
    private const val COMMENT_GAP = "   "
    private const val EMPTY_ENTRY = """{ "args": [], "env": {} }"""

    /** Blöcke von [source] für die Datei [kind]. */
    fun blocks(source: SuiteConfigSource, kind: IdeConfigFileKind): List<SuiteConfigBlock> = when (kind) {
        IdeConfigFileKind.LSP -> listOf(SuiteConfigBlock(emptyList(), lspMembers(source), commented = false))
        IdeConfigFileKind.SETTINGS -> listOf(SuiteConfigBlock(listOf(PLUGINS), pluginMembers(source), commented = true))
        IdeConfigFileKind.WORKSPACE, IdeConfigFileKind.FOLDER -> listOf(
            SuiteConfigBlock(listOf(PLUGINS), pluginMembers(source), commented = true),
            SuiteConfigBlock(listOf(LSP), lspMembers(source), commented = true),
        )
    }.filter { it.members.isNotEmpty() }

    /**
     * Gleicht [text] (Inhalt der Datei [kind]) ab: Blöcke von Plugins, die nicht mehr [installed] sind, werden entfernt,
     * Blöcke eines älteren Stands ersetzt; aktive [sources] ohne Block bekommen einen. `null`, wenn der Text kein
     * gültiges JSONC ist (dann nichts ändern).
     */
    fun sync(text: String, kind: IdeConfigFileKind, sources: List<SuiteConfigSource>, installed: Set<String>): String? {
        if (JsoncEdit.parse(text) == null) return null
        var out: String? = text
        JsoncEdit.blockOwners(text).filter { owner -> owner !in installed || isOutdated(text, owner) }
            .forEach { owner -> out = out?.let { JsoncEdit.removeBlock(it, owner) } }
        return sources.fold(out) { acc, source ->
            if (acc == null || JsoncEdit.hasBlock(acc, source.pluginId)) {
                acc
            } else {
                blocks(source, kind).fold<SuiteConfigBlock, String?>(acc) { cur, b ->
                    cur?.let { JsoncEdit.insertRawBlock(it, b.path, source.pluginId, NOTE, b.members, b.commented) }
                }
            }
        }
    }

    private fun isOutdated(text: String, owner: String): Boolean =
        JsoncEdit.blockHeader(text, owner)?.contains("· v$VERSION ·") != true

    // Alle Server der Suite (auch die gerade nicht gewählten), mit Vorlage oder leerem Eintrag.
    private fun lspMembers(source: SuiteConfigSource): List<RawMember> = source.lspServers.distinctBy { it.id }.map { server ->
        val template = LspServerTemplates.forServer(server.id)
        RawMember(
            key = server.id,
            value = template?.value ?: EMPTY_ENTRY,
            comment = template?.comment ?: server.label.ifBlank { server.id },
        )
    }

    // Einstellungen der Suite mit Vorgabe, je Zeile Titel und mögliche Werte als Kommentar.
    private fun pluginMembers(source: SuiteConfigSource): List<RawMember> {
        if (source.settings.isEmpty()) return emptyList()
        val lines = source.settings.map { item ->
            val options = item.options.takeIf { it.isNotEmpty() }?.joinToString(", ") { it.value }?.let { " – Werte: $it" }.orEmpty()
            "  \"${item.key}\": ${item.jsonDefault()},$COMMENT_GAP// ${item.title}$options"
        }
        return listOf(RawMember(source.pluginId, (listOf("{") + lines + "}").joinToString("\n"), source.name))
    }

    private fun PluginSettingItem.jsonDefault(): JsonElement = when (type) {
        PluginSettingType.BOOLEAN -> JsonPrimitive(default.toBooleanStrictOrNull() ?: false)
        PluginSettingType.NUMBER -> default.toIntOrNull()?.let(::JsonPrimitive) ?: JsonPrimitive(default)
        else -> JsonPrimitive(default)
    }
}
