/**
 * Plugin: PDF-Viewer (API 5, App-Prozess) – nach dem Vorbild von vscode-pdf.
 */
package com.codeforge.plugin.pdfviewer

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File

class PdfViewerPlugin : CodeForgePlugin {
    @Volatile private var current: String? = null

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginUiPoints.SCREEN, PdfScreen { current })
        context.register(PluginUiExtensionPoints.PREVIEW, PdfPreview())
        ide.commands.register("open", "Im PDF-Viewer öffnen", IdeCommandHandler { args ->
            val path = args["path"] ?: ide.editor.snapshot().path
            when {
                path == null || !File(path).isFile -> "Keine Datei gewählt"
                !path.endsWith(".pdf", ignoreCase = true) -> "Keine PDF-Datei"
                else -> {
                    current = path
                    ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, PdfScreen.ID))
                    null
                }
            }
        }, "PDF")
    }

    override fun onUnload() = Unit
}
