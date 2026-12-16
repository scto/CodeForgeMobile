/**
 * Plugin: Auto Rename Tag (API 7, App-Prozess)
 *
 * Nach dem Vorbild von Auto Rename Tag (formulahendry.auto-rename-tag, MIT): wird der Name eines öffnenden oder
 * schließenden Tags geändert, zieht der Partner nach – in HTML, XML (Android-Layouts), Vue, Svelte, JSX/TSX, PHP.
 * Die App meldet Textänderungen gebündelt an Zeilenhinweis-Quellen (API 7); dieses Plugin nutzt den Aufruf nur als
 * Änderungssignal (keine Hinweise) und setzt den Partner über die Editor-API um.
 */
package com.codeforge.plugin.autorenametag

import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import java.util.concurrent.ConcurrentHashMap

class AutoRenameTagPlugin : CodeForgePlugin {
    // Letzter bekannter Text je Datei (Grundlage für die Erkennung der Änderung).
    private val lastText = ConcurrentHashMap<String, String>()

    override fun onLoad(context: PluginContext) {
        val ide = context.ide()
        context.register(PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER, LineAnnotationProvider { editor, _ ->
            val enabled = context.settings().getString("enabled").toBooleanStrictOrNull() ?: true
            val languages = languages(context.settings().getString("languages"))
            if (!enabled || editor.languageId !in languages) return@LineAnnotationProvider emptyList()
            val previous = lastText[editor.filePath]
            val edit = previous?.let { TagRenamer.rename(it, editor.text, html = editor.languageId != "xml") }
            when {
                edit == null -> lastText[editor.filePath] = editor.text
                // Nur anwenden, wenn der Editor noch genau diesen Text zeigt; sonst beim nächsten Aufruf erneut prüfen.
                ide.editor.snapshot().let { it.path == editor.filePath && it.text == editor.text } -> {
                    val change = IdeTextEdit(edit.start, edit.end, edit.newText)
                    lastText[editor.filePath] = if (ide.editor.applyEdits(editor.filePath, listOf(change))) {
                        editor.text.replaceRange(edit.start, edit.end, edit.newText)
                    } else {
                        editor.text
                    }
                }
                else -> Unit
            }
            emptyList()
        })
    }

    override fun onUnload() = lastText.clear()

    private fun languages(value: String): Set<String> =
        value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet().ifEmpty { DEFAULT_LANGUAGES }

    private companion object {
        val DEFAULT_LANGUAGES = setOf(
            "html", "xml", "vue", "svelte", "javascriptreact", "typescriptreact", "php", "markdown", "astro",
        )
    }
}
