/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor

import androidx.compose.ui.graphics.Color
import com.codeforge.feature.editor.ui.HoverPalette
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.action.ActionContext
import io.github.rosemoe.sora.widget.action.ActionTrigger
import io.github.rosemoe.sora.widget.action.EditorActionManager
import io.github.rosemoe.sora.widget.EditorSearcher
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/** [EditorSurface] für das Sora-`CodeEditor`-Widget. */
internal class SoraEditorSurface(private val editor: CodeEditor) : EditorSurface {
    override val text: String get() = editor.text.toString()
    override val lineCount: Int get() = editor.text.lineCount
    override val selection: Pair<Int, Int> get() = editor.cursor.left to editor.cursor.right
    @Suppress("DEPRECATION")
    override val textSizeSp: Float get() = editor.textSizePx / editor.resources.displayMetrics.scaledDensity

    override fun canUndo(): Boolean = editor.canUndo()

    override fun canRedo(): Boolean = editor.canRedo()

    override fun undo() {
        if (editor.canUndo()) editor.undo()
    }

    override fun redo() {
        if (editor.canRedo()) editor.redo()
    }

    override fun selectAll() = editor.selectAll()

    override fun copy() = editor.copyText()

    override fun cut() {
        editor.copyText()
        editor.deleteText()
    }

    override fun paste() = editor.pasteText()

    override fun replace(start: Int, end: Int, replacement: String) {
        val a = editor.text.indexer.getCharPosition(start)
        val b = editor.text.indexer.getCharPosition(end)
        editor.text.beginBatchEdit()
        try {
            editor.text.replace(a.line, a.column, b.line, b.column, replacement)
        } finally {
            editor.text.endBatchEdit()
        }
    }

    override fun select(start: Int, end: Int) {
        val a = editor.text.indexer.getCharPosition(start)
        val b = editor.text.indexer.getCharPosition(end)
        editor.setSelectionRegion(a.line, a.column, b.line, b.column)
        editor.ensurePositionVisible(a.line, a.column)
    }

    override fun positionOf(offset: Int): Pair<Int, Int> =
        editor.text.indexer.getCharPosition(offset.coerceIn(0, editor.text.length)).let { it.line to it.column }

    override fun offsetOf(line: Int, column: Int): Int {
        val l = line.coerceIn(0, (editor.text.lineCount - 1).coerceAtLeast(0))
        return editor.text.getCharIndex(l, column.coerceIn(0, editor.text.getColumnCount(l)))
    }

    override fun lineLength(line: Int): Int = editor.text.getColumnCount(line)

    override fun setTextSizeSp(sizeSp: Float) = editor.setTextSize(sizeSp)

    override fun toggleWordWrap() {
        editor.isWordwrap = !editor.isWordwrap
    }

    override fun toggleFoldAtCursor() {
        val manager = editor.foldingManager
        val region = manager.regionFor(editor.cursor.leftLine) ?: return
        if (manager.isCollapsed(region)) manager.unfold(region) else manager.fold(region)
    }

    override fun foldAll() = editor.foldingManager.foldAll()

    override fun unfoldAll() = editor.foldingManager.expandAll()

    override fun toggleBookmarkAtCursor() = performAction(EditorActionManager.ACTION_BOOKMARK_TOGGLE)

    override fun nextBookmark() = performAction(EditorActionManager.ACTION_BOOKMARK_NEXT)

    override fun previousBookmark() = performAction(EditorActionManager.ACTION_BOOKMARK_PREVIOUS)

    override fun clearBookmarks() = performAction(EditorActionManager.ACTION_BOOKMARK_CLEAR_ALL)

    // Eingebaute Aktion des Forks an der Cursorposition ausführen.
    private fun performAction(id: String) {
        val position = editor.cursor.left()
        editor.actionManager.perform(id, ActionContext(editor, position, ActionTrigger.API))
    }

    override fun highlightMatches(query: String, caseSensitive: Boolean, regex: Boolean, wholeWord: Boolean) {
        val searcher = editor.searcher
        if (query.isEmpty()) {
            searcher.stopSearch()
            return
        }
        val type = when {
            regex -> EditorSearcher.SearchOptions.TYPE_REGULAR_EXPRESSION
            wholeWord -> EditorSearcher.SearchOptions.TYPE_WHOLE_WORD
            else -> EditorSearcher.SearchOptions.TYPE_NORMAL
        }
        val pattern = if (regex && wholeWord) "\\b(?:$query)\\b" else query
        runCatching { searcher.search(pattern, EditorSearcher.SearchOptions(type, !caseSensitive)) }
            .onFailure { searcher.stopSearch() }
    }

    override fun clearMatchHighlights() = editor.searcher.stopSearch()

    override fun hoverPalette(): HoverPalette {
        val cs = editor.colorScheme
        fun c(id: Int) = Color(cs.getColor(id))
        return HoverPalette(
            background = c(EditorColorScheme.WHOLE_BACKGROUND),
            text = c(EditorColorScheme.TEXT_NORMAL),
            keyword = c(EditorColorScheme.KEYWORD),
            function = c(EditorColorScheme.FUNCTION_NAME),
            type = c(EditorColorScheme.IDENTIFIER_NAME),
            literal = c(EditorColorScheme.LITERAL),
            comment = c(EditorColorScheme.COMMENT),
        )
    }
}
