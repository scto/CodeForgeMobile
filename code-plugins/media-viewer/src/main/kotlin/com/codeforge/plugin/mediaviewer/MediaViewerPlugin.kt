/**
 * Plugin: Medien-Viewer (API 5, App-Prozess) – nach dem Vorbild von omni-viewer.
 */
package com.codeforge.plugin.mediaviewer

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File

class MediaViewerPlugin : CodeForgePlugin {
    @Volatile private var current: String? = null

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginUiPoints.SCREEN, MediaScreen { current })
        context.register(PluginUiExtensionPoints.PREVIEW, MediaPreview())
        ide.commands.register("open", "Im Medien-Viewer öffnen", IdeCommandHandler { args ->
            val path = args["path"] ?: ide.editor.snapshot().path
            when {
                path == null || !File(path).isFile -> "Keine Datei gewählt"
                !Media.isMedia(path) -> "Keine Audio- oder Videodatei"
                else -> {
                    current = path
                    ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, MediaScreen.ID))
                    null
                }
            }
        }, "Medien")
    }

    override fun onUnload() = Unit
}
