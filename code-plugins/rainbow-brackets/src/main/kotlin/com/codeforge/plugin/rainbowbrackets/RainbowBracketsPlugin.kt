/**
 * Plugin: Rainbow Brackets (API 8, App-Prozess)
 *
 * Nach dem Vorbild der Klammerpaar-Färbung (Bracket Pair Colorizer, VS Code): (), [] und {} werden je Tiefe in einer
 * eigenen Farbe hinterlegt und umrahmt; Klammern ohne Partner rot. Klammern in Zeichenketten und Kommentaren zählen
 * nicht. Farben und Deckkraft einstellbar.
 */
package com.codeforge.plugin.rainbowbrackets

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.TextDecorationProvider

class RainbowBracketsPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        context.register(PluginAnnotationPoints.TEXT_DECORATION_PROVIDER, TextDecorationProvider { editor ->
            val s = context.settings()
            if (s.getString("enabled").toBooleanStrictOrNull() == false) return@TextDecorationProvider emptyList()
            val alpha = (s.getString("opacity").toIntOrNull()?.coerceIn(0, MAX_OPACITY) ?: DEFAULT_OPACITY) * 255 / 100
            BracketPairs.decorations(
                text = editor.text,
                language = CodeScan.language(editor.languageId, editor.filePath),
                colors = Colors.list(s.getString("colors"), BracketPairs.DEFAULT_COLORS),
                alpha = alpha,
                max = MAX_DECORATIONS,
            )
        })
    }

    override fun onUnload() = Unit

    private companion object {
        const val DEFAULT_OPACITY = 25
        const val MAX_OPACITY = 80
        const val MAX_DECORATIONS = 5_000
    }
}
