/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import com.codeforge.core.domain.model.LspCompletionItem
import com.codeforge.core.domain.model.Snippet
import com.codeforge.feature.editor.EditorLanguageType
import com.codeforge.feature.editor.lsp.LspCompletionProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import x.github.module.editor.view.CompletionWindow
import x.github.module.editor.view.EditorView
import x.github.module.piecetable.common.Range

/**
 * Snippet-Text (`$1`, `${1:name}`, `${1|a,b|}`, `$0`) als einfacher Text mit Sprungstellen.
 *
 * @property text eingefügter Text ohne Platzhalter-Syntax.
 * @property stops Sprungstellen als (Start, Ende) im [text], in Tab-Reihenfolge (`$0` zuletzt).
 */
internal data class SnippetText(val text: String, val stops: List<Pair<Int, Int>>) {
    companion object {
        private val PLACEHOLDER = Regex("""\$(\d+)|\$\{(\d+)(?::([^}]*)|\|([^}|]*)\|)?\}""")

        /** Zerlegt [body]; `\$` bleibt ein Dollarzeichen. */
        fun parse(body: String): SnippetText {
            val out = StringBuilder()
            val found = ArrayList<Triple<Int, Int, Int>>()
            var i = 0
            val escaped = body.replace("\\$", "\u0000")
            PLACEHOLDER.findAll(escaped).forEach { m ->
                out.append(escaped, i, m.range.first)
                val index = m.groupValues[1].ifEmpty { m.groupValues[2] }.toInt()
                val default = m.groupValues[3].ifEmpty { m.groupValues[4].substringBefore(',') }
                found += Triple(index, out.length, out.length + default.length)
                out.append(default)
                i = m.range.last + 1
            }
            out.append(escaped, i, escaped.length)
            val ordered = found.sortedWith(compareBy({ it.first == 0 }, { it.first })).distinctBy { it.first }
            return SnippetText(out.toString().replace('\u0000', '$'), ordered.map { it.second to it.third })
        }
    }
}

/** Vervollständigung im xedit-Editor: gleiche Quellen wie Sora (Sprachserver, Plugins, Live-Templates). */
internal class XEditCompletion(
    private val view: EditorView,
    private val scope: CoroutineScope,
    private val language: EditorLanguageType,
) {
    /** Farbe der Markierung „tpl“ für Live-Templates (ARGB). */
    var templateColor: Int = DEFAULT_TEMPLATE_COLOR

    var provider: LspCompletionProvider? = null
    private var job: Job? = null

    /** Nach einer Eingabe aufrufen: holt Vorschläge mit kurzer Verzögerung, sonst schließt die Liste. */
    fun onTyped(text: String, caret: Int) {
        job?.cancel()
        val prefix = prefixBefore(text, caret)
        val trigger = caret > 0 && text[caret - 1] == '.'
        if (prefix.isEmpty() && !trigger) {
            view.dismissCompletions()
            return
        }
        val source = provider ?: return
        val line = view.getCursorLine()
        val column = view.getCursorColumn()
        job = scope.launch {
            delay(DEBOUNCE_MS)
            val (items, snippets) = withContext(Dispatchers.IO) {
                source.fetchCompletions(line - 1, column - 1) to source.fetchSnippets(languageId())
            }
            show(prefix, items, snippets, line, column)
        }
    }

    /** Liste schließen und laufende Abfrage abbrechen. */
    fun cancel() {
        job?.cancel()
        view.dismissCompletions()
    }

    private fun show(prefix: String, items: List<LspCompletionItem>, snippets: List<Snippet>, line: Int, column: Int) {
        val fromSnippets = snippets.filter { it.isEnabled && it.prefix.startsWith(prefix, ignoreCase = true) && prefix.isNotEmpty() }
            .map { CompletionWindow.Item(it.prefix, it.name, "tpl", templateColor, prefix.length, it) }
        val fromServer = items.filter { prefix.isEmpty() || it.label.contains(prefix, ignoreCase = true) }
            .sortedWith(compareBy({ !it.label.startsWith(prefix, ignoreCase = true) }, { it.label.length }))
            .take(MAX_ITEMS)
            .map { CompletionWindow.Item(it.label, it.detail, "", matchLength = if (it.label.startsWith(prefix, true)) prefix.length else 0, tag = it) }
        view.showCompletions(fromSnippets + fromServer) { picked ->
            val body = when (val tag = picked.tag) {
                is Snippet -> tag.body
                is LspCompletionItem -> tag.insertText
                else -> picked.label
            }
            val snippet = SnippetText.parse(body)
            val first = snippet.stops.firstOrNull()
            view.applyCompletion(
                EditorView.CompletionEdit(
                    range = Range(line, column - prefix.length, line, column),
                    text = snippet.text,
                    cursor = first?.first ?: snippet.text.length,
                    selectionLength = first?.let { it.second - it.first } ?: 0,
                    tabStops = snippet.stops,
                ),
            )
        }
    }

    private fun languageId(): String = when (language) {
        EditorLanguageType.KOTLIN, EditorLanguageType.GRADLE_KTS -> "kotlin"
        EditorLanguageType.JAVA -> "java"
        EditorLanguageType.XML -> "xml"
        EditorLanguageType.JSON -> "json"
        EditorLanguageType.PLAIN -> "plaintext"
    }

    private companion object {
        const val DEBOUNCE_MS = 120L
        const val DEFAULT_TEMPLATE_COLOR = 0xFF6366F1.toInt()
        const val MAX_ITEMS = 200

        fun prefixBefore(text: String, caret: Int): String {
            var start = caret.coerceIn(0, text.length)
            while (start > 0 && (text[start - 1].isLetterOrDigit() || text[start - 1] == '_')) start--
            return text.substring(start, caret.coerceIn(start, text.length))
        }
    }
}
