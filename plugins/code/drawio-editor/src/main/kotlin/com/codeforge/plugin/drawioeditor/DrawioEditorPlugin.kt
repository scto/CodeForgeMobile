/**
 * Plugin: draw.io-Editor (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Draw.io Integration (hediet.vscode-drawio, GPL-3.0 – hier eigene Umsetzung): .drawio/.dio sowie
 * bearbeitbare .drawio.svg/.drawio.png im eingebetteten draw.io-Editor (embed.diagrams.net, JSON-Protokoll) bearbeiten;
 * Speichern schreibt XML bzw. das Bild mit eingebettetem Diagramm zurück, optional automatisch. Themen, Skizzen-Stil,
 * Raster, Formeln und eigene Bibliotheken über die Plugin-Einstellungen; Export als SVG/PNG neben die Datei.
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
        val options = {
            val st = context.settings()
            fun flag(key: String, default: Boolean) = st.getString(key).toBooleanStrictOrNull() ?: default
            DrawioOptions(
                autosave = flag("autosave", false),
                theme = Drawio.Theme.entries.firstOrNull { it.name.equals(st.getString("theme"), ignoreCase = true) } ?: Drawio.Theme.AUTO,
                sketch = flag("sketch", false),
                grid = flag("grid", true),
                math = flag("math", false),
                libraries = st.getString("libraries").split('\n', ',', ' ').filter { it.isNotBlank() },
            )
        }
        context.register(PluginUiPoints.SCREEN, DrawioScreen({ current }, options))
        val open = { path: String ->
            current = path
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, DrawioScreen.ID))
        }
        ide.commands.register("open", "Im draw.io-Editor öffnen", IdeCommandHandler { args ->
            val path = args["path"] ?: ide.editor.snapshot().path
            when {
                path == null || !File(path).isFile -> "Keine Datei gewählt"
                !Drawio.isDiagram(path) -> "Keine .drawio-, .drawio.svg- oder .drawio.png-Datei"
                else -> open(path).let { null }
            }
        }, "draw.io")
        val create = { args: Map<String, String>, format: Drawio.Format ->
            val root = ide.files.projectRoot()
            if (root == null) {
                "Kein Projekt geöffnet"
            } else {
                val dir = args["path"]?.let(::File)?.let { if (it.isDirectory) it else it.parentFile } ?: File(root)
                val file = Drawio.freeFile(dir, "diagramm", format.suffix)
                runCatching { file.writeText(if (format == Drawio.Format.DRAWIO) Drawio.EMPTY else "") }
                    .fold({ open(file.absolutePath).let { null } }, { "Anlegen fehlgeschlagen: ${it.message}" })
            }
        }
        ide.commands.register("new", "Neues draw.io-Diagramm", IdeCommandHandler { args ->
            val format = Drawio.Format.entries.firstOrNull { it.name.equals(args["format"], ignoreCase = true) } ?: Drawio.Format.DRAWIO
            create(args, format)
        }, "draw.io")
        ide.commands.register("newSvg", "Neues draw.io-Diagramm als bearbeitbares SVG", IdeCommandHandler { args ->
            create(args, Drawio.Format.SVG)
        }, "draw.io")
        ide.commands.register("newPng", "Neues draw.io-Diagramm als bearbeitbares PNG", IdeCommandHandler { args ->
            create(args, Drawio.Format.PNG)
        }, "draw.io")
    }

    override fun onUnload() = Unit
}
