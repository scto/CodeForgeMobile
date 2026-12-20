/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.config

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Anordnung der Werkbank aus `settings.json` (global) bzw. `workspace.json` (Projekt), Abschnitt `workbench`:
 *
 * ```jsonc
 * "workbench": {
 *   "layout": "com.example.layouts/minimal", // Vorlage aus einem Plugin (WorkbenchPoints.LAYOUT), optional
 *   "rail": ["files", "git", "search"],      // Reihenfolge der Rail; nicht genannte folgen in der Standardreihenfolge
 *   "hidden": ["assets", "layouts"],         // ausgeblendet
 *   "style": "ext:<plugin>/<stil>"           // zuletzt angewandter Werkbank-Stil (wird beim Anwenden gesetzt)
 * }
 * ```
 *
 * Nicht gesetzte Felder (`null`) erben von der allgemeineren Ebene; so kann ein Projekt nur die Reihenfolge ändern.
 */
data class WorkbenchLayoutConfig(
    /** ID einer Layout-Vorlage; `null` = keine. */
    val layout: String? = null,
    /** Reihenfolge der Rail-IDs; `null` = nicht gesetzt. */
    val rail: List<String>? = null,
    /** Ausgeblendete Rail-IDs; `null` = nicht gesetzt. */
    val hidden: Set<String>? = null,
    /** Zuletzt angewandter Werkbank-Stil; `null` = keiner. */
    val style: String? = null,
)

/** [other] (Projekt) überschreibt die gesetzten Felder. */
fun WorkbenchLayoutConfig.mergedWith(other: WorkbenchLayoutConfig) =
    WorkbenchLayoutConfig(other.layout ?: layout, other.rail ?: rail, other.hidden ?: hidden, other.style ?: style)

/** Layout-Vorlage aus einem Plugin-Beitrag. */
data class WorkbenchLayoutPreset(val id: String, val rail: List<String> = emptyList(), val hidden: Set<String> = emptySet())

/** Rail-Reihenfolge berechnen. IDs: eingebaute Panels (`files`, `search`, `agent`, `git` …), Plugin-Ansichten `<pluginId>/<id>`. */
object WorkbenchLayout {
    /** Lassen sich nicht ausblenden: Dateien und Plugins (sonst gäbe es keinen Weg zurück). */
    val PINNED: Set<String> = setOf("files", "plugins")

    /** Liest den Abschnitt `workbench`; fehlt er, bleibt alles ungesetzt. */
    fun parse(section: JsonObject?): WorkbenchLayoutConfig {
        if (section == null) return WorkbenchLayoutConfig()
        return WorkbenchLayoutConfig(text(section["layout"]), ids(section["rail"]), ids(section["hidden"])?.toSet(), text(section["style"]))
    }

    /**
     * Sichtbare Rail-IDs in Reihenfolge: zuerst die genannten (Projekt/Benutzer, sonst Vorlage), dann die übrigen
     * aus [available] in ihrer Standardreihenfolge; ausgeblendete fallen weg, außer [PINNED].
     */
    fun arrange(available: List<String>, config: WorkbenchLayoutConfig, presets: List<WorkbenchLayoutPreset> = emptyList()): List<String> {
        val preset = presets.firstOrNull { it.id == config.layout }
        val order = config.rail ?: preset?.rail.orEmpty()
        val hidden = (config.hidden ?: preset?.hidden.orEmpty()) - PINNED
        val ranked = order.filter { it in available }.distinct()
        return (ranked + available.filter { it !in ranked }).filter { it !in hidden }
    }

    private fun text(element: Any?): String? = (element as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }

    private fun ids(element: Any?): List<String>? =
        (element as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content?.trim()?.takeIf(String::isNotEmpty) }
}
