// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl

import com.codeforge.core.domain.config.EditorConfigKeys
import com.codeforge.core.domain.config.IdeConfig
import com.codeforge.core.domain.config.IdeConfigParser
import com.codeforge.core.domain.config.WorkspaceFolders
import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.config.mergedWith
import com.codeforge.core.domain.workspace.WorkspaceSession
import com.codeforge.core.domain.workspace.WorkspaceSessionRepository
import com.codeforge.core.domain.workspace.WorkspaceTrustPolicy
import com.codeforge.core.domain.workspace.WorkspaceTrustRepository
import com.codeforge.core.domain.workspace.rootOf
import com.codeforge.libs.terminal_engine.TermuxEnvironment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Liest `~/.codeforge/settings.json`, `~/.codeforge/lsp.json` und `<projekt>/.codeforge/workspace.json` und hält die
 * zusammengeführte Konfiguration aktuell: Alle [POLL_MS] wird geprüft, ob sich eine Datei oder das geöffnete Projekt
 * geändert hat (Speichern im Editor wirkt so ohne Neustart).
 */
@Singleton
class IdeConfigStore internal constructor(
    private val home: File,
    private val projectRoot: () -> String?,
    private val scope: CoroutineScope,
    // Geöffneter Workspace: bei einer Workspace-Datei ist sie die Workspace-Ebene, die Ordner sind gleichrangig.
    private val session: () -> WorkspaceSession? = { null },
    // Eingeschränkter Modus: ohne Vertrauen gelten Werkzeugpfade und Sprachserver-Kommandos des Workspace nicht.
    private val trusted: (WorkspaceSession) -> Boolean = { true },
) : IdeConfigRepository {

    private val _config = MutableStateFlow(IdeConfig())
    private var stamp: List<Long> = emptyList()

    // Ordner-Ebene: gelesene `.codeforge/workspace.json` in Unterordnern (Pfad → Änderungsstempel, Konfiguration).
    private val folderCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, IdeConfig>>()

    override val config: StateFlow<IdeConfig> = _config.asStateFlow()
    override val settingsFile: String get() = File(home, "$DIR/$SETTINGS").path
    override val lspFile: String get() = File(home, "$DIR/$LSP").path

    init {
        scope.launch {
            while (true) {
                reloadIfChanged()
                delay(POLL_MS)
            }
        }
    }

    @Inject constructor(hooks: PluginHooks, sessions: WorkspaceSessionRepository, trust: WorkspaceTrustRepository) : this(
        File(TermuxEnvironment.home),
        { hooks.activeProjectRoot },
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
        { sessions.sessionFor(hooks.activeProjectRoot) },
        trust::isTrusted,
    ) {
        // Vertrauen geändert → Workspace-Ebene neu zusammensetzen.
        scope.launch { trust.revision.collect { stamp = emptyList(); reloadIfChanged() } }
    }

    override fun workspaceFile(): String? = session()?.file ?: projectRoot()?.let { File(it, "$DIR/$WORKSPACE").path }

    override suspend fun ensureFile(path: String): String = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.isFile) {
            f.parentFile?.mkdirs()
            f.writeText(templateFor(f.name))
        }
        reload()
        f.path
    }

    override suspend fun reload() = withContext(Dispatchers.IO) {
        stamp = emptyList()
        reloadIfChanged()
    }

    override fun configFor(path: String?): IdeConfig {
        val base = _config.value
        val root = projectRoot()
        if (root == null || path.isNullOrBlank()) return base
        val restricted = session()?.let { !trusted(it) } ?: false
        return folderFilesFor(root, path).fold(base) { acc, file ->
            acc.mergedWith(folderConfig(file).let { if (restricted) WorkspaceTrustPolicy.restrict(it) else it })
        }
    }

    // Ordner-Ebene: bei einer Workspace-Datei zählt auch `.codeforge/workspace.json` des Wurzelordners der Datei.
    private fun folderFilesFor(root: String, path: String): List<File> {
        val ws = session()?.takeIf { it.isFileBased } ?: return WorkspaceFolders.folderFiles(root, path)
        val folder = ws.rootOf(path) ?: return emptyList()
        val own = File(folder.path, "$DIR/$WORKSPACE").takeIf { it.isFile }
        return listOfNotNull(own) + WorkspaceFolders.folderFiles(folder.path, path)
    }

    private fun folderConfig(file: File): IdeConfig {
        val key = file.path
        val mark = file.lastModified() xor file.length()
        folderCache[key]?.takeIf { it.first == mark }?.let { return it.second }
        val parsed = file.readOrNull()?.let { IdeConfigParser.parseSettings(it, key) } ?: IdeConfig()
        folderCache[key] = mark to parsed
        return parsed
    }

    private fun files(): List<File?> = listOf(File(settingsFile), File(lspFile), workspaceFile()?.let(::File))

    @Synchronized
    private fun reloadIfChanged() {
        val files = files()
        val ws = session()
        val now = files.map { f -> f?.takeIf { it.isFile }?.let { it.lastModified() xor it.length() } ?: -1L } +
            (projectRoot()?.hashCode()?.toLong() ?: 0L) + (ws?.hashCode()?.toLong() ?: 0L) + (ws?.let { if (trusted(it)) 1L else 0L } ?: 0L)
        if (now == stamp) return
        stamp = now
        val (settings, lsp, workspace) = files
        var c = IdeConfig()
        settings?.readOrNull()?.let { c = c.mergedWith(IdeConfigParser.parseSettings(it, settings.path)) }
        lsp?.readOrNull()?.let { c = c.mergedWith(IdeConfigParser.parseLsp(it, lsp.path)) }
        val restricted = ws != null && !trusted(ws)
        workspace?.readOrNull()?.let { text ->
            val parsed = IdeConfigParser.parseSettings(text, workspace.path)
            c = c.mergedWith(if (restricted) WorkspaceTrustPolicy.restrict(parsed) else parsed)
        }
        // Workspace-Datei: `folders` nennt alle Wurzeln (relativ zur Datei); weitere Wurzeln = alle außer dem Hauptordner.
        if (ws?.isFileBased == true) c = c.copy(folders = ws.folders.drop(1).map { it.path })
        _config.value = c
    }

    private fun File.readOrNull(): String? = runCatching { takeIf { it.isFile }?.readText() }.getOrNull()

    private fun templateFor(name: String): String = when (name) {
        LSP -> LSP_TEMPLATE
        WORKSPACE -> WORKSPACE_TEMPLATE
        else -> SETTINGS_TEMPLATE
    }

    /** Dateinamen und Vorlagen. */
    companion object {
        /** Ordner unter `$HOME` bzw. im Projekt. */
        const val DIR = ".codeforge"
        const val SETTINGS = "settings.json"
        const val LSP = "lsp.json"
        const val WORKSPACE = "workspace.json"
        private const val POLL_MS = 2_000L

        private val SETTINGS_TEMPLATE = """
            // CodeForgeMobile – globale Einstellungen (JSON mit Kommentaren). Wirkt sofort nach dem Speichern.
            // Rangfolge: Vorgabe < Plugin-Einstellungsseite < diese Datei < .codeforge/workspace.json im Projekt.
            {
              // Einstellungen von Plugins: Plugin-ID → Schlüssel → Wert (wie auf der Einstellungsseite des Plugins)
              "plugins": {
                // "com.codeforge.plugin.google-java-format.formatter": { "style": "aosp" }
              },
              // Programme und Umgebung für Sprachserver und Werkzeuge
              "tools": {
                "paths": {},   // z. B. "java": "/data/data/com.codeforge.app/files/usr/lib/jvm/java-21-openjdk/bin/java"
                "env": {},     // z. B. "JAVA_HOME": "…"
                "path": []     // Ordner vor dem PATH, z. B. "/data/data/com.codeforge.app/files/usr/opt/flutter-3.47.8/bin"
              },
              // Editor der App (überschreibt Einstellungen → Editor). Zeile einkommentieren, um einen Wert festzulegen.
              "editor": {
            EDITOR_KEYS
              }
            }
        """.trimIndent().replace("EDITOR_KEYS", editorKeyLines()) + "\n"

        private val LSP_TEMPLATE = """
            // CodeForgeMobile – Sprachserver (global). Schlüssel = Server-ID (z. B. rust-analyzer, jdtls, pyright)
            // oder Plugin-ID. Im Projekt überschreibt .codeforge/workspace.json → "lsp".
            {
              // "rust-analyzer": {
              //   "enabled": true,
              //   "command": ["rust-analyzer"],          // ersetzt das Kommando des Plugins
              //   "args": [],                             // zusätzliche Argumente
              //   "env": { "RUST_LOG": "error" },
              //   "initializationOptions": {},
              //   "settings": { "rust-analyzer": { "check": { "command": "clippy" } } }
              // }
            }
        """.trimIndent() + "\n"

        private val WORKSPACE_TEMPLATE = """
            // CodeForgeMobile – Projekteinstellungen. Gleiche Abschnitte wie ~/.codeforge/settings.json und lsp.json;
            // Werte hier gelten nur für dieses Projekt und haben Vorrang. Eine workspace.json in einem Unterordner
            // (<ordner>/.codeforge/workspace.json) überschreibt sie für Dateien darin (Ordner-Ebene, z. B. ein Modul).
            {
              // Zusätzliche Wurzelordner (Multi-Root), relativ zum Projekt oder absolut, z. B. "../shared-lib"
              "folders": [],
              "plugins": {},
              "lsp": {},
              "tools": { "paths": {}, "env": {}, "path": [] },
              // Editor nur für dieses Projekt (gleiche Schlüssel wie in settings.json)
              "editor": {
            EDITOR_KEYS
              }
            }
        """.trimIndent().replace("EDITOR_KEYS", editorKeyLines()) + "\n"
    }
}

// Alle Editor-Schlüssel auskommentiert mit Vorgabe, Bedeutung und erlaubten Werten.
private fun editorKeyLines(): String =
    EditorConfigKeys.ALL.joinToString("\n") { "    " + EditorConfigKeys.templateLine(it) }
