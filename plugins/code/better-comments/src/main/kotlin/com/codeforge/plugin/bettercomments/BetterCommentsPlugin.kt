/**
 * Plugin: Better Comments (API 8, App-Prozess)
 *
 * Nach dem Vorbild von Better Comments (aaron-bond.better-comments, MIT): Kommentare mit `!` (Warnung), `?` (Frage),
 * `//` (auskommentiert), `TODO` und `*` (Hervorhebung) werden farbig hinterlegt. Kennzeichen und Farben einstellbar.
 * Die Schriftfarbe bleibt die des Editor-Themes (API 8 färbt den Hintergrund).
 */
package com.codeforge.plugin.bettercomments

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.TextDecorationProvider

class BetterCommentsPlugin : CodeForgePlugin {
    override fun onLoad(context: PluginContext) {
        context.register(PluginAnnotationPoints.TEXT_DECORATION_PROVIDER, TextDecorationProvider { editor ->
            val settings = context.settings()
            if (settings.getString("enabled").toBooleanStrictOrNull() == false) return@TextDecorationProvider emptyList()
            val tags = CommentTags.parseTags(settings.getString("tags").ifBlank { CommentTags.DEFAULT_TAGS })
            val alpha = settings.getString("opacity").toIntOrNull()?.coerceIn(MIN_OPACITY, MAX_OPACITY) ?: DEFAULT_OPACITY
            CommentTags.decorations(editor.text, CodeScan.language(editor.languageId, editor.filePath), tags, alpha * 255 / 100)
        })
    }

    override fun onUnload() = Unit

    private companion object {
        const val DEFAULT_OPACITY = 22
        const val MIN_OPACITY = 5
        const val MAX_OPACITY = 80
    }
}
