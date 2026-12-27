/**
 * Plugin: Archiv-Browser (API 5, App-Prozess)
 *
 * Nach dem Vorbild von ZipFS / VSCode Archive: ZIP-artige Archive und TAR durchsuchen, Texte ansehen, entpacken.
 */
package com.codeforge.plugin.archiveviewer

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File

class ArchiveViewerPlugin : CodeForgePlugin {
    @Volatile private var current: String? = null

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginUiPoints.SCREEN, ArchiveScreen { current })
        context.register(PluginUiExtensionPoints.PREVIEW, ArchivePreview())
        ide.commands.register("open", "Im Archiv-Browser öffnen", IdeCommandHandler { args ->
            val path = args["path"] ?: ide.editor.snapshot().path
            when {
                path == null || !File(path).isFile -> "Keine Datei gewählt"
                Archives.kindOf(path) == null -> "Kein unterstütztes Archiv"
                else -> {
                    current = path
                    ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, ArchiveScreen.ID))
                    null
                }
            }
        }, "Archiv")
    }

    override fun onUnload() = Unit
}
