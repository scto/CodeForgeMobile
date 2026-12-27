/**
 * Plugin: draw.io-Editor (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Draw.io Integration (hediet.vscode-drawio, GPL-3.0 – hier eigene Umsetzung): .drawio/.dio-Dateien
 * im eingebetteten draw.io-Editor (embed.diagrams.net, JSON-Protokoll) bearbeiten; Speichern schreibt das XML zurück in
 * die Datei, optional automatisch. Neue Diagramme über die Befehlspalette.
 */
package com.codeforge.plugin.drawioeditor

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File

class DrawioEditorPlugin : CodeForgePlugin {
    @Volatile private var current: String? = null

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        val options = { DrawioOptions(autosave = context.settings().getString("autosave").toBooleanStrictOrNull() ?: false) }
        context.register(PluginUiPoints.SCREEN, DrawioScreen({ current }, options))
        val open = { path: String ->
            current = path
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, DrawioScreen.ID))
        }
        ide.commands.register("open", "Im draw.io-Editor öffnen", IdeCommandHandler { args ->
            val path = args["path"] ?: ide.editor.snapshot().path
            when {
                path == null || !File(path).isFile -> "Keine Datei gewählt"
                !Drawio.isDiagram(path) -> "Keine .drawio-Datei"
                else -> open(path).let { null }
            }
        }, "draw.io")
        ide.commands.register("new", "Neues draw.io-Diagramm", IdeCommandHandler { args ->
            val root = ide.files.projectRoot() ?: return@IdeCommandHandler "Kein Projekt geöffnet"
            val dir = args["path"]?.let(::File)?.let { if (it.isDirectory) it else it.parentFile } ?: File(root)
            val file = generateSequence(1) { it + 1 }.map { File(dir, if (it == 1) "diagramm.drawio" else "diagramm-$it.drawio") }
                .first { !it.exists() }
            runCatching { file.writeText(Drawio.EMPTY) }.fold({ open(file.absolutePath).let { null } }, { "Anlegen fehlgeschlagen: ${it.message}" })
        }, "draw.io")
    }

    override fun onUnload() = Unit
}
