/**
 * Plugin: Bild einfügen (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Paste Image (mushan.vscode-paste-image, MIT – eigene Umsetzung): Bild aus Zwischenablage oder
 * Auswahl im Projekt speichern und an der Cursorposition verlinken.
 */
package com.codeforge.plugin.pasteimage

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints

class PasteImagePlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginUiPoints.SCREEN, PasteImageScreen(ide, context.settings()))
        ide.commands.register("open", "Bild einfügen …", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, PasteImageScreen.ID))
            null
        }, "Bild einfügen")
    }

    override fun onUnload() = Unit
}
