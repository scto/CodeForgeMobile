/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import com.codeforge.feature.editor.EditorSurface
import x.github.module.piecetable.common.Range

/** [EditorSurface] für den xedit-Editor; rechnet 0-basierte Positionen in xedits 1-basierte um. */
internal class XEditEditorSurface(private val view: CfXEditView) : EditorSurface {
    override val text: String get() = view.getText()
    override val lineCount: Int get() = view.getLineCount()
    override val selection: Pair<Int, Int>
        get() {
            val range = view.getSelection()
            val (line, column) = view.cursorPosition
            return if (range == null) {
                offsetOf(line, column).let { it to it }
            } else {
                offsetOf(range.startLine - 1, range.startColumn - 1) to offsetOf(range.endLine - 1, range.endColumn - 1)
            }
        }

    @Suppress("DEPRECATION")
    override val textSizeSp: Float get() = view.textSizePx() / view.resources.displayMetrics.scaledDensity

    override fun canUndo(): Boolean = view.canUndo()

    override fun canRedo(): Boolean = view.canRedo()

    override fun undo() {
        view.undo()
    }

    override fun redo() {
        view.redo()
    }

    override fun selectAll() = view.selectAll()

    override fun copy() {
        view.copy()
    }

    override fun cut() {
        view.cut()
    }

    override fun paste() {
        view.paste()
    }

    override fun replace(start: Int, end: Int, replacement: String) {
        view.programmatic { view.insert(replacement, range(start, end)) }
    }

    override fun select(start: Int, end: Int) = view.setSelection(range(start, end))

    override fun positionOf(offset: Int): Pair<Int, Int> =
        view.getPosition(offset.coerceIn(0, view.getBufferLength())).let { it.lineNumber - 1 to it.column - 1 }

    override fun offsetOf(line: Int, column: Int): Int {
        val l = (line + 1).coerceIn(1, view.getLineCount().coerceAtLeast(1))
        val c = (column + 1).coerceIn(1, view.getLineLength(l) + 1)
        return view.getOffset(l, c)
    }

    override fun lineLength(line: Int): Int = view.getLineLength(line + 1)

    override fun setTextSizeSp(sizeSp: Float) {
        view.setTextSize(sizeSp * view.resources.displayMetrics.density)
    }

    override fun toggleWordWrap() {
        view.setWordwrap(!view.isWordwrap())
    }

    override fun foldAll() = view.foldAll()

    override fun unfoldAll() = view.unfoldAll()

    override fun toggleFoldAtCursor() {
        view.toggleFold(view.getCursorLine())
    }

    override fun highlightMatches(query: String, caseSensitive: Boolean, regex: Boolean, wholeWord: Boolean) {
        if (query.isEmpty()) {
            view.clearSearchResults()
            return
        }
        val source = if (regex) query else Regex.escape(query)
        val pattern = if (wholeWord) "\\b(?:$source)\\b" else source
        val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        val matches = runCatching { view.find(Regex(pattern, options), limitResultCount = MAX_MATCHES) }.getOrNull()
        if (matches == null) view.clearSearchResults() else view.setSearchResults(matches)
    }

    override fun clearMatchHighlights() = view.clearSearchResults()

    private fun range(start: Int, end: Int): Range {
        val a = view.getPosition(start.coerceIn(0, view.getBufferLength()))
        val b = view.getPosition(end.coerceIn(start.coerceAtLeast(0), view.getBufferLength()))
        return Range(a.lineNumber, a.column, b.lineNumber, b.column)
    }

    private companion object {
        const val MAX_MATCHES = 5000
    }
}
