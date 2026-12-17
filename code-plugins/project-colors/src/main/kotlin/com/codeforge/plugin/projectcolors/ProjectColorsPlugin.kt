/**
 * Plugin: Projektfarben (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Peacock (johnpapa.vscode-peacock, MIT – eigene Umsetzung): Farbmarke je Projekt in der
 * Statusleiste und optional ein gemerktes Farbschema der App, das beim Öffnen des Projekts gesetzt wird.
 */
package com.codeforge.plugin.projectcolors

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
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
import java.io.File

class ProjectColorsPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val pick = "${context.pluginId}.pick"
        val category = "Projektfarben"
        ide.commands.register("pick", "Projektfarbe wählen …", IdeCommandHandler {
            val choice = context.feedback().choose("Projektfarbe", Swatch.entries.map { "${it.mark}  ${it.label}" }) ?: return@IdeCommandHandler null
            save(ide, read(ide).copy(swatch = Swatch.entries[choice]))
            show(ide, pick)
            "Projektfarbe: ${Swatch.entries[choice].label}"
        }, category)
        ide.commands.register("rememberScheme", "Aktuelles Farbschema für dieses Projekt merken", IdeCommandHandler {
            val scheme = ide.settings.get(SCHEME_KEY)?.takeIf { it.isNotBlank() } ?: return@IdeCommandHandler "Kein Farbschema gesetzt"
            save(ide, read(ide).copy(scheme = scheme))
            "Gemerkt: $scheme"
        }, category)
        ide.commands.register("clear", "Projektfarbe entfernen", IdeCommandHandler {
            save(ide, ProjectColor())
            ide.statusBar.remove(STATUS_ID)
            null
        }, category)
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.ProjectOpened -> s.launch { onOpened(ide, pick, context.settings().getBoolean("switchScheme")) }
                is PluginEvent.ProjectClosed -> ide.statusBar.remove(STATUS_ID)
                else -> Unit
            }
        })
        s.launch { show(ide, pick) }
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private suspend fun onOpened(ide: IdeApi, pick: String, switchScheme: Boolean) {
        val c = show(ide, pick)
        val scheme = c.scheme ?: return
        if (switchScheme && ide.settings.get(SCHEME_KEY) != scheme) ide.settings.set(SCHEME_KEY, scheme)
    }

    private fun show(ide: IdeApi, pick: String): ProjectColor {
        val root = ide.files.projectRoot() ?: return ProjectColor()
        val c = read(ide)
        val text = ProjectColorFile.status(c, File(root).name)
        if (text == null) ide.statusBar.remove(STATUS_ID) else ide.statusBar.set(STATUS_ID, text, "Projektfarbe – antippen zum Ändern", pick, PRIORITY)
        return c
    }

    private fun read(ide: IdeApi): ProjectColor =
        runCatching { if (ide.files.exists(ProjectColorFile.PATH)) ProjectColorFile.parse(ide.files.read(ProjectColorFile.PATH)) else null }
            .getOrNull() ?: ProjectColor()

    private suspend fun save(ide: IdeApi, c: ProjectColor) {
        if (c == ProjectColor()) {
            if (ide.files.exists(ProjectColorFile.PATH)) ide.files.delete(ProjectColorFile.PATH)
        } else {
            ide.files.write(ProjectColorFile.PATH, ProjectColorFile.format(c))
        }
    }

    private companion object {
        const val STATUS_ID = "project-color"
        const val SCHEME_KEY = "theme.colorScheme"
        const val PRIORITY = 100
    }
}
