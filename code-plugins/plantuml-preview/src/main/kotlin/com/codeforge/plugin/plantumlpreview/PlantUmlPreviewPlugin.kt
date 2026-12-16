/**
 * Plugin: PlantUML-Vorschau (API 5, App-Prozess) – nach dem Vorbild von PlantUML (jebbs.plantuml).
 */
package com.codeforge.plugin.plantumlpreview

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints

class PlantUmlPreviewPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        context.register(PluginUiExtensionPoints.PREVIEW, PlantUmlPreview {
            context.settings().getString("server").trim().takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: DEFAULT
        })
    }

    override fun onUnload() = Unit

    private companion object {
        const val DEFAULT = "https://www.plantuml.com/plantuml"
    }
}
