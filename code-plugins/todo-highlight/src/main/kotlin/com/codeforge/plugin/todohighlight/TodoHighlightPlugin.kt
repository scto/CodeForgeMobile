/**
 * Plugin: TODO Highlight (API 8, App-Prozess)
 *
 * Nach dem Vorbild von TODO Highlight (wayou.vscode-todo-highlight, MIT): TODO, FIXME, BUG, HACK, XXX, NOTE und REVIEW
 * werden farbig hinterlegt und umrahmt – standardmäßig nur in Kommentaren. Schlüsselwörter und Farben einstellbar.
 */
package com.codeforge.plugin.todohighlight

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.TextDecorationProvider

class TodoHighlightPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        context.register(PluginAnnotationPoints.TEXT_DECORATION_PROVIDER, TextDecorationProvider { editor ->
            val s = context.settings()
            if (s.getString("enabled").toBooleanStrictOrNull() == false) return@TextDecorationProvider emptyList()
            TodoMarks.decorations(
                text = editor.text,
                language = CodeScan.language(editor.languageId, editor.filePath),
                keywords = TodoMarks.parseKeywords(s.getString("keywords").ifBlank { TodoMarks.DEFAULT_KEYWORDS }),
                onlyComments = s.getString("onlyComments").toBooleanStrictOrNull() ?: true,
                caseSensitive = s.getString("caseSensitive").toBooleanStrictOrNull() ?: true,
            )
        })
    }

    override fun onUnload() = Unit
}
