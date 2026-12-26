/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.config

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Ein gespeicherter Zustand des Workspace: offene Dateien (relativ zum Projekt), aktive Datei und Werkbank-Anordnung.
 * Wie VS-Code-Profile, aber je Projekt – z. B. „UI“ (Compose-Dateien, Vorschau) und „Build“ (Gradle, Terminal).
 */
@Serializable
data class WorkspaceProfile(
    val openFiles: List<String> = emptyList(),
    val activeFile: String? = null,
    val layout: String? = null,
    val rail: List<String>? = null,
    val hidden: List<String>? = null,
    val savedAt: String = "",
    /** Sichtbare Ansicht der Seitenleiste (`files`, `git`, … oder `pluginId/viewId`). */
    val activeView: String? = null,
)

/** Inhalt von `<projekt>/.codeforge/profiles.json`. */
@Serializable
data class WorkspaceProfileFile(
    val active: String? = null,
    val profiles: Map<String, WorkspaceProfile> = emptyMap(),
)

/** Regeln für Workspace-Profile (rein, ohne Android). */
object WorkspaceProfiles {
    /** Dateiname im Ordner `.codeforge`. */
    const val FILE = "profiles.json"

    private const val MAX_NAME = 40
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = false }

    /** Liest `profiles.json`; unlesbar → leer. */
    fun parse(text: String?): WorkspaceProfileFile =
        text?.let { runCatching { json.decodeFromString(WorkspaceProfileFile.serializer(), IdeConfigParser.stripJsonc(it)) }.getOrNull() }
            ?: WorkspaceProfileFile()

    /** Schreibt `profiles.json`. */
    fun render(file: WorkspaceProfileFile): String = json.encodeToString(WorkspaceProfileFile.serializer(), file) + "\n"

    /** Bereinigter Profilname oder `null`, wenn er leer bzw. ungültig ist. */
    fun cleanName(name: String?): String? = name?.trim()?.take(MAX_NAME)?.takeIf { it.isNotEmpty() && it.none { c -> c == '/' || c == '\\' } }

    /** Profil aus dem aktuellen Zustand: absolute Pfade werden relativ zu [projectRoot]; Dateien außerhalb fallen weg. */
    fun capture(
        projectRoot: String,
        openFiles: List<String>,
        activeFile: String?,
        workbench: WorkbenchLayoutConfig,
        savedAt: String,
        activeView: String? = null,
    ): WorkspaceProfile {
        val prefix = projectRoot.trimEnd('/') + "/"
        fun rel(p: String) = p.takeIf { it.startsWith(prefix) }?.removePrefix(prefix)
        return WorkspaceProfile(
            openFiles = openFiles.mapNotNull(::rel).distinct(),
            activeFile = activeFile?.let(::rel),
            layout = workbench.layout,
            rail = workbench.rail,
            hidden = workbench.hidden?.sorted(),
            savedAt = savedAt,
            activeView = activeView,
        )
    }

    /** Absolute Pfade der Dateien von [profile] (aktive zuletzt, damit sie vorne liegt). */
    fun filesToOpen(projectRoot: String, profile: WorkspaceProfile): List<String> {
        val root = projectRoot.trimEnd('/')
        val ordered = profile.openFiles.filter { it != profile.activeFile } + listOfNotNull(profile.activeFile)
        return ordered.map { "$root/$it" }
    }

    /** Werkbank-Abschnitt von [profile] für workspace.json. */
    fun workbenchOf(profile: WorkspaceProfile) =
        WorkbenchLayoutConfig(layout = profile.layout, rail = profile.rail, hidden = profile.hidden?.toSet())

    /** Kurzliste für die Anzeige: „• Name (n Dateien)“, aktives markiert. */
    fun summary(file: WorkspaceProfileFile): String =
        if (file.profiles.isEmpty()) {
            "Keine Profile gespeichert."
        } else {
            file.profiles.entries.sortedBy { it.key.lowercase() }.joinToString("\n") { (name, p) ->
                val mark = if (name == file.active) "▶" else "•"
                "$mark $name (${p.openFiles.size} Dateien${p.layout?.let { l -> ", Layout $l" }.orEmpty()}${p.activeView?.let { v -> ", Ansicht $v" }.orEmpty()})"
            }
        }
}
