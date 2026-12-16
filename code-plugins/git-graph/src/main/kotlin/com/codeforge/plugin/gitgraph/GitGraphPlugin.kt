/**
 * Plugin: Git Graph (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Git Graph (mhutchie.git-graph): Commit-Graph aller Branches mit Spuren, Branch-, Remote- und
 * Tag-Schildchen; Antippen zeigt Nachricht, Autor und geänderte Dateien und bietet Auschecken, Branch/Tag erstellen,
 * Cherry-Pick, Revert und Reset (soft/mixed/hard, mit Rückfrage).
 */
package com.codeforge.plugin.gitgraph

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class GitGraphPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = GraphState(s, context, ide)
        context.register(PluginUiPoints.SIDEBAR, GraphSidebar(state))
        context.register(PluginUiPoints.SCREEN, GraphScreen(state))
        ide.commands.register("refresh", "Git Graph aktualisieren", IdeCommandHandler { state.load(); null }, "Git Graph")
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.ProjectOpened -> state.load(event.rootPath)
                else -> Unit
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }
}
