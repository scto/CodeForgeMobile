/**
 * Plugin: Conventional Commits (API 5, App-Prozess)
 *
 * Nach dem Vorbild von vivaxy.vscode-conventional-commits: Commit-Nachrichten per Formular.
 */
package com.codeforge.plugin.conventionalcommits

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class ConventionalCommitsPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = CommitState(s, context, ide)
        context.register(PluginUiPoints.SCREEN, CommitScreen(state))
        ide.commands.register("open", "Conventional Commit erstellen", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, CommitScreen.ID))
            null
        }, "Git")
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }
}
