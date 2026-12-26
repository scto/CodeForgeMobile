// Modul: :feature:search
package com.codeforge.feature.search

import com.codeforge.libs.code_tools.search.ProjectReplaceResult
import com.codeforge.libs.code_tools.search.ProjectSearchResult

/**
 * Suche über mehrere Workspace-Ordner (Vorbild VS Code): Treffer weiterer Ordner erscheinen unter
 * „<Ordnername>/<relativer Pfad>“, Zähler werden addiert.
 */
internal object MultiRootSearch {
    /** Fügt [extras] (Ordnername → Ergebnis) an [primary] an. */
    fun merge(primary: ProjectSearchResult, extras: List<Pair<String, ProjectSearchResult>>): ProjectSearchResult =
        extras.fold(primary) { acc, (label, r) ->
            ProjectSearchResult(
                files = acc.files + r.files.map { it.copy(relativePath = "$label/${it.relativePath}") },
                totalMatches = acc.totalMatches + r.totalMatches,
                filesScanned = acc.filesScanned + r.filesScanned,
                truncated = acc.truncated || r.truncated,
            )
        }

    /** Fasst Ersetzungen mehrerer Ordner zusammen. */
    fun merge(results: List<ProjectReplaceResult>): ProjectReplaceResult = ProjectReplaceResult(
        changedFiles = results.flatMap { it.changedFiles },
        replacements = results.sumOf { it.replacements },
        failedFiles = results.flatMap { it.failedFiles },
    )
}
