/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import android.content.Context
import x.github.module.editor.layout.Inlay
import x.github.module.editor.model.EditorDocument
import x.github.module.editor.view.EditorView

/**
 * xedit-Editor mit den Rückmeldungen, die CodeForgeMobile braucht (Plugin-Basis-Plan, Phase 3c): Text geändert,
 * Rückgängig/Wiederholen, Cursor bewegt. Positionen in xedit sind 1-basiert (Zeile und Spalte).
 */
class CfXEditView(context: Context) : EditorView(context) {
    /** Nach jeder Textänderung (Hauptthread); `true`, wenn getippt (nicht Rückgängig oder Code). */
    var onTextChanged: ((Boolean) -> Unit)? = null

    /** Während einer Änderung aus Code (Rückgängig, Formatieren, Synchronisieren) gesetzt. */
    var programmaticEdit: Boolean = false

    /** Jede Änderung, sofort (noch in der Änderung, vor [onTextChanged]); für verknüpftes Bearbeiten. */
    var onChanges: ((List<EditorDocument.AppliedChange>) -> Unit)? = null

    /** Nach Rückgängig/Wiederholen. */
    var onHistoryChanged: (() -> Unit)? = null

    /** Randmarken (Haltepunkte, Git), gesetzt vom Editor-Composable. */
    internal var gutterDecoration: XEditGutter? = null

    /** Getippter Text und Cursor-Offset, für die Vervollständigung. */
    var onTyped: ((String, Int) -> Unit)? = null

    /** Tipp in den Text, Cursor steht danach dort: 0-basierte Zeile und Spalte (Hover). */
    var onTapAt: ((Int, Int) -> Unit)? = null

    /** Tipp auf einen Inlay-Hinweis (dessen `tag`); der Cursor bleibt stehen. */
    var onInlayTapped: ((Any?) -> Unit)? = null

    /** Cursor als 0-basierte (Zeile, Spalte). */
    val cursorPosition: Pair<Int, Int> get() = getCursorLine() - 1 to getCursorColumn() - 1

    /** Ligaturen der Schrift an/aus; wirkt mit dem nächsten `setTypeface` (das neu misst). */
    fun setLigatures(enabled: Boolean) {
        textPaint.fontFeatureSettings = if (enabled) null else NO_LIGATURES
    }

    /** Schriftgröße in Pixeln. */
    fun textSizePx(): Float = textPaint.textSize

    override fun onTextTapped(x: Int, y: Int): Boolean {
        val callback = onInlayTapped ?: return false
        val hit = inlayAt(x, y) ?: return false
        callback(hit.tag)
        return true
    }

    override fun onCursorPlacedByTap() {
        val (line, column) = cursorPosition
        onTapAt?.invoke(line, column)
    }

    // Inlay unter dem Punkt (Ansichtskoordinaten ohne Innenabstand), sonst null.
    private fun inlayAt(x: Int, y: Int): Inlay? {
        val row = (y + scrollY) / getLineHeight()
        val line = textLayout.getBufferLine(row + 1)
        return inlayHints.on(line).firstOrNull { inlay ->
            val point = pointOf(line, inlay.column)
            point != null && y in point[1] until point[2] && x >= point[0] && x < point[0] + inlayHints.width(inlay)
        }
    }

    override fun afterTextChanged(changes: List<EditorDocument.AppliedChange>, lastLineNumber: Int, lastColumn: Int) {
        super.afterTextChanged(changes, lastLineNumber, lastColumn)
        val typed = !programmaticEdit
        if (typed) onChanges?.invoke(changes)
        post { onTextChanged?.invoke(typed) }
    }

    override fun undo(): Boolean = programmatic { super.undo() }.also { onHistoryChanged?.invoke() }

    override fun redo(): Boolean = programmatic { super.redo() }.also { onHistoryChanged?.invoke() }

    /** Führt [block] als Änderung aus Code aus (keine Vervollständigung). */
    fun <T> programmatic(block: () -> T): T {
        programmaticEdit = true
        return try {
            block()
        } finally {
            programmaticEdit = false
        }
    }

    private companion object {
        const val NO_LIGATURES = "'liga' 0, 'calt' 0, 'clig' 0"
    }
}
