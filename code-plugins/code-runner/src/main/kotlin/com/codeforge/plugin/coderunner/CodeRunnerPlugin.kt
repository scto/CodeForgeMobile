/**
 * Plugin: Code Runner (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Code Runner (formulahendry.code-runner): führt die aktive Datei im Terminal aus.
 */
package com.codeforge.plugin.coderunner

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext

class CodeRunnerPlugin : CodeForgePlugin {

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        ide.commands.register("run", "Code ausführen", IdeCommandHandler {
            val snap = ide.editor.snapshot()
            val path = snap.path ?: return@IdeCommandHandler "Keine Datei geöffnet"
            val settings = context.settings()
            val cmd = Runners.commandFor(path, Runners.parseOverrides(settings.getString("overrides")))
                ?: return@IdeCommandHandler "Keine Ausführung für .${path.substringAfterLast('.', "")} – in den Einstellungen festlegen"
            if ((settings.getString("saveFirst").toBooleanStrictOrNull() ?: true) && snap.dirty) ide.editor.save(path)
            ide.navigation.navigate(IdeNavTarget.Terminal(cmd))
            null
        }, "Code Runner")
    }

    override fun onUnload() = Unit
}
