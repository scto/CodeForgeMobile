// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.extension.StoreRequests
import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeCommandInfo
import com.codeforge.core.domain.extension.ide.IdeEditorRequest
import com.codeforge.core.domain.extension.ide.IdeEvent
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.core.domain.extension.ide.IdeTopics
import com.codeforge.core.navigation.TestRunRequestBridge
import com.codeforge.libs.plugin_impl.PluginHooks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * IDE-Befehle außerhalb des Editors (`cfm.git.*`, `cfm.build.run`, `cfm.terminal.run`, `cfm.settings.open`,
 * `cfm.navigate.*`, `cfm.file.new`, `cfm.commands.list`) und die Meldung `settings.changed` auf dem Bus. Die Editor-
 * Befehle meldet der Editor selbst an (`EditorIdeConnector`).
 */
@Singleton
class IdeBuiltinCommands @Inject constructor(
    private val host: IdeHost,
    private val hooks: PluginHooks,
    private val testRuns: TestRunRequestBridge,
    private val config: IdeConfigRepository,
    private val editorSync: IdeConfigEditorSync,
    private val suiteConfigSync: SuiteConfigSync,
    private val workbench: WorkbenchBridge,
    private val sessions: com.codeforge.core.domain.workspace.WorkspaceSessionRepository,
    private val trust: com.codeforge.core.domain.workspace.WorkspaceTrustRepository,
    private val actionBridge: ActionCommandBridge,
    // Provider: PluginRepositoryImpl hängt selbst von diesen Befehlen ab (Kreis vermeiden).
    private val plugins: javax.inject.Provider<com.codeforge.core.domain.repository.PluginRepository>,
) {
    private val installed = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Meldet die Befehle einmalig an. */
    fun install() {
        if (!installed.compareAndSet(false, true)) return
        actionBridge.start()
        registerGit()
        registerNavigation()
        registerOther()
        registerConfig()
        editorSync.start(scope)
        workbench.start(scope)
        suiteConfigSync.start(scope)
        scope.launch {
            host.settings.changes.collect { key -> host.bus.publish(IdeEvent(IdeTopics.SETTINGS_CHANGED, mapOf("key" to key))) }
        }
    }

    private fun add(id: String, title: String, category: String, args: Map<String, String> = emptyMap(), handler: IdeCommandHandler) {
        host.commands.register(IdeCommandInfo(id, title, category, args = args), handler)
    }

    private fun root(): String = hooks.activeProjectRoot ?: throw IOException("Kein Projekt geöffnet")

    private fun registerGit() {
        add("cfm.git.stageAll", "Git: alle Änderungen vormerken", GIT) {
            host.gitRepository().stageAll(root()).getOrThrow(); null
        }
        add("cfm.git.commit", "Git: committen", GIT, mapOf(MESSAGE to "Commit-Nachricht")) { a ->
            val message = a[MESSAGE]?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Argument message fehlt")
            host.gitRepository().commit(root(), message).getOrThrow().also {
                host.bus.publish(IdeEvent(IdeTopics.GIT_COMMITTED, mapOf("repo" to root(), MESSAGE to message)))
            }
        }
        add("cfm.git.pull", "Git: Pull", GIT) { host.gitRepository().pull(root()).getOrThrow().toString() }
        add("cfm.git.push", "Git: Push", GIT) { host.gitRepository().push(root()).getOrThrow(); null }
    }

    private fun registerNavigation() {
        add("cfm.settings.open", "Einstellungen öffnen", NAV, mapOf("page" to "Seite, z. B. editor, theme, git (leer = Übersicht)")) { a ->
            host.navigator.navigate(IdeNavTarget.Settings(a["page"]?.takeIf { it.isNotBlank() })); null
        }
        add("cfm.terminal.run", "Terminal: Befehl ausführen", NAV, mapOf("command" to "Shell-Befehl (leer = nur öffnen)")) { a ->
            // `${'$'}{projectRoot}` = Wurzel des geöffneten Projekts (z. B. für `kmp-lsp sources --root`).
            val command = a["command"]?.takeIf { it.isNotBlank() }
                ?.replace(PROJECT_ROOT, hooks.activeProjectRoot.orEmpty())
            host.navigator.navigate(IdeNavTarget.Terminal(command)); null
        }
        add("cfm.navigate.git", "Git-Ansicht öffnen", NAV) { host.navigator.navigate(IdeNavTarget.Git(root())); null }
        add("cfm.navigate.build", "Build-Panel öffnen", NAV) { host.navigator.navigate(IdeNavTarget.BuildPanel); null }
    }

    private fun registerOther() {
        add("cfm.build.run", "Gradle-Aufgabe ausführen", BUILD, mapOf("task" to "Aufgabe mit Argumenten, z. B. :app:assembleDebug")) { a ->
            val task = a["task"]?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException("Argument task fehlt")
            testRuns.requestRunTest(gradleCommand = task); null
        }
        add("cfm.file.new", "Datei anlegen und öffnen", FILES, mapOf("path" to "Pfad (relativ zum Projekt)", "text" to "Inhalt")) { a ->
            val rootDir = File(root()).canonicalFile
            val file = File(rootDir, a["path"] ?: throw IllegalArgumentException("Argument path fehlt")).canonicalFile
            if (!file.path.startsWith(rootDir.path + File.separator)) throw SecurityException("Außerhalb des Projekts")
            withContext(Dispatchers.IO) {
                if (file.exists()) throw IOException("Datei gibt es schon: ${file.path}")
                file.parentFile?.mkdirs()
                file.writeText(a["text"].orEmpty())
            }
            host.fileSync.notifyDirectoryChange(file.parent.orEmpty())
            host.editor.request(IdeEditorRequest.Open(file.path))
            file.path
        }
        add("cfm.plugins.installed", "Installierte Plugins auflisten", PLUGINS) {
            // Eine Zeile je Plugin: id, Version, an/aus; in Suiten enthaltene IDs als „id\t-\tprovided“.
            val list = plugins.get().installedPlugins.first()
            val own = list.map { "${it.id}\t${it.version}\t${if (it.isEnabled) "enabled" else "disabled"}" }
            val provided = list.flatMap { p -> p.provides }.filter { id -> list.none { it.id == id } }.map { "$it\t-\tprovided" }
            (own + provided).joinToString("\n")
        }
        add("cfm.store.open", "Plugin-Store öffnen", PLUGINS, mapOf("query" to "Suche oder Plugin-ID (leer = Übersicht)")) { a ->
            a["query"]?.let(StoreRequests::search)
            host.navigator.navigate(IdeNavTarget.Settings("store")); null
        }
        add("cfm.commands.list", "Alle Befehle auflisten", FILES) {
            host.commands.commands.value.joinToString("\n") { "${it.id} – ${it.title}" }
        }
    }

    // Einstellungen wie in VS Code: eine settings.json je Ebene (Benutzer, Workspace, Ordner), Sprachserver unter `lsp`.
    private fun registerConfig() {
        add("cfm.config.edit", "Einstellungen öffnen (grafisch: Benutzer, Workspace, Ordner)", CONFIG) {
            host.navigator.navigate(IdeNavTarget.Settings("config")); null
        }
        add("cfm.config.openSettings", "Einstellungen: Benutzereinstellungen öffnen (JSON)", CONFIG) { open(config.settingsFile) }
        add("cfm.config.openWorkspace", "Einstellungen: Workspace-Einstellungen öffnen (JSON)", CONFIG) {
            open(config.workspaceFile() ?: throw IOException("Kein Projekt geöffnet"))
        }
        // Früher eigene lsp.json: springt jetzt zum Abschnitt `lsp` der Benutzereinstellungen.
        add("cfm.config.openLsp", "Einstellungen: Sprachserver bearbeiten (settings.json → lsp)", CONFIG) {
            val file = config.ensureFile(config.settingsFile)
            val line = withContext(Dispatchers.IO) { File(file).readLines().indexOfFirst { it.trimStart().startsWith("\"lsp\"") } }
            if (host.editor.request(IdeEditorRequest.Open(file, line.coerceAtLeast(0)))) null else "Datei: $file"
        }
        add("cfm.config.reload", "Einstellungen: neu laden", CONFIG) {
            config.reload()
            config.config.value.errors.joinToString("\n").ifBlank { "Konfiguration neu geladen." }
        }
        add("cfm.config.show", "Einstellungen: wirksame Werte anzeigen", CONFIG) { IdeConfigSummary.summarize(config.config.value) }
        add(
            "cfm.config.importVsCode", "Einstellungen: VS-Code-settings.json übernehmen", CONFIG,
            mapOf(PATH to "VS-Code-settings.json (leer = offene Datei, .vscode/settings.json im Projekt oder Download/settings.json)"),
        ) { a -> importVsCode(a[PATH]) }
        WorkspaceCommands(host, config, { hooks.activeProjectRoot }, sessions, trust).register { info, handler -> host.commands.register(info, handler) }
        TaskCommands(host, config, sessions, testRuns, { hooks.activeProjectRoot }, trust).register { info, handler -> host.commands.register(info, handler) }
    }

    private suspend fun open(path: String): String? {
        val file = config.ensureFile(path)
        return if (host.editor.request(IdeEditorRequest.Open(file))) null else "Datei: $file"
    }

    private suspend fun importVsCode(path: String?): String {
        val source = VsCodeImport.findSource(path, hooks.activeProjectRoot, listOfNotNull(config.settingsFile, config.workspaceFile()))
            ?: throw IOException("Keine VS-Code-settings.json gefunden (Datei im Editor öffnen oder unter Download/settings.json ablegen)")
        val report = withContext(Dispatchers.IO) { VsCodeImport.run(source, File(config.settingsFile)) }
        config.reload()
        open(config.settingsFile)
        return report
    }

    private companion object {
        const val PROJECT_ROOT = "${'$'}{projectRoot}"
        const val CONFIG = "Einstellungen"
        const val PATH = "path"
        const val GIT = "Git"
        const val NAV = "Navigation"
        const val BUILD = "Build"
        const val FILES = "Projekt"
        const val PLUGINS = "Plugins"
        const val MESSAGE = "message"
    }
}
