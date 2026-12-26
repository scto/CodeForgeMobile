/**
 * Plugin: Composable Map (API 5, App-Prozess)
 *
 * Seitenleiste „Composables“ mit dem Aufrufbaum aller `@Composable`-Funktionen des Projekts und Export der Übersicht
 * als SVG und PNG (Befehl „Composable-Übersicht als SVG und PNG exportieren“, Zielordner einstellbar).
 */
package com.codeforge.plugin.composablemap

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

class ComposableMapPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val settings = { settings(context) }
        val state = ComposableMapState(s, ide, { context.hostServices.showMessage(it) }, settings)
        context.register(PluginUiPoints.SIDEBAR, ComposableSidebar(state, settings))
        ide.commands.register("refresh", "Composables neu einlesen", IdeCommandHandler {
            state.scan()
            null
        }, CATEGORY)
        ide.commands.register("export", "Composable-Übersicht als SVG und PNG exportieren", IdeCommandHandler {
            state.export()
            null
        }, CATEGORY)
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.FileSaved -> state.onFileSaved(event.path)
                is PluginEvent.ProjectOpened -> state.scan(event.rootPath)
                else -> Unit
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private fun settings(context: PluginContext): MapSettings {
        val s = context.settings()
        val exclude = s.getString("exclude").split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        return MapSettings(
            scan = ScanOptions(
                exclude = exclude.ifEmpty { ScanOptions.DEFAULT_EXCLUDE },
                includeTests = s.getBoolean("includeTests"),
            ),
            includePreviews = s.getBoolean("includePreviews"),
            includePrivate = s.getString("includePrivate").toBooleanStrictOrNull() ?: true,
            includeValueFunctions = s.getBoolean("includeValueFunctions"),
            theme = if (s.getString("theme") == "dark") MapTheme.DARK else MapTheme.LIGHT,
            outputDir = s.getString("outputDir").ifBlank { MapSettings.DEFAULT_OUTPUT },
        )
    }

    private companion object {
        const val CATEGORY = "Composable Map"
    }
}
