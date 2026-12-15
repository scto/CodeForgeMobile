/**
 * Plugin: Todo Tree (API 5, App-Prozess)
 *
 * Seitenleiste „TODOs“: alle Markierungen des Projekts nach Datei gruppiert. Beim Speichern einer Datei wird nur diese
 * neu eingelesen; „Neu einlesen“ durchsucht das ganze Projekt.
 */
package com.codeforge.plugin.todotree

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

class TodoTreePlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = TodoState(s, ide) { settings(context) }
        context.register(PluginUiPoints.SIDEBAR, TodoSidebar(state))
        ide.commands.register("refresh", "TODOs neu einlesen", IdeCommandHandler {
            state.scan(ide.files.projectRoot())
            null
        }, "Todo Tree")
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.FileSaved -> state.rescanFile(event.path)
                is PluginEvent.ProjectOpened -> state.scan(event.rootPath)
                else -> Unit
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private fun settings(context: PluginContext): TodoSettings {
        val s = context.settings()
        return TodoSettings(
            tags = TodoSettings.list(s.getString("tags"), TodoSettings.DEFAULT_TAGS).map { it.uppercase() },
            exclude = TodoSettings.list(s.getString("exclude"), TodoSettings.DEFAULT_EXCLUDE).toSet(),
            maxFileBytes = (s.getString("maxFileKb").toLongOrNull() ?: TodoSettings.DEFAULT_MAX_KB) * TodoSettings.KB
        )
    }
}
