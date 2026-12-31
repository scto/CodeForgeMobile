/**
 * Plugin: Empfehlungen (API 5, App-Prozess)
 *
 * Wie „Empfohlene Erweiterungen“ in VS Code: schlägt für den geöffneten Workspace passende Plugins vor – aus
 * `.codeforge/extensions.json`, aus `.vscode/extensions.json` (auf CodeForge-Plugins abgebildet) und aus den
 * Dateien des Projekts (Gradle, Flutter, Node, Rust, Go, Python, CMake, Markdown, draw.io …). „Holen“ öffnet den Store,
 * „Für Workspace empfehlen“ und „Ausblenden“ pflegen die extensions.json.
 */
package com.codeforge.plugin.recommendations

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

class RecommendationsPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val show = { ide.navigation.navigate(IdeNavTarget.SidebarView("${context.pluginId}/${RecommendationsSidebar.ID}")) }
        val state = RecommendationsState(s, ide) { open ->
            val bar = runCatching { ide.statusBar }.getOrNull() ?: return@RecommendationsState
            if (open > 0 && context.settings().getString("statusBar") != "false") {
                bar.set(STATUS_ID, "💡 $open", "$open empfohlene Plugins für diesen Workspace", "show")
            } else {
                bar.remove(STATUS_ID)
            }
        }
        context.register(PluginUiPoints.SIDEBAR, RecommendationsSidebar(state))
        ide.commands.register("show", "Empfohlene Plugins anzeigen", IdeCommandHandler { show(); null }, CATEGORY)
        ide.commands.register("refresh", "Empfehlungen neu ermitteln", IdeCommandHandler {
            state.refresh(); null
        }, CATEGORY)
        context.hostServices.addEventListener(PluginEventListener { event ->
            if (event is PluginEvent.ProjectOpened) state.refresh(event.rootPath)
        })
        ide.files.projectRoot()?.let(state::refresh)
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private companion object {
        const val CATEGORY = "Empfehlungen"
        const val STATUS_ID = "open"
    }
}
