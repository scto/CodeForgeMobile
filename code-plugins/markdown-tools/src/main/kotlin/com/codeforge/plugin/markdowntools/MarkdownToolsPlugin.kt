/**
 * Plugin: Markdown-Werkzeuge (API 5, App-Prozess)
 *
 * Nach dem Vorbild von Markdown All in One (yzhang.markdown-all-in-one, MIT – eigene Umsetzung): Inhaltsverzeichnis,
 * Tabellen ausrichten, Listen neu nummerieren, Aufgaben umschalten, Auszeichnungen um die Auswahl.
 */
package com.codeforge.plugin.markdowntools

import com.codeforge.core.domain.extension.ide.IdeCommandHandler
import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.EditorAction
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.EditorEffect
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginEvent
import com.codeforge.libs.plugin_api.PluginEventListener
import com.codeforge.libs.plugin_api.PluginExtensionPoints
import com.codeforge.libs.plugin_api.TextEdit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MarkdownToolsPlugin : CodeForgePlugin {
    private var scope: CoroutineScope? = null

    override fun onLoad(context: PluginContext) {
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope = it }
        val ide = context.ide()
        val levels = { MdTools.levels(context.settings().getString("tocLevels")) }
        val category = "Markdown"
        ide.commands.register("toc", "Inhaltsverzeichnis erzeugen/aktualisieren", IdeCommandHandler {
            val r = levels()
            val snap = ide.editor.snapshot()
            val updated = MdTools.updateToc(snap.text, r.first, r.last)
            if (updated != null) replaceAll(ide, updated) else ide.editor.applyEdits(snap.path, listOf(IdeTextEdit(snap.caret, snap.caret, MdTools.tocBlock(snap.text, r.first, r.last))))
            null
        }, category)
        ide.commands.register("tables", "Alle Tabellen ausrichten", IdeCommandHandler {
            replaceAll(ide, MdTools.formatAllTables(ide.editor.snapshot().text)); null
        }, category)
        ide.commands.register("renumber", "Geordnete Listen neu nummerieren", IdeCommandHandler {
            replaceAll(ide, MdTools.renumber(ide.editor.snapshot().text)); null
        }, category)
        actions(levels).forEach { context.register(PluginExtensionPoints.EDITOR_ACTION, it) }
        context.hostServices.addEventListener(PluginEventListener { event ->
            if (event is PluginEvent.FileSaved && isMarkdown(event.path) && context.settings().getBoolean("tocOnSave")) {
                s.launch { refreshTocOnSave(ide, event.path, levels()) }
            }
        })
    }

    override fun onUnload() {
        scope?.cancel()
        scope = null
    }

    private suspend fun refreshTocOnSave(ide: IdeApi, path: String, r: IntRange) {
        val snap = ide.editor.snapshot()
        if (snap.path != path) return
        val updated = MdTools.updateToc(snap.text, r.first, r.last) ?: return
        if (updated == snap.text) return
        ide.editor.applyEdits(path, listOf(IdeTextEdit(0, snap.text.length, updated)))
        ide.editor.save(path)
    }

    private suspend fun replaceAll(ide: IdeApi, text: String) {
        val snap = ide.editor.snapshot()
        if (text != snap.text) ide.editor.applyEdits(snap.path, listOf(IdeTextEdit(0, snap.text.length, text)))
    }

    private fun actions(levels: () -> IntRange): List<EditorAction> = listOf(
        action("toc", "Inhaltsverzeichnis erzeugen/aktualisieren") { c ->
            val r = levels()
            MdTools.updateToc(c.text, r.first, r.last)?.let { whole(c, it) }
                ?: listOf(EditorEffect.ApplyEdits(listOf(TextEdit(c.cursorOffset, c.cursorOffset, MdTools.tocBlock(c.text, r.first, r.last)))))
        },
        action("formatTables", "Tabellen ausrichten") { c -> whole(c, MdTools.formatAllTables(c.text)) },
        action("renumber", "Geordnete Listen neu nummerieren") { c -> whole(c, MdTools.renumber(c.text)) },
        action("toggleTask", "Aufgabe umschalten (- [ ] / - [x])") { c -> onLines(c, MdTools::toggleTask) },
        wrap("bold", "Fett", "**", "**"),
        wrap("italic", "Kursiv", "_", "_"),
        wrap("code", "Code", "`", "`"),
        wrap("link", "Als Link", "[", "](https://)"),
    )

    private fun action(id: String, title: String, run: (EditorContext) -> List<EditorEffect>) = object : EditorAction {
        override val id = id
        override val title = title
        override val kind = EditorAction.KIND_SOURCE
        override fun isAvailable(context: EditorContext) = isMarkdown(context.filePath) || context.languageId == "markdown"
        override suspend fun perform(context: EditorContext) = run(context)
    }

    private fun wrap(id: String, title: String, before: String, after: String) = object : EditorAction {
        override val id = id
        override val title = title
        override val kind = EditorAction.KIND_REFACTOR
        override fun isAvailable(context: EditorContext) =
            context.hasSelection && (isMarkdown(context.filePath) || context.languageId == "markdown")
        override suspend fun perform(context: EditorContext) = listOf(
            EditorEffect.ApplyEdits(listOf(TextEdit(context.selectionStart, context.selectionEnd, before + context.selectedText + after)))
        )
    }

    private companion object {
        fun isMarkdown(path: String) = path.endsWith(".md", true) || path.endsWith(".markdown", true)

        fun whole(c: EditorContext, text: String): List<EditorEffect> =
            if (text == c.text) listOf(EditorEffect.ShowMessage("Nichts zu ändern")) else listOf(EditorEffect.ApplyEdits(listOf(TextEdit(0, c.text.length, text))))

        // Wendet [f] auf alle Zeilen der Auswahl (oder die Cursorzeile) an.
        fun onLines(c: EditorContext, f: (String) -> String): List<EditorEffect> {
            val start = minOf(c.selectionStart, c.cursorOffset).coerceIn(0, c.text.length)
            val from = if (start == 0) 0 else c.text.lastIndexOf('\n', start - 1) + 1
            val endBase = maxOf(c.selectionEnd, c.cursorOffset)
            val to = c.text.indexOf('\n', endBase).let { if (it < 0) c.text.length else it }
            val block = c.text.substring(from, to)
            return listOf(EditorEffect.ApplyEdits(listOf(TextEdit(from, to, block.lines().joinToString("\n", transform = f)))))
        }
    }
}
