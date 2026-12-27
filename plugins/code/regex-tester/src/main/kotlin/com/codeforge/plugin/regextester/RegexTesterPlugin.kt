/**
 * Plugin: Regex-Tester (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Regex Previewer (chrmarti.regex) und regex101 – eigene Umsetzung: Ausdruck live an Text testen,
 * Treffer und Gruppen, Ersetzen-Vorschau, fertiger Code für Kotlin, Java, Dart und JavaScript.
 */
package com.codeforge.plugin.regextester

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints

class RegexTesterPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginUiPoints.SCREEN, RegexScreen(ide))
        ide.commands.register("open", "Regex-Tester öffnen", IdeCommandHandler {
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, RegexScreen.ID))
            null
        }, "Regex-Tester")
    }

    override fun onUnload() = Unit
}
