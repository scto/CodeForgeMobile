// Modul: :core:domain
package com.codeforge.core.domain.model

/** Startbeschreibung eines Language-Servers: Befehl, Umgebungsvariablen und Server-ID (Standard: Programmname). */
data class LspServerLaunch(
    val command: List<String>,
    val env: Map<String, String> = emptyMap(),
    val serverId: String = command.firstOrNull()?.substringAfterLast('/')?.substringBefore(' ') ?: "default",
    /** Dateien, die den Arbeitsordner des Servers markieren (nächster Ordner aufwärts mit einer davon). */
    val rootMarkers: List<String> = emptyList(),
    /** Zusätzlicher Server neben dem Hauptserver der Sprache. */
    val alongside: Boolean = false,
    /** `initializationOptions` (JSON) aus lsp.json/workspace.json. */
    val initializationOptions: String? = null,
    /** Einstellungen (JSON-Objekt) für `workspace/configuration` und `didChangeConfiguration`. */
    val settings: String? = null,
    /** Installiertes Gradle (Ordner mit `bin/gradle`) für Projekte ohne Wrapper, sonst `null`. */
    val localGradleHome: String? = null,
    /** Zusätzliche Wurzelordner des Workspace (Multi-Root) für `workspaceFolders`. */
    val workspaceFolders: List<String> = emptyList(),
)
