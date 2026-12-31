/**
 * Plugin: Decompiler (API 5, App-Prozess)
 *
 * `.class`/`.jar` mit CFR, `.dex`/`.apk`/`.aar`/`.aab` mit JADX dekompilieren; Ergebnis als Ordner neben der Datei.
 */
package com.codeforge.plugin.decompiler

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File

class DecompilerPlugin : CodeForgePlugin {
    @Volatile private var current: String? = null

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        val decompiler = Decompiler()
        context.register(PluginUiPoints.SCREEN, DecompilerScreen(decompiler, { current }) { path -> ide.editor.open(path) })
        ide.commands.register("decompile", "Dekompilieren", IdeCommandHandler { args ->
            val path = args["path"] ?: ide.editor.snapshot().path
            when {
                path == null || !File(path).isFile -> "Keine Datei gewählt"
                Decompiler.kindOf(File(path)) == null -> "Keine .class/.jar/.dex/.apk/.aar-Datei"
                else -> {
                    current = path
                    ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, DecompilerScreen.ID))
                    null
                }
            }
        }, "Decompiler")
    }

    override fun onUnload() = Unit
}
