/**
 * Plugin: Hex-Editor (API 5, App-Prozess)
 *
 * Nach dem Vorbild von VS Code Hex Editor (microsoft/vscode-hexeditor): Hex- und Textspalte, Daten-Inspektor,
 * Suche nach Text oder Byte-Mustern (`??` als Platzhalter), Sprung zu Offset, Ersetzen/Einfügen/Löschen mit
 * Rückgängig und Speichern. Geöffnet wird über das Kontextmenü des Dateibaums („Im Hex-Editor öffnen“), das
 * Editor-Menü und die Befehlspalette; für Dateien im Editor gibt es zusätzlich die Vorschau „Hex-Ansicht“.
 */
package com.codeforge.plugin.hex

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.WorkbenchPoints
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class HexEditorPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val session = HexSession(s) { readSettings(context) }
        registerCommands(context, ide, session)
        val screen = HexEditorScreen(session)
        context.register(PluginUiPoints.SCREEN, screen)
        // API 9: als Editor der Werkbank – Binärdateien direkt, sonst über „Öffnen mit …“.
        context.register(WorkbenchPoints.EDITOR, HexEditorProvider(session))
        context.register(PluginUiPoints.EDITOR_VIEW, HexEditorView(screen, session))
        context.register(PluginUiExtensionPoints.PREVIEW, HexPreview(context.pluginId, ide))
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private fun registerCommands(context: PluginContext, ide: IdeApi, session: HexSession) {
        val open = { path: String? ->
            when {
                path.isNullOrBlank() -> "Keine Datei ausgewählt"
                !File(path).isFile -> "Nur Dateien lassen sich im Hex-Editor öffnen"
                else -> {
                    session.open(path)
                    ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, HexEditorScreen.ID))
                    null
                }
            }
        }
        ide.commands.register("open", "Im Hex-Editor öffnen", IdeCommandHandler { args ->
            open(args["path"] ?: ide.editor.snapshot().path)
        }, CATEGORY)
        ide.commands.register("openActive", "Aktive Datei im Hex-Editor öffnen", IdeCommandHandler {
            open(ide.editor.snapshot().path)
        }, CATEGORY)
    }

    private fun readSettings(context: PluginContext): HexSession.HexSettings {
        val s = context.settings()
        return HexSession.HexSettings(
            bytesPerRow = s.getString("bytesPerRow").toIntOrNull() ?: HexUiState.DEFAULT_BYTES_PER_ROW,
            uppercase = s.getString("uppercase").toBooleanStrictOrNull() ?: true,
            littleEndian = s.getString("littleEndian").toBooleanStrictOrNull() ?: true,
            maxFileMb = s.getString("maxFileMb").toIntOrNull() ?: DEFAULT_MAX_MB,
        )
    }

    private companion object {
        const val CATEGORY = "Hex-Editor"
        const val DEFAULT_MAX_MB = 32
    }
}
