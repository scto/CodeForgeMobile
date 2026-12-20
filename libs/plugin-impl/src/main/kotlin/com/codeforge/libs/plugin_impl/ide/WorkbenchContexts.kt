/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.extension.Resolved
import com.codeforge.core.domain.extension.ide.CommandScene
import com.codeforge.core.domain.extension.ide.MenuContribution
import com.codeforge.core.domain.extension.ide.MenuPlaces
import com.codeforge.core.domain.extension.registry.Contribution
import com.codeforge.libs.plugin_api.ActionContribution
import com.codeforge.libs.plugin_api.WorkbenchActionLocation
import com.codeforge.core.domain.extension.ide.IdeEvent
import com.codeforge.core.domain.extension.ide.IdeTopics
import com.codeforge.libs.plugin_api.WorkbenchContext
import com.codeforge.libs.plugin_api.WorkbenchEvent

/** Übersetzt die Lage der Palette und Ereignisse des Busses in die Typen der Werkbank-API (API 9, Entwurf). */
object WorkbenchContexts {
    private const val PATH = "path"
    private const val ROOT = "root"

    private const val KOTLIN = "kotlin"
    private const val JAVASCRIPT = "javascript"
    private const val GROOVY = "groovy"
    private const val YAML = "yaml"
    private const val C_LANG = "c"
    private const val CPP = "cpp"

    // Endung → Sprach-ID (VS-Code-Namen); gleichnamige Endungen (java, json, xml …) braucht die Tabelle nicht.
    private val LANGUAGES = mapOf(
        "kt" to KOTLIN, "kts" to KOTLIN, "rs" to "rust", "py" to "python", "js" to JAVASCRIPT, "mjs" to JAVASCRIPT,
        "ts" to "typescript", "tsx" to "typescriptreact", "md" to "markdown", "gradle" to GROOVY, "groovy" to GROOVY,
        "h" to C_LANG, "hpp" to CPP, "cc" to CPP, "sh" to "shellscript", "yml" to YAML,
    )

    /** Sprach-ID zu einer Dateiendung (VS-Code-Namen); unbekannt = die Endung selbst, leer = `null`. */
    fun languageOf(extension: String): String? = extension.lowercase().takeIf { it.isNotEmpty() }?.let { LANGUAGES[it] ?: it }

    /** Lage der Werkbank aus der Lage der Befehlspalette. */
    fun contextOf(scene: CommandScene): WorkbenchContext =
        WorkbenchContext(workspaceRoot = scene.projectRoot, activeFile = scene.filePath, languageId = languageOf(scene.extension))

    /** Menüort zu [location]; `null` für Orte, die die App noch nicht aus Beiträgen füllt (Panel-Köpfe, Statusleiste). */
    fun menuPlace(location: WorkbenchActionLocation): String? = when (location) {
        // Das Plugin-Menü der Editor-Leiste ist zugleich Kontext- und Symbolleistenmenü des Editors.
        WorkbenchActionLocation.EDITOR_CONTEXT, WorkbenchActionLocation.EDITOR_TOOLBAR -> MenuPlaces.EDITOR_CONTEXT
        WorkbenchActionLocation.FILE_CONTEXT -> MenuPlaces.FILE_TREE_CONTEXT
        else -> null
    }

    /** Aktionen als Menüeinträge (nach Gruppe, Reihenfolge), wie sie `contributes.menus` liefert. */
    fun menus(actions: List<Contribution<ActionContribution>>): List<Resolved<MenuContribution>> =
        actions.sortedWith(compareBy({ it.value.group }, { it.value.order }))
            .mapNotNull { a -> menuPlace(a.value.location)?.let { place -> Resolved(a.pluginId, "", MenuContribution(place, a.value.commandId)) } }

    /** Werkbank-Ereignis zu [event]; `null` für Themen ohne Gegenstück. */
    fun event(event: IdeEvent): WorkbenchEvent? {
        val p = event.payload
        return when (event.topic) {
            IdeTopics.FILE_OPENED -> p[PATH]?.let(WorkbenchEvent::FileOpened)
            IdeTopics.FILE_SAVED -> p[PATH]?.let(WorkbenchEvent::FileSaved)
            IdeTopics.FILE_CLOSED -> p[PATH]?.let(WorkbenchEvent::FileClosed)
            IdeTopics.EDITOR_ACTIVATED -> WorkbenchEvent.ActiveEditorChanged(p[PATH]?.takeIf { it.isNotEmpty() })
            IdeTopics.PROJECT_OPENED -> p[ROOT]?.let(WorkbenchEvent::WorkspaceOpened)
            IdeTopics.PROJECT_CLOSED -> p[ROOT]?.let(WorkbenchEvent::WorkspaceClosed)
            IdeTopics.BUILD_FINISHED -> WorkbenchEvent.BuildFinished(p["task"].orEmpty(), p["success"] == "true")
            else -> null
        }
    }
}
