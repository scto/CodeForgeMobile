/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.extension

import com.codeforge.core.domain.config.JsoncEdit
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Werkbank-Stil aus `contributes.workbenchStyles` (Plugin-Basis-Plan, Phase 3b): bündelt Farbschema, Icons, Editor
 * und Rail, damit ein Plugin die ganze App z. B. wie VS Code oder Android Studio aussehen lassen kann.
 *
 * ```jsonc
 * "workbenchStyles": [{
 *   "id": "android-studio", "label": "Android Studio",
 *   "settings": { "theme.colorScheme": "darcula", "editor.fontSize": 13, "editor.indentGuides": true },
 *   "workbench": { "rail": ["files", "git", "search"], "hidden": ["agent"] }
 * }]
 * ```
 *
 * @property id eindeutig je Plugin.
 * @property label Anzeigename.
 * @property description kurze Beschreibung; leer = keine.
 * @property settings Schlüssel der App-Einstellungen (wie `cfm.settings`, z. B. `editor.fontSize`) → Wert. Ein
 *   Farbschema oder Icon-Theme ohne `ext:` meint eines desselben Plugins.
 * @property rail Reihenfolge der Rail; `null` = nicht ändern.
 * @property hidden ausgeblendete Rail-Einträge; `null` = nicht ändern.
 */
data class WorkbenchStyleContribution(
    val id: String,
    val label: String,
    val description: String = "",
    val settings: Map<String, String> = emptyMap(),
    val rail: List<String>? = null,
    val hidden: Set<String>? = null,
)

/** Stil eines aktiven Plugins mit aufgelösten Schlüsseln, bereit zum Anwenden. */
data class ExtensionWorkbenchStyle(
    val pluginId: String,
    val styleId: String,
    val label: String,
    val description: String = "",
    val settings: Map<String, String> = emptyMap(),
    val rail: List<String>? = null,
    val hidden: Set<String>? = null,
) {
    /** Eindeutiger Schlüssel (`ext:<pluginId>/<styleId>`), so steht er in `settings.json → workbench.style`. */
    val key: String get() = ExtensionColorTheme.keyOf(pluginId, styleId)
}

/** Werkbank-Stile der aktiven Plugins anzeigen und anwenden. */
interface WorkbenchStyleService {
    /** Stile aller aktiven Plugins. */
    val styles: StateFlow<List<ExtensionWorkbenchStyle>>

    /** Schlüssel des zuletzt angewandten Stils (`settings.json → workbench.style`); leer = keiner. */
    val activeKey: StateFlow<String>

    /** Wendet den Stil [key] an; liefert die Zahl der gesetzten Einstellungen. */
    suspend fun apply(key: String): Result<Int>
}

/** Regeln für Werkbank-Stile (rein, ohne Android). */
object WorkbenchStyles {
    /** Einstellung des Farbschemas. */
    const val COLOR_SCHEME = "theme.colorScheme"

    /** Einstellung des Icon-Themes. */
    const val ICON_THEME = "theme.iconTheme"

    /** Abschnitt in settings.json. */
    const val WORKBENCH = "workbench"

    /** Schlüssel des aktiven Stils im Abschnitt [WORKBENCH]. */
    const val STYLE = "style"

    private const val RAIL = "rail"
    private const val HIDDEN = "hidden"
    private const val MAX_SETTINGS = 64
    private val PLUGIN_REFS = setOf(COLOR_SCHEME, ICON_THEME)
    private val ID = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")

    /** Eintrag aus `contributes.workbenchStyles`; wirft bei fehlender oder ungültiger `id`/`label`. */
    fun parse(obj: JsonObject): WorkbenchStyleContribution {
        val id = obj.text("id").orEmpty()
        require(ID.matches(id)) { "workbenchStyles: ungültige oder fehlende 'id'" }
        val label = obj.text("label")?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("workbenchStyles '$id': 'label' fehlt")
        val settings = (obj["settings"] as? JsonObject).orEmpty().entries.take(MAX_SETTINGS)
            .mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }
            .toMap()
        val workbench = obj[WORKBENCH] as? JsonObject
        return WorkbenchStyleContribution(
            id, label, obj.text("description").orEmpty(), settings, workbench?.ids(RAIL), workbench?.ids(HIDDEN)?.toSet(),
        )
    }

    /** [item] von [pluginId] auflösen: Theme-Verweise ohne `ext:` werden zu Schlüsseln desselben Plugins. */
    fun resolve(pluginId: String, item: WorkbenchStyleContribution): ExtensionWorkbenchStyle {
        val settings = item.settings.mapValues { (key, value) ->
            val own = key in PLUGIN_REFS && value.isNotBlank() && !ExtensionColorTheme.isExtensionKey(value)
            if (own) ExtensionColorTheme.keyOf(pluginId, value) else value
        }
        return ExtensionWorkbenchStyle(pluginId, item.id, item.label, item.description, settings, item.rail, item.hidden)
    }

    /**
     * settings.json-Text mit [style] als aktivem Stil: `workbench.style` setzen, `rail`/`hidden` übernehmen oder
     * entfernen, wenn der Stil sie nicht festlegt. `null` bei ungültigem Text.
     */
    fun settingsText(text: String, style: ExtensionWorkbenchStyle): String? {
        val withStyle = JsoncEdit.set(text.ifBlank { "{}\n" }, listOf(WORKBENCH, STYLE), JsonPrimitive(style.key))
        val withRail = withStyle?.let { setOrRemove(it, RAIL, style.rail) }
        return withRail?.let { setOrRemove(it, HIDDEN, style.hidden?.sorted()) }
    }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull

    private fun JsonObject.ids(key: String): List<String>? =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf(String::isNotEmpty) }

    private fun setOrRemove(text: String, key: String, ids: List<String>?): String? = if (ids == null) {
        JsoncEdit.remove(text, listOf(WORKBENCH, key))
    } else {
        JsoncEdit.set(text, listOf(WORKBENCH, key), JsonArray(ids.map(::JsonPrimitive)))
    }
}
