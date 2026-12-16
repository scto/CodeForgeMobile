/**
 * Plugin: Project Manager (API 8, App-Prozess)
 *
 * Nach dem Vorbild von Project Manager (alefragnani.project-manager, MIT): Favoriten anheften, zuletzt geöffnete
 * Projekte, automatisch gefundene Projekte (Gradle, Flutter, Rust, Go, Node, Python, CMake, Maven, Elixir, Git) in den
 * Suchordnern; Antippen wechselt das Projekt (`IdeNavTarget.OpenProject`, API 8).
 */
package com.codeforge.plugin.projectmanager

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class ProjectManagerPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = PmState(s, context, ide)
        context.register(PluginUiPoints.SIDEBAR, PmSidebar(state))
        context.register(PluginUiPoints.SCREEN, PmScreen(state))
        ide.commands.register("open", "Projekte anzeigen", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, PmScreen.ID))
            null
        }, "Project Manager")
        context.hostServices.addEventListener(PluginEventListener { event ->
            if (event is PluginEvent.ProjectOpened) state.opened(event.rootPath)
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }
}
