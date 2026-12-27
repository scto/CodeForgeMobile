/**
 * Plugin: Office-Viewer (API 5, App-Prozess) – nach dem Vorbild von Office Viewer (cweijan).
 */
package com.codeforge.plugin.officeviewer

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File

class OfficeViewerPlugin : CodeForgePlugin {
    @Volatile private var current: String? = null

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginUiPoints.SCREEN, OfficeScreen { current })
        context.register(PluginUiExtensionPoints.PREVIEW, OfficePreview())
        ide.commands.register("open", "Im Office-Viewer öffnen", IdeCommandHandler { args ->
            val path = args["path"] ?: ide.editor.snapshot().path
            when {
                path == null || !File(path).isFile -> "Keine Datei gewählt"
                File(path).extension.lowercase() !in setOf("docx", "xlsx", "pptx") -> "Keine DOCX-, XLSX- oder PPTX-Datei"
                else -> {
                    current = path
                    ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, OfficeScreen.ID))
                    null
                }
            }
        }, "Office")
    }

    override fun onUnload() = Unit
}
