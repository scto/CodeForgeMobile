/**
 * Plugin: Lokale Historie (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Local History (xyz.local-history, MIT): legt bei jedem Speichern einen Stand der Datei an –
 * außerhalb des Projekts unter ~/.local/share/codeforge/local-history – und zeigt die Stände der aktiven Datei in der
 * Seitenleiste „Historie“ mit Diff und Wiederherstellen. Hilft ohne Git und zwischen zwei Commits.
 */
package com.codeforge.plugin.localhistory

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

class LocalHistoryPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = HistoryState(s, context, ide) { settings(context) }
        context.register(PluginUiPoints.SIDEBAR, HistorySidebar(state))
        context.register(PluginUiPoints.SCREEN, HistoryScreen(state))
        ide.commands.register("snapshot", "Lokale Historie: Stand jetzt sichern", IdeCommandHandler {
            ide.editor.snapshot().path?.let(state::record)
            null
        }, CATEGORY)
        ide.commands.register("open", "Lokale Historie öffnen", IdeCommandHandler {
            state.refresh()
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, HistoryScreen.ID))
            null
        }, CATEGORY)
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.FileSaved -> state.record(event.path)
                is PluginEvent.EditorActivated -> state.refresh(event.path)
                else -> Unit
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private fun settings(context: PluginContext): HistorySettings {
        val s = context.settings()
        val exclude = s.getString("exclude").split(',').map { it.trim() }.filter { it.isNotEmpty() }
        return HistorySettings(
            enabled = s.getString("enabled").toBooleanStrictOrNull() ?: true,
            limits = HistoryLimits(
                maxEntries = s.getString("maxEntries").toIntOrNull()?.coerceIn(MIN_ENTRIES, MAX_ENTRIES) ?: DEFAULT_ENTRIES,
                maxAgeDays = s.getString("maxAgeDays").toIntOrNull()?.coerceIn(1, MAX_DAYS) ?: DEFAULT_DAYS,
                maxFileBytes = (s.getString("maxFileKb").toLongOrNull()?.coerceIn(MIN_KB, MAX_KB) ?: DEFAULT_KB) * KB,
            ),
            exclude = exclude.ifEmpty { HistorySettings.DEFAULT_EXCLUDE }.toSet(),
        )
    }

    private companion object {
        const val CATEGORY = "Lokale Historie"
        const val MIN_ENTRIES = 5
        const val MAX_ENTRIES = 500
        const val DEFAULT_ENTRIES = 50
        const val MAX_DAYS = 365
        const val DEFAULT_DAYS = 30
        const val MIN_KB = 16L
        const val MAX_KB = 8192L
        const val DEFAULT_KB = 1024L
        const val KB = 1024L
    }
}
