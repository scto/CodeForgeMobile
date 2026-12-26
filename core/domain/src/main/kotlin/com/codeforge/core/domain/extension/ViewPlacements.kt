/**
 * Modul: :core:domain
 *
 * Seit API 10: `contributes.views` ordnet Seitenleisten-Ansichten eines Plugins einem Ort zu (wie VS Code „View
 * Container“) und blendet sie mit `when` kontextabhängig ein:
 *
 * ```json
 * "views": [{ "id": "graph", "container": "git", "when": "gitRepository" }]
 * ```
 */
package com.codeforge.core.domain.extension

import com.codeforge.core.domain.extension.ide.WhenClause
import java.io.File

/** Ort einer Plugin-Ansicht: [id] = ID der `PluginSidebarView`, [container] siehe [ViewContainers]. */
data class ViewPlacement(val id: String, val container: String, val whenClause: String? = null)

/** Erlaubte Orte. */
object ViewContainers {
    /** Reiter im Dateien-Panel. */
    const val FILES = "files"

    /** Reiter im Such-Panel. */
    const val SEARCH = "search"

    /** Reiter im Git-Panel. */
    const val GIT = "git"

    /** Eigenes Symbol in der Rail (zählt nicht zu den angehefteten). */
    const val RAIL = "rail"

    /** Kachel im Panel „Werkzeuge“ (Standard ohne Angabe). */
    const val TOOLS = "tools"

    /** Alle Orte. */
    val ALL: Set<String> = setOf(FILES, SEARCH, GIT, RAIL, TOOLS)

    /** Orte, an denen die Ansicht als Reiter eines eingebauten Panels erscheint. */
    val PANELS: Set<String> = setOf(FILES, SEARCH, GIT)
}

/**
 * Kontext für `when` der Ansichten: `projectOpen`, `gitRepository`, `gradleProject`, `flutterProject`,
 * `nodeProject`, `rustProject`, `pythonProject` und `projectHas:<pfad>` (Datei oder Ordner relativ zum Projekt).
 */
object ViewWhenContext {
    private const val PROJECT_HAS = "projectHas:"
    private val MARKERS = mapOf(
        "gradleProject" to listOf("settings.gradle.kts", "settings.gradle", "build.gradle.kts", "build.gradle"),
        "flutterProject" to listOf("pubspec.yaml"),
        "nodeProject" to listOf("package.json"),
        "rustProject" to listOf("Cargo.toml"),
        "pythonProject" to listOf("pyproject.toml", "setup.py", "requirements.txt"),
    )

    /** Kontext für das Projekt [root]; [expressions] liefern die nötigen `projectHas:`-Schlüssel. */
    fun forProject(root: String?, expressions: Collection<String?>): Map<String, String?> {
        val dir = root?.let(::File)?.takeIf { it.isDirectory } ?: return mapOf("projectOpen" to "false")
        val ctx = HashMap<String, String?>()
        ctx["projectOpen"] = "true"
        ctx["gitRepository"] = File(dir, ".git").exists().toString()
        MARKERS.forEach { (key, files) -> ctx[key] = files.any { File(dir, it).exists() }.toString() }
        expressions.filterNotNull().flatMap { e -> Regex("""projectHas:[^\s()!&|=]+""").findAll(e).map { it.value }.toList() }
            .forEach { key -> ctx[key] = File(dir, key.removePrefix(PROJECT_HAS)).exists().toString() }
        return ctx
    }

    /** Ob [placement] im Kontext [ctx] sichtbar ist. */
    fun visible(placement: ViewPlacement, ctx: Map<String, String?>): Boolean = WhenClause.evaluate(placement.whenClause, ctx)
}

/** Ergebnis der Orte für die Werkbank; Schlüssel = `pluginId/viewId`. */
data class ViewPlacementLayout(
    /** Per `when` ausgeblendet oder als Reiter in einem Panel – nicht in Rail und Werkzeugen. */
    val excluded: Set<String> = emptySet(),
    /** Immer in der Rail (`container: rail`). */
    val rail: Set<String> = emptySet(),
    /** Reiter je Panel (`files`, `search`, `git`) in Manifest-Reihenfolge. */
    val panels: Map<String, List<String>> = emptyMap(),
) {
    companion object {
        /** Berechnet die Orte aus den aktiven [placements] im Kontext [ctx]. */
        fun compute(placements: List<Resolved<ViewPlacement>>, ctx: Map<String, String?>): ViewPlacementLayout {
            val visible = placements.filter { ViewWhenContext.visible(it.item, ctx) }
            val hidden = placements.filterNot { ViewWhenContext.visible(it.item, ctx) }.map { it.key }
            val panels = visible.filter { it.item.container in ViewContainers.PANELS }.groupBy({ it.item.container }, { it.key })
            return ViewPlacementLayout(
                excluded = (hidden + panels.values.flatten()).toSet(),
                rail = visible.filter { it.item.container == ViewContainers.RAIL }.mapTo(HashSet()) { it.key },
                panels = panels,
            )
        }
    }
}

private val Resolved<ViewPlacement>.key: String get() = "$pluginId/${item.id}"
