/**
 * Plugin: GitHub Actions (API 5, App-Prozess)
 *
 * Seitenleiste „Actions“ mit den Workflow-Läufen des Repositorys aus dem Remote „origin“ und ein Bildschirm je Lauf
 * (Jobs, Schritte, Log, Neustart, Abbruch). Zugriff mit einem GitHub-Token aus den Plugin-Einstellungen.
 */
package com.codeforge.plugin.ghactions

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class GitHubActionsPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = ActionsState(s, context) { ide.files.projectRoot() }
        context.register(PluginUiPoints.SIDEBAR, ActionsSidebar(state))
        context.register(PluginUiPoints.SCREEN, ActionsScreen(state))
        ide.commands.register("open", "GitHub Actions öffnen", IdeCommandHandler {
            state.refresh()
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, ActionsScreen.ID))
            null
        }, "GitHub Actions")
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }
}
