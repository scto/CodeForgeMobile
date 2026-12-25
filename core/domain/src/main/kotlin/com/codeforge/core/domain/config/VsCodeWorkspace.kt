/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.config

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File

/** Ergebnis der Übernahme einer VS-Code-`.code-workspace`-Datei. */
data class VsCodeWorkspaceResult(
    /** Neue `<projekt>/.codeforge/workspace.json` (bestehende zusammengeführt). */
    val workspaceJson: String,
    /** Übernommene Wurzelordner (Einträge für `folders`). */
    val folders: List<String>,
    /** Übernommene VS-Code-Schlüssel aus `settings`. */
    val mapped: List<String>,
    /** Nicht zuordenbare Schlüssel (unter `vscode` abgelegt). */
    val unmapped: List<String>,
)

/**
 * Übernimmt eine VS-Code-`.code-workspace` (`folders`, `settings`) in die `workspace.json` des Projekts: Ordner werden
 * zu `folders` (relativ zum Projekt, wenn sie darin liegen, sonst absolut; das Projekt selbst entfällt), `settings`
 * wird wie bei [VsCodeMigration] verteilt – Sprachserver nach `lsp`, Editor nach `editor`, Pfade nach `tools`.
 */
object VsCodeWorkspace {
    /** Dateiendung von VS-Code-Workspaces. */
    const val EXTENSION = ".code-workspace"

    private const val FOLDERS = "folders"

    /**
     * Wandelt [text] um. [baseDir] ist der Ordner der `.code-workspace` (Bezug relativer Ordner), [projectRoot] das
     * geöffnete Projekt, [currentWorkspace] die bestehende workspace.json (darf leer sein). Wirft
     * [IllegalArgumentException], wenn [text] kein JSON-Objekt ist.
     */
    fun migrate(text: String, baseDir: File, projectRoot: String, currentWorkspace: String = ""): VsCodeWorkspaceResult {
        val src = requireNotNull(IdeConfigParser.parseObject(text)) { "Keine gültige .code-workspace-Datei" }
        val folders = foldersOf(src, baseDir, projectRoot)
        val current = IdeConfigParser.parseObject(currentWorkspace) ?: JsonObject(emptyMap())
        val settings = (src["settings"] as? JsonObject)?.toString() ?: "{}"
        val migrated = VsCodeMigration.migrate(settings, current.toString(), "")
        val merged = IdeConfigParser.parseObject(migrated.settingsJson) ?: current
        val lsp = IdeConfigParser.parseObject(migrated.lspJson) ?: JsonObject(emptyMap())
        val existingFolders = (current[FOLDERS] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        val result = JsonObject(
            merged + buildMap {
                if (lsp.isNotEmpty()) put("lsp", deepMerge(merged["lsp"] as? JsonObject ?: JsonObject(emptyMap()), lsp))
                val all = (existingFolders + folders).distinct()
                if (all.isNotEmpty()) put(FOLDERS, JsonArray(all.map(::JsonPrimitive)))
            }
        )
        return VsCodeWorkspaceResult(VsCodeMigration.pretty(result), folders, migrated.mapped, migrated.unmapped)
    }

    // `folders: [{ "path": "…", "name": "…" }]`; Pfade relativ zur .code-workspace.
    private fun foldersOf(src: JsonObject, baseDir: File, projectRoot: String): List<String> {
        val root = File(projectRoot).absoluteFile.normalize()
        return (src[FOLDERS] as? JsonArray).orEmpty()
            .mapNotNull { e -> ((e as? JsonObject)?.get("path") as? JsonPrimitive)?.contentOrNull?.trim() }
            .filter { it.isNotEmpty() && !it.contains("://") }
            .map { p -> (if (p.startsWith("/")) File(p) else File(baseDir, p)).absoluteFile.normalize() }
            .filter { it != root }
            .map { f -> f.relativeToOrNull(root)?.path?.takeUnless { it.startsWith("..") } ?: f.path }
            .distinct()
    }
}
