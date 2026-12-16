/**
 * Plugin: ARB-Editor (API 5, App-Prozess) – nach dem Vorbild von Flutter Intl / ARB Editor.
 */
package com.codeforge.plugin.arbeditor

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class ArbEditorPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        context.register(PluginUiPoints.SCREEN, ArbScreen(ArbState(s, ide)))
        ide.commands.register("open", "ARB-Editor öffnen", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, ArbScreen.ID))
            null
        }, "Flutter")
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }
}
