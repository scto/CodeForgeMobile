/**
 * Plugin: SVG-Werkzeuge (API 5, App-Prozess) – nach dem Vorbild von SVG (jock.svg).
 */
package com.codeforge.plugin.svgtools

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints

class SvgToolsPlugin : CodeForgePlugin {

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginUiExtensionPoints.PREVIEW, SvgPreview())
        ide.commands.register("minify", "SVG verkleinern", IdeCommandHandler {
            val precision = context.settings().getString("precision").toIntOrNull()?.coerceIn(0, MAX_PRECISION) ?: DEFAULT_PRECISION
            transform(ide) { Svg.minify(it, precision) }
        }, CATEGORY)
        ide.commands.register("pretty", "SVG formatieren", IdeCommandHandler { transform(ide, Svg::pretty) }, CATEGORY)
    }

    private suspend fun transform(ide: IdeApi, change: (String) -> String): String? {
        val snap = ide.editor.snapshot()
        val path = snap.path ?: return "Keine Datei geöffnet"
        if (!path.endsWith(".svg", ignoreCase = true) && "<svg" !in snap.text) return "Keine SVG-Datei"
        val before = snap.text.length
        val result = change(snap.text)
        if (result == snap.text) return "Keine Änderung"
        ide.editor.applyEdits(path, listOf(IdeTextEdit(0, snap.text.length, result)))
        return "${before} → ${result.length} Zeichen"
    }

    override fun onUnload() = Unit

    private companion object {
        const val CATEGORY = "SVG"
        const val DEFAULT_PRECISION = 3
        const val MAX_PRECISION = 8
    }
}
