/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.workspace

import com.codeforge.core.domain.config.IdeConfigParser
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.io.File

/** Wurzelordner eines Workspace: absoluter [path], optional mit Anzeigenamen [name]. */
data class WorkspaceFolderRef(val path: String, val name: String? = null) {
    /** Anzeigename (Name aus der Datei, sonst Ordnername). */
    val label: String get() = name?.takeIf { it.isNotBlank() } ?: File(path).name
}

/**
 * Geöffneter Workspace (Vorbild VS Code): entweder ein einzelner Ordner ([file] = `null`, Einstellungen in
 * `<ordner>/.codeforge/workspace.json`) oder eine Workspace-Datei `*.cfm-workspace` mit gleichrangigen Ordnern.
 * Der erste Ordner ist der Hauptordner (Build, Git, Terminal starten dort).
 */
data class WorkspaceSession(val file: String?, val folders: List<WorkspaceFolderRef>) {
    init {
        require(folders.isNotEmpty()) { "Workspace ohne Ordner" }
    }

    /** Hauptordner. */
    val primary: String get() = folders.first().path

    /** Name: Dateiname ohne Endung bzw. Ordnername. */
    val name: String get() = file?.let { CfmWorkspaceFile.nameOf(File(it)) } ?: File(primary).name

    /** Workspace aus einer Datei (mehrere gleichrangige Ordner möglich). */
    val isFileBased: Boolean get() = file != null
}

/** Wurzelordner, in dem [path] liegt (der tiefste), sonst `null`. */
fun WorkspaceSession.rootOf(path: String): WorkspaceFolderRef? {
    val target = File(path).absoluteFile.normalize().path
    return folders.filter { target == it.path || target.startsWith(it.path.trimEnd('/') + "/") }.maxByOrNull { it.path.length }
}

/**
 * Format der Workspace-Datei `*.cfm-workspace` (JSONC). Aufbau wie `.codeforge/workspace.json`, ergänzt um:
 *
 * ```jsonc
 * {
 *   "folders": [{ "path": "app" }, { "path": "../shared", "name": "Gemeinsam" }],  // erster = Hauptordner
 *   "editor": {}, "tools": {}, "lsp": {}, "plugins": {}, "workbench": {},       // Workspace-Einstellungen
 *   "tasks": [], "launch": []                                                    // Aufgaben, Start-Konfigurationen
 * }
 * ```
 *
 * Relative Ordnerpfade beziehen sich auf den Ordner der Datei.
 */
object CfmWorkspaceFile {
    /** Dateiendung. */
    const val EXTENSION = ".cfm-workspace"

    private const val FOLDERS = "folders"
    private const val PATH = "path"
    private const val NAME = "name"

    /** Ob [path] eine Workspace-Datei bezeichnet. */
    fun isWorkspaceFile(path: String): Boolean = path.endsWith(EXTENSION)

    /** Name aus dem Dateinamen. */
    fun nameOf(file: File): String = file.name.removeSuffix(EXTENSION)

    /** Ordner aus [text] (Datei [file]), als absolute Pfade; Einträge als Text oder Objekt `{ path, name }`. */
    fun folders(text: String?, file: File): List<WorkspaceFolderRef> {
        val obj = text?.let(IdeConfigParser::parseObject) ?: return emptyList()
        val base = file.absoluteFile.parentFile ?: File("/")
        return (obj[FOLDERS] as? JsonArray).orEmpty().mapNotNull { e ->
            val (path, name) = when (e) {
                is JsonPrimitive -> e.contentOrNull to null
                is JsonObject -> (e[PATH] as? JsonPrimitive)?.contentOrNull to (e[NAME] as? JsonPrimitive)?.contentOrNull
                else -> null to null
            }
            path?.trim()?.takeIf { it.isNotEmpty() }?.let { p -> WorkspaceFolderRef(resolve(base, p), name) }
        }.distinctBy { it.path }
    }

    /** `folders`-Array für [file]: Pfade unter dem Dateiordner relativ, sonst absolut. */
    fun foldersJson(folders: List<WorkspaceFolderRef>, file: File): JsonArray {
        val base = file.absoluteFile.parentFile ?: File("/")
        return buildJsonArray {
            folders.forEach { f ->
                add(
                    buildJsonObject {
                        put(PATH, relativize(f.path, base))
                        f.name?.let { put(NAME, it) }
                    },
                )
            }
        }
    }

    /** Neue Datei mit [folders] und leeren Einstellungsabschnitten. */
    fun render(folders: List<WorkspaceFolderRef>, file: File): String {
        val pretty = kotlinx.serialization.json.Json { prettyPrint = true }
        val body = pretty.encodeToString(JsonArray.serializer(), foldersJson(folders, file)).prependIndent("  ").trimStart()
        return """
            |// CodeForgeMobile-Workspace: Ordner (der erste ist der Hauptordner), Einstellungen, Aufgaben, Start-Konfigurationen.
            |// Einstellungen hier gelten für alle Ordner; <ordner>/.codeforge/workspace.json überschreibt sie je Ordner.
            |{
            |  "folders": $body,
            |  "editor": {},
            |  "tools": { "paths": {}, "env": {}, "path": [] },
            |  "lsp": {},
            |  "plugins": {},
            |  "tasks": [],
            |  "launch": []
            |}
            |
        """.trimMargin()
    }

    /** Absoluter, normalisierter Pfad von [path] relativ zu [base]. */
    fun resolve(base: File, path: String): String =
        (if (path.startsWith("/")) File(path) else File(base, path)).absoluteFile.normalize().path

    /** [path] relativ zu [base], wenn darunter (oder gleich: „.“), sonst absolut. */
    fun relativize(path: String, base: File): String {
        val abs = File(path).absoluteFile.normalize()
        val rel = abs.relativeToOrNull(base.absoluteFile.normalize())?.path ?: return abs.path
        return when {
            rel.isEmpty() -> "."
            rel.startsWith("..") -> abs.path
            else -> rel
        }
    }
}

/**
 * Geöffneter Workspace und seine Verwaltung (anlegen, öffnen, Ordner hinzufügen/entfernen, speichern unter).
 * Einzelne Ordner werden ohne Datei geöffnet; ihre zusätzlichen Ordner stehen in `.codeforge/workspace.json → folders`.
 */
interface WorkspaceSessionRepository {
    /** Aktueller Workspace oder `null` (kein Projekt offen). */
    val current: kotlinx.coroutines.flow.StateFlow<WorkspaceSession?>

    /** Vorgabeordner für neue Workspace-Dateien (`~/.codeforge/workspaces`). */
    val defaultDirectory: String

    /** Workspace für den geöffneten Hauptordner [root]: der aktuelle, wenn er dazu passt, sonst der Ordner allein. */
    fun sessionFor(root: String?): WorkspaceSession?

    /** Einzelnen Ordner öffnen. */
    fun openFolder(path: String): WorkspaceSession

    /** Workspace-Datei öffnen; liefert den Workspace (Hauptordner zum Navigieren). */
    suspend fun openWorkspace(file: String): Result<WorkspaceSession>

    /** Workspace-Datei [file] mit [folders] anlegen und öffnen. */
    suspend fun createWorkspace(file: String, folders: List<String>): Result<WorkspaceSession>

    /** Aktuellen Ordner-Workspace als Datei [file] speichern (seine Ordner werden übernommen) und öffnen. */
    suspend fun saveAs(file: String): Result<WorkspaceSession>

    /** Ordner [path] hinzufügen (Datei bzw. `.codeforge/workspace.json`). */
    suspend fun addFolder(path: String): Result<WorkspaceSession>

    /** Ordner [path] entfernen (der Hauptordner bleibt). */
    suspend fun removeFolder(path: String): Result<WorkspaceSession>

    /** Ablage für den Zustand des Workspace (offene Editoren, Ansicht): App-Speicher bzw. `<ordner>/.cfm`. */
    fun stateDir(session: WorkspaceSession): File
}
