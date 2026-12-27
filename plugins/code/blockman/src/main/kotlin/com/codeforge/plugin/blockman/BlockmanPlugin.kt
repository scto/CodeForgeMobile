/**
 * Plugin: Blockman (API 8, App-Prozess)
 *
 * Nach dem Vorbild von Blockman (leodevbro.blockman, MIT): Code-Blöcke ({ … }, wahlweise auch ( … ) und [ … ]) werden
 * als hinterlegte Kästen ab der Einrückung dargestellt; verschachtelte Blöcke werden zur Tiefe hin kräftiger, der Block
 * um den Cursor samt Eltern hervorgehoben. Rahmen pro Kasten sind mit API 8 nicht möglich (nur Bereichsfarben).
 */
package com.codeforge.plugin.blockman

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.TextDecorationProvider

class BlockmanPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        context.register(PluginAnnotationPoints.TEXT_DECORATION_PROVIDER, TextDecorationProvider { editor ->
            val s = context.settings()
            if (s.getString("enabled").toBooleanStrictOrNull() == false) return@TextDecorationProvider emptyList()
            val pairs = buildString {
                append("{}")
                if (s.getString("parentheses").toBooleanStrictOrNull() == true) append("()")
                if (s.getString("squareBrackets").toBooleanStrictOrNull() == true) append("[]")
            }
            val alpha = (s.getString("opacity").toIntOrNull()?.coerceIn(1, MAX_OPACITY) ?: DEFAULT_OPACITY) * 255 / 100
            val blocks = Blocks.blocks(editor.text, CodeScan.language(editor.languageId, editor.filePath), pairs)
            Blocks.decorations(
                text = editor.text,
                blocks = blocks,
                cursor = editor.cursorOffset,
                colors = Colors.list(s.getString("colors"), Blocks.DEFAULT_COLORS),
                alpha = alpha,
                focusAlpha = (alpha * 2).coerceAtMost(255),
                max = MAX_DECORATIONS,
            )
        })
    }

    override fun onUnload() = Unit

    private companion object {
        const val DEFAULT_OPACITY = 6
        const val MAX_OPACITY = 30
        const val MAX_DECORATIONS = 4_800
    }
}
