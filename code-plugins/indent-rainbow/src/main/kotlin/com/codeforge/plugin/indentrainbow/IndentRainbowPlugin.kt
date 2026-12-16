/**
 * Plugin: Indent Rainbow (API 8, App-Prozess)
 *
 * Nach dem Vorbild von indent-rainbow (oderwat.indent-rainbow, MIT): jede Einrückungsstufe am Zeilenanfang wird in
 * einer eigenen, zarten Farbe hinterlegt; Einrückungen, die nicht zur Breite passen oder Tabs und Leerzeichen
 * mischen, rot. Breite automatisch erkannt oder fest eingestellt.
 */
package com.codeforge.plugin.indentrainbow

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.TextDecorationProvider

class IndentRainbowPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        context.register(PluginAnnotationPoints.TEXT_DECORATION_PROVIDER, TextDecorationProvider { editor ->
            val s = context.settings()
            if (s.getString("enabled").toBooleanStrictOrNull() == false) return@TextDecorationProvider emptyList()
            val tab = s.getString("tabSize").toIntOrNull()?.takeIf { it in 1..MAX_TAB } ?: IndentLevels.detectTabSize(editor.text)
            val alpha = (s.getString("opacity").toIntOrNull()?.coerceIn(0, MAX_OPACITY) ?: DEFAULT_OPACITY) * 255 / 100
            val errors = s.getString("showErrors").toBooleanStrictOrNull() ?: true
            IndentLevels.decorations(
                text = editor.text,
                tabSize = tab,
                colors = Colors.list(s.getString("colors"), IndentLevels.DEFAULT_COLORS),
                alpha = alpha,
                errorAlpha = if (errors) ERROR_ALPHA else 0,
                max = MAX_DECORATIONS,
            ).filter { it.background ushr 24 != 0 }
        })
    }

    override fun onUnload() = Unit

    private companion object {
        const val DEFAULT_OPACITY = 10
        const val MAX_OPACITY = 60
        const val MAX_TAB = 16
        const val ERROR_ALPHA = 0x4D
        const val MAX_DECORATIONS = 5_000
    }
}
