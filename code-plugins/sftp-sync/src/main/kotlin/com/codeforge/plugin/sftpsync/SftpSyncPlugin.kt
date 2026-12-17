/**
 * Plugin: SFTP-Sync (API 5, App-Prozess)
 *
 * Nach dem Vorbild von SFTP (Natizyskunk.sftp, MIT – eigene Umsetzung): Datei, Ordner oder Projekt per SSH hoch- und
 * herunterladen (rsync, sonst scp). Interaktive Übertragungen laufen im Terminal; „beim Speichern hochladen“ läuft im
 * Hintergrund mit BatchMode (Schlüssel ohne Passphrase oder ssh-agent nötig) und meldet sich in der Statusleiste.
 */
package com.codeforge.plugin.sftpsync

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import java.io.File

class SftpSyncPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val config = {
            val base = SftpConfigs.fromSettings(context.settings()::getString)
            val file = runCatching { if (ide.files.exists(SftpConfig.PROJECT_FILE)) ide.files.read(SftpConfig.PROJECT_FILE) else null }.getOrNull()
            SftpConfigs.merge(base, file)
        }
        val category = "SFTP"
        fun register(id: String, title: String, build: (SftpConfig, String, String?) -> String?) {
            ide.commands.register(id, title, IdeCommandHandler {
                val c = config()
                val root = ide.files.projectRoot() ?: return@IdeCommandHandler "Kein Projekt geöffnet"
                c.missing().takeIf { it.isNotEmpty() }?.let { return@IdeCommandHandler "SFTP: bitte ${it.joinToString(" und ")} einstellen" }
                val cmd = build(c, root, ide.editor.snapshot().path) ?: return@IdeCommandHandler "Keine Datei geöffnet"
                ide.navigation.navigate(IdeNavTarget.Terminal(cmd))
                null
            }, category)
        }
        register("uploadFile", "Aktuelle Datei hochladen") { c, root, path ->
            path?.let { SftpCommands.uploadFile(c, it, SftpCommands.remote(c, rel(root, it))) }
        }
        register("uploadFolder", "Ordner der aktuellen Datei hochladen") { c, root, path ->
            path?.let { File(it).parent }?.let { dir -> SftpCommands.uploadDir(c, dir, SftpCommands.remote(c, rel(root, dir)), delete = false) }
        }
        register("uploadProject", "Projekt hochladen (synchronisieren)") { c, root, _ -> SftpCommands.uploadDir(c, root, c.remotePath) }
        register("downloadFile", "Aktuelle Datei vom Server holen") { c, root, path ->
            path?.let { SftpCommands.downloadFile(c, SftpCommands.remote(c, rel(root, it)), it) }
        }
        register("downloadProject", "Projekt vom Server holen") { c, root, _ -> SftpCommands.downloadDir(c, c.remotePath, root) }
        register("test", "Verbindung testen") { c, _, _ -> SftpCommands.test(c) }
        context.hostServices.addEventListener(PluginEventListener { event ->
            if (event is PluginEvent.FileSaved && context.settings().getBoolean("uploadOnSave")) {
                s.launch { uploadInBackground(context, ide, config(), event.path) }
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private suspend fun uploadInBackground(context: PluginContext, ide: IdeApi, c: SftpConfig, path: String) {
        val root = ide.files.projectRoot() ?: return
        if (c.missing().isNotEmpty() || !File(path).canonicalPath.startsWith(File(root).canonicalPath)) return
        if (c.exclude.any { ex -> rel(root, path).split('/').contains(ex) }) return
        val name = File(path).name
        ide.statusBar.set(STATUS_ID, "SFTP ↑ $name …")
        val cmd = SftpCommands.uploadFile(c, path, SftpCommands.remote(c, rel(root, path)), batch = true)
        val (code, out) = runInterruptible(Dispatchers.IO) {
            runCatching {
                val spec = context.hostServices.buildShellCommand("$cmd 2>&1", root)
                val p = ProcessBuilder(spec.command).directory(File(spec.workingDirectory)).also { it.environment().putAll(spec.processEnv) }.start()
                val text = p.inputStream.bufferedReader().readText()
                p.waitFor() to text
            }.getOrElse { -1 to (it.message ?: "") }
        }
        if (code == 0) {
            ide.statusBar.set(STATUS_ID, "SFTP ✓ $name", "Hochgeladen nach ${c.target}")
        } else {
            ide.statusBar.set(STATUS_ID, "SFTP ✗ $name", out.lines().lastOrNull { it.isNotBlank() }?.take(MAX_TOOLTIP), "${context.pluginId}.test")
        }
    }

    private companion object {
        const val STATUS_ID = "sftp"
        const val MAX_TOOLTIP = 200

        fun rel(root: String, path: String): String =
            runCatching { File(path).canonicalFile.relativeTo(File(root).canonicalFile).invariantSeparatorsPath }.getOrDefault(File(path).name)
    }
}
