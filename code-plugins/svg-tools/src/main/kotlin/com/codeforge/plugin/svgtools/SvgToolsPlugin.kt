/**
 * Plugin: SVG-Studio (API 9, App-Prozess)
 *
 * SVG-Dateien ansehen, bearbeiten und anlegen: Vorschau mit Zoom und Hintergrundwahl, Code mit Live-Vorschau und
 * Formen zum Einfügen, Farben überall ersetzen, Elementbaum mit Attribut-Editor, Export als Android Vector Drawable,
 * Compose-ImageVector, PNG (frei oder je Dichte) und Data-URI, Verkleinern und Formatieren. `.svg` aus dem
 * Dateibaum öffnet die App direkt im Studio (abschaltbar), sonst über „Öffnen mit …“ und die Befehle.
 */
package com.codeforge.plugin.svgtools

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.core.domain.extension.ide.IdeTextEdit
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

class SvgToolsPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    @Volatile private var newFileDir: String? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val session = SvgSession(s, ide)
        val precision = {
            context.settings().getString("precision").toIntOrNull()?.coerceIn(0, MAX_PRECISION) ?: DEFAULT_PRECISION
        }
        val direct = { context.settings().getString("openDirectly").toBooleanStrictOrNull() ?: true }
        val parts = SvgStudioParts(session, SvgExporter(session) { ide.files.projectRoot() }, ide, precision)
        context.register(PluginUiExtensionPoints.PREVIEW, SvgPreview())
        context.register(PluginUiPoints.SCREEN, SvgStudioScreen(parts))
        context.register(PluginUiPoints.SCREEN, SvgNewScreen(parts, { newFileDir ?: ide.files.projectRoot() }, context.pluginId))
        context.register(WorkbenchPoints.EDITOR, SvgEditorProvider(session, direct))
        context.register(PluginUiPoints.EDITOR_VIEW, SvgStudioView(parts))
        registerCommands(context, ide, session, precision)
    }

    private fun registerCommands(context: PluginContext, ide: IdeApi, session: SvgSession, precision: () -> Int) {
        ide.commands.register("open", "Im SVG-Studio öffnen", IdeCommandHandler { args ->
            val path = args["path"] ?: ide.editor.snapshot().path
            when {
                path == null || !File(path).isFile -> "Keine Datei gewählt"
                !path.endsWith(".svg", ignoreCase = true) -> "Keine SVG-Datei"
                else -> {
                    session.open(path)
                    ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, SvgStudioScreen.ID))
                    null
                }
            }
        }, CATEGORY)
        ide.commands.register("new", "Neue SVG-Datei", IdeCommandHandler { args ->
            val target = args["path"]?.let(::File)
            newFileDir = (if (target?.isDirectory == true) target else target?.parentFile)?.absolutePath
            ide.navigation.navigate(IdeNavTarget.PluginScreen(context.pluginId, SvgNewScreen.ID))
            null
        }, CATEGORY)
        ide.commands.register("minify", "SVG verkleinern", IdeCommandHandler {
            val digits = precision()
            transform(ide) { Svg.minify(it, digits) }
        }, CATEGORY)
        ide.commands.register("pretty", "SVG formatieren", IdeCommandHandler { transform(ide, Svg::pretty) }, CATEGORY)
    }

    private suspend fun transform(ide: IdeApi, change: (String) -> String): String? {
        val snap = ide.editor.snapshot()
        val path = snap.path ?: return "Keine Datei geöffnet"
        if (!path.endsWith(".svg", ignoreCase = true) && "<svg" !in snap.text) return "Keine SVG-Datei"
        val result = change(snap.text)
        if (result == snap.text) return "Keine Änderung"
        ide.editor.applyEdits(path, listOf(IdeTextEdit(0, snap.text.length, result)))
        return savings(snap.text, result)
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private companion object {
        const val CATEGORY = "SVG"
        const val DEFAULT_PRECISION = 3
        const val MAX_PRECISION = 8
    }
}
