/**
 * Plugin: Path Intellisense (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Path Intellisense (christian-kohler.path-intellisense, MIT): ergänzt Datei- und Ordnernamen in
 * Strings – relativ zur Datei (`./`, `../`), ab der Projektwurzel (`/`) oder ab beidem (`src/main/…`). Hover über
 * einem vorhandenen Pfad zeigt Typ und Größe.
 */
package com.codeforge.plugin.pathintellisense

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.CompletionProvider
import com.codeforge.libs.plugin_api.HoverProvider
import com.codeforge.libs.plugin_api.PluginCompletionItem
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginLanguagePoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PathIntellisensePlugin : CodeForgePlugin {

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginLanguagePoints.COMPLETION_PROVIDER, CompletionProvider { editor ->
            val ctx = PathIntellisense.contextAt(editor.text, editor.cursorOffset) ?: return@CompletionProvider emptyList()
            val settings = settings(context)
            withContext(Dispatchers.IO) {
                val dir = PathIntellisense.resolveDirectory(ctx, editor.filePath, ide.files.projectRoot())
                    ?: return@withContext emptyList()
                PathIntellisense.items(dir.listFiles()?.toList().orEmpty(), ctx.segment, settings)
                    .map { PluginCompletionItem(it.label, it.insertText, it.detail) }
            }
        })
        context.register(PluginLanguagePoints.HOVER_PROVIDER, HoverProvider { editor ->
            withContext(Dispatchers.IO) {
                PathIntellisense.hover(editor.text, editor.cursorOffset, editor.filePath, ide.files.projectRoot())
            }
        })
    }

    override fun onUnload() = Unit

    private fun settings(context: PluginContext): PathSettings {
        val s = context.settings()
        return PathSettings(
            showHidden = s.getString("showHidden").toBooleanStrictOrNull() ?: false,
            stripExtensions = s.getString("stripExtensions").split(',').map { it.trim().removePrefix(".") }
                .filter { it.isNotEmpty() }.toSet(),
        )
    }
}
