/**
 * Plugin: Lesezeichen (API 7, App-Prozess)
 *
 * Nach dem Vorbild von Bookmarks (alefragnani.Bookmarks, GPL-3.0 – nur die Idee, eigener Code): Zeilen markieren,
 * zwischen Lesezeichen springen, Liste in der Seitenleiste. Markierte Zeilen zeigen am Ende ein 🔖 (Zeilenhinweis,
 * API 7); verschobene Zeilen werden über ihren Inhalt nachgeführt. Ablage je Projekt außerhalb des Projektordners.
 */
package com.codeforge.plugin.bookmarks

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.LineAnnotationProvider
import com.codeforge.libs.plugin_api.PluginAnnotationPoints
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class BookmarksPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val state = BookmarkState(s, ide, context.hostServices.homeDir)
        context.register(PluginUiPoints.SIDEBAR, BookmarkSidebar(state))
        context.register(PluginAnnotationPoints.LINE_ANNOTATION_PROVIDER, LineAnnotationProvider { editor, _ ->
            state.relocate(editor.filePath, editor.text)
            state.linesOf(editor.filePath).map { LineAnnotation(it.line, MARKER, LineAnnotation.KIND_HINT) }
        })
        mapOf(
            "toggle" to ("Lesezeichen setzen/entfernen" to { state.toggleAtCaret() }),
            "next" to ("Nächstes Lesezeichen" to { state.jump(forward = true) }),
            "previous" to ("Vorheriges Lesezeichen" to { state.jump(forward = false) }),
            "clearFile" to ("Lesezeichen der Datei entfernen" to { state.clear(all = false) }),
            "clearAll" to ("Alle Lesezeichen entfernen" to { state.clear(all = true) }),
        ).forEach { (id, entry) ->
            ide.commands.register(id, entry.first, IdeCommandHandler { entry.second(); null }, CATEGORY)
        }
        context.hostServices.addEventListener(PluginEventListener { event ->
            when (event) {
                is PluginEvent.ProjectOpened -> state.load(event.rootPath)
                is PluginEvent.ProjectClosed -> state.load(null)
                else -> Unit
            }
        })
        state.load()
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private companion object {
        const val CATEGORY = "Lesezeichen"
        const val MARKER = "🔖"
    }
}
