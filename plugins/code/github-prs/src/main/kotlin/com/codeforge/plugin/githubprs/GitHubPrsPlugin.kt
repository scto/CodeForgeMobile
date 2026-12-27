/**
 * Plugin: GitHub Pull Requests und Issues (API 5, App-Prozess)
 *
 * Nach dem Vorbild von GitHub Pull Requests and Issues (GitHub.vscode-pull-request-github, MIT – eigene Umsetzung):
 * Pull Requests und Issues des Repositorys aus „origin“ auflisten, Details mit Kommentaren, Dateien und Prüfungen,
 * kommentieren, schließen/öffnen, Issues anlegen, Pull-Request-Branch auschecken.
 */
package com.codeforge.plugin.githubprs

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

class GitHubPrsPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = PrState(s, context) { ide.files.projectRoot() }
        context.register(PluginUiPoints.SIDEBAR, PrSidebar(state, ide, context.pluginId))
        context.register(PluginUiPoints.SCREEN, DetailScreen(state))
        context.register(PluginUiPoints.SCREEN, NewIssueScreen(state) { state.showPulls(false) })
        ide.commands.register("refresh", "Pull Requests und Issues neu laden", IdeCommandHandler { state.refresh(); null }, "GitHub")
        ide.commands.register("newIssue", "Neues Issue …", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, NewIssueScreen.ID))
            null
        }, "GitHub")
        context.hostServices.addEventListener(PluginEventListener { event ->
            if (event is PluginEvent.ProjectOpened) state.refresh()
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }
}
