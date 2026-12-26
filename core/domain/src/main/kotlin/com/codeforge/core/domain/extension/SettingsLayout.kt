/**
 * Modul: :core:domain
 * @author Thomas Schmid
 *
 * Plugin-API 6: `hasSettings` im Manifest beschreibt den Einstellungsbildschirm, den die App für ein Plugin aus
 * Compose-Bausteinen baut. Deklarative Plugins bringen keinen Compose-Code mit; sie sagen hier nur, welche Abschnitte
 * es gibt und welche Einstellungen (`contributes.settings`) zu welchem Abschnitt gehören.
 *
 * ```json
 * "hasSettings": {
 *   "type": "languageSuite",
 *   "lsp": { "server": "kmp-lsp", "features": ["completion", "diagnostics", "hover"], "settings": ["heapMb"] },
 *   "formatter": { "id": "ktfmt", "settings": ["style", "maxWidth"] },
 *   "languageFiles": true,
 *   "commands": true
 * }
 * ```
 */
package com.codeforge.core.domain.extension

import com.codeforge.core.domain.model.LspFeature

/** Art des Einstellungsbildschirms. */
enum class SettingsLayoutType(val id: String) {
    /** Sprach-Suite: Abschnitte Sprachserver, Formatierer, Sprachdateien, Befehlspalette. */
    LANGUAGE_SUITE("languageSuite");

    /** Suche nach der ID aus dem Manifest. */
    companion object {
        /** Typ zur [id] oder `null`. */
        fun fromId(id: String): SettingsLayoutType? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Abschnitt „Sprachserver“: [server] ist die ID eines eigenen `lspServers`-Eintrags, [features] die Fähigkeiten, die der
 * Server bietet (je ein Schalter), [settings] die Schlüssel aus `contributes.settings`, die hier erscheinen.
 */
data class LspSettingsSection(val server: String, val features: List<LspFeature>, val settings: List<String> = emptyList())

/** Abschnitt „Formatierer“: [id] eines eigenen `formatters`-Eintrags und die zugehörigen Einstellungs-[settings]. */
data class FormatterSettingsSection(val id: String, val settings: List<String> = emptyList())

/** Layout aus `hasSettings` (siehe Dateikopf). Einstellungen ohne Abschnitt erscheinen unter „Allgemein“. */
data class SettingsLayout(
    val type: SettingsLayoutType,
    val lsp: LspSettingsSection? = null,
    val formatter: FormatterSettingsSection? = null,
    /** Abschnitt mit Grammatiken, Snippets, TextMate-Dateien, Tree-sitter-Queries und Bibliotheksstatus. */
    val languageFiles: Boolean = false,
    /** Abschnitt mit den Befehlen für die Befehlspalette. */
    val commands: Boolean = false
) {
    /** Einstellungsschlüssel, die einem Abschnitt zugeordnet sind. */
    val assignedSettings: Set<String> get() = lsp?.settings.orEmpty().toSet() + formatter?.settings.orEmpty()
}

/** Namen der Fähigkeiten in `hasSettings.lsp.features` (camelCase) ↔ [LspFeature]. */
object LspFeatureNames {
    /** Manifest-Name → Fähigkeit. */
    val BY_NAME: Map<String, LspFeature> = mapOf(
        "completion" to LspFeature.COMPLETION,
        "diagnostics" to LspFeature.DIAGNOSTICS,
        "hover" to LspFeature.HOVER,
        "signatureHelp" to LspFeature.SIGNATURE_HELP,
        "codeActions" to LspFeature.CODE_ACTIONS,
        "formatting" to LspFeature.FORMATTING,
        "inlayHints" to LspFeature.INLAY_HINTS,
        "navigation" to LspFeature.NAVIGATION,
        "rename" to LspFeature.RENAME,
        "highlights" to LspFeature.HIGHLIGHTS,
        "linkedEditing" to LspFeature.LINKED_EDITING,
        "codeLens" to LspFeature.CODE_LENS,
        "documentLinks" to LspFeature.DOCUMENT_LINKS,
        "semanticTokens" to LspFeature.SEMANTIC_TOKENS,
    )
}

/**
 * Liest `hasSettings` aus [obj] und prüft es gegen die Beiträge [contributes] desselben Manifests (Server, Formatierer
 * und Einstellungsschlüssel müssen existieren).
 */
internal object SettingsLayoutParser {
    fun parse(obj: kotlinx.serialization.json.JsonObject, contributes: Contributes): SettingsLayout {
        fun str(o: kotlinx.serialization.json.JsonObject, key: String): String? =
            (o[key] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content

        fun list(o: kotlinx.serialization.json.JsonObject, key: String): List<String> =
            (o[key] as? kotlinx.serialization.json.JsonArray).orEmpty().mapNotNull {
                (it as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { p -> p.isString }?.content
            }

        fun flag(key: String): Boolean = (obj[key] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"

        val typeId = requireNotNull(str(obj, "type")) { "hasSettings: 'type' fehlt" }
        val type = requireNotNull(SettingsLayoutType.fromId(typeId)) {
            "hasSettings: unbekannter Typ '$typeId' (${SettingsLayoutType.entries.joinToString { it.id }})"
        }
        val keys = contributes.settings?.items.orEmpty().map { it.key }.toSet()

        val lsp = (obj["lsp"] as? kotlinx.serialization.json.JsonObject)?.let { o ->
            val server = requireNotNull(str(o, "server")) { "hasSettings.lsp: 'server' fehlt" }
            require(contributes.lspServers.any { it.id == server }) { "hasSettings.lsp: Server '$server' fehlt in lspServers" }
            val features = list(o, "features").map { n ->
                requireNotNull(LspFeatureNames.BY_NAME[n]) {
                    "hasSettings.lsp: unbekannte Fähigkeit '$n' (${LspFeatureNames.BY_NAME.keys.joinToString()})"
                }
            }.distinct()
            LspSettingsSection(server, features, list(o, "settings"))
        }
        val formatter = (obj["formatter"] as? kotlinx.serialization.json.JsonObject)?.let { o ->
            val id = requireNotNull(str(o, "id")) { "hasSettings.formatter: 'id' fehlt" }
            require(contributes.formatters.any { it.id == id }) { "hasSettings.formatter: '$id' fehlt in formatters" }
            FormatterSettingsSection(id, list(o, "settings"))
        }
        val layout = SettingsLayout(type, lsp, formatter, flag("languageFiles"), flag("commands"))
        val unknown = layout.assignedSettings - keys
        require(unknown.isEmpty()) { "hasSettings: Einstellungen ${unknown.joinToString()} fehlen in contributes.settings" }
        return layout
    }
}
