/**
 * Plugin: Flutter-Generatoren (API 5, App-Prozess) – nach bloc (FelixAngelov.bloc) und Riverpod-Snippets.
 */
package com.codeforge.plugin.fluttergen

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class FlutterGeneratorsPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = GeneratorState(s, ide)
        context.register(PluginUiPoints.SCREEN, GeneratorScreen(state))
        ide.commands.register("open", "Flutter: Bloc/Cubit/Riverpod erzeugen", IdeCommandHandler { args ->
            args["path"]?.let { p -> state.preset(if (File(p).isDirectory) p else File(p).parent) }
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, GeneratorScreen.ID))
            null
        }, "Flutter")
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }
}
