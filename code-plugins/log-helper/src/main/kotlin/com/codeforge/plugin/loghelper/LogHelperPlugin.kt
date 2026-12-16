/**
 * Plugin: Log-Helfer (API 4, App-Prozess)
 *
 * Nach dem Vorbild von Turbo Console Log (ChakrounAnas.turbo-console-log; eigene Umsetzung): fügt für die Variable am Cursor (oder die Auswahl) eine Log-Zeile mit Datei, Zeile und Wert ein –
 * Kotlin/Java mit println, Log.d oder Timber (Import wird ergänzt), Dart debugPrint, JS/TS console.log, Python print,
 * Rust println!, Go fmt.Println, Swift print. Alle so eingefügten Zeilen lassen sich wieder entfernen oder
 * auskommentieren (Kennung in jeder Zeile, Standard „CFLOG“).
 */
package com.codeforge.plugin.loghelper

import com.codeforge.libs.plugin_api.CodeForgePlugin
import com.codeforge.libs.plugin_api.EditorAction
import com.codeforge.libs.plugin_api.EditorContext
import com.codeforge.libs.plugin_api.EditorEffect
import com.codeforge.libs.plugin_api.PluginContext
import com.codeforge.libs.plugin_api.PluginExtensionPoints
import com.codeforge.libs.plugin_api.TextEdit

class LogHelperPlugin : CodeForgePlugin {
    private lateinit var context: PluginContext

    override fun onLoad(context: PluginContext) {
        this.context = context
        context.register(PluginExtensionPoints.EDITOR_ACTION, InsertAction())
        context.register(PluginExtensionPoints.EDITOR_ACTION, RemoveAction(comment = false))
        context.register(PluginExtensionPoints.EDITOR_ACTION, RemoveAction(comment = true))
    }

    override fun onUnload() = Unit

    private fun marker() = context.settings().getString("marker").trim().ifEmpty { "CFLOG" }

    private fun style() = runCatching { LogLines.AndroidStyle.valueOf(context.settings().getString("androidStyle")) }
        .getOrDefault(LogLines.AndroidStyle.PRINTLN)

    private inner class InsertAction : EditorAction {
        override val id = "insert"
        override val title = "Log-Zeile für Variable einfügen"
        override val kind = EditorAction.KIND_REFACTOR

        override fun isAvailable(context: EditorContext): Boolean =
            LogLines.language(context.languageId, context.filePath) != null &&
                LogLines.expressionAt(context.text, context.cursorOffset, context.selectionStart, context.selectionEnd) != null

        override suspend fun perform(context: EditorContext): List<EditorEffect> {
            val lang = LogLines.language(context.languageId, context.filePath) ?: return listOf(EditorEffect.ShowMessage("Sprache nicht unterstützt"))
            val expr = LogLines.expressionAt(context.text, context.cursorOffset, context.selectionStart, context.selectionEnd)
                ?: return listOf(EditorEffect.ShowMessage("Keine Variable am Cursor"))
            val location = "${context.filePath.substringAfterLast('/')}:${context.cursorLine + 2}"
            val statement = LogLines.statement(lang, expr, location, marker(), style()) ?: return emptyList()
            val edits = LogLines.insertion(context.text, maxOf(context.selectionStart, context.selectionEnd, context.cursorOffset), statement, lang, style())
                .sortedByDescending { it.offset }
                .map { TextEdit(it.offset, it.offset, it.text) }
            return listOf(EditorEffect.ApplyEdits(edits))
        }
    }

    private inner class RemoveAction(private val comment: Boolean) : EditorAction {
        override val id = if (comment) "comment" else "remove"
        override val title = if (comment) "Log-Zeilen des Log-Helfers auskommentieren" else "Log-Zeilen des Log-Helfers entfernen"
        override val kind = EditorAction.KIND_SOURCE

        override fun isAvailable(context: EditorContext): Boolean = context.text.contains(marker())

        override suspend fun perform(context: EditorContext): List<EditorEffect> {
            val ranges = LogLines.markedLines(context.text, marker())
            if (ranges.isEmpty()) return listOf(EditorEffect.ShowMessage("Keine Log-Zeilen gefunden"))
            val prefix = LogLines.commentPrefix(LogLines.language(context.languageId, context.filePath))
            val edits = ranges.sortedByDescending { it.first }.map { (start, end) ->
                if (comment) {
                    val lineStart = if (context.text.getOrNull(start) == '\n') start + 1 else start
                    val indent = context.text.substring(lineStart).takeWhile { it == ' ' || it == '\t' }.length
                    TextEdit(lineStart + indent, lineStart + indent, prefix)
                } else {
                    TextEdit(start, end, "")
                }
            }
            return listOf(EditorEffect.ApplyEdits(edits), EditorEffect.ShowMessage("${ranges.size} Log-Zeile(n) ${if (comment) "auskommentiert" else "entfernt"}"))
        }
    }
}
