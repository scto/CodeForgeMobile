/**
 * Plugin: Dateiverlauf (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Git History (donjayamanne.githistory, MIT) und dem Dateiverlauf von GitLens: Commits der aktiven
 * Datei (auch über Umbenennungen, `git log --follow`), Änderungen je Commit, Vergleich mit dem aktuellen Stand und
 * Wiederherstellen einer Version (nach Rückfrage). Wechselt mit der aktiven Datei.
 */
package com.codeforge.plugin.gitfilehistory

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class GitFileHistoryPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = HistoryState(s, context)
        context.register(PluginUiPoints.SIDEBAR, HistorySidebar(state, ide))
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.EditorActivated -> if (event.path != state.ui.value.file) state.load(event.path)
                is PluginEvent.GitCommitted -> state.load(state.ui.value.file)
                else -> Unit
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }
}
