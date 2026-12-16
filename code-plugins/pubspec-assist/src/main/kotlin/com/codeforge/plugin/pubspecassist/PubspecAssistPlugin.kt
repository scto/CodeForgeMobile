/**
 * Plugin: Pubspec Assist (API 5, App-Prozess) – nach dem Vorbild von jeroen-meijer.pubspec-assist.
 */
package com.codeforge.plugin.pubspecassist

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class PubspecAssistPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        context.register(PluginUiPoints.SCREEN, PubScreen(PubState(s, ide)))
        ide.commands.register("open", "Pubspec Assist: Paket hinzufügen", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, PubScreen.ID))
            null
        }, "Flutter")
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }
}
