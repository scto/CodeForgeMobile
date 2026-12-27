/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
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

    /** Sticky Scroll (Kopfzeilen der Blöcke oben). */
    internal val sticky = XEditStickyScroll(this)

    /** Minimap rechts. */
    internal val minimap = XEditMinimap(this)

    private var touchTarget = TOUCH_NONE

    /** Cursor als 0-basierte (Zeile, Spalte). */
    val cursorPosition: Pair<Int, Int> get() = getCursorLine() - 1 to getCursorColumn() - 1

    /** Breite der Randspalte in px (0 ohne Zeilennummern). */
    internal fun gutterWidthPx(): Int = if (isGutterEnabled()) getGutterWidth() else 0

    /** Linker Textbeginn in px (nach der Randspalte). */
    internal fun textInset(): Int = textInsetLeft

    /** Abstand vom Zeilenanfang zur Grundlinie. */
    internal fun baselineOffset(): Float {
        val fm = textPaint.fontMetrics
        return getLineHeight() / 2f + (fm.descent - fm.ascent) / 2f - fm.descent
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!sticky.enabled && !minimap.enabled) return
        val styler = getSyntaxHighlighter()
        canvas.save()
        canvas.translate(paddingLeft.toFloat(), paddingTop.toFloat())
        minimap.draw(canvas, styler)
        sticky.draw(canvas, textPaint, styler)
        canvas.restore()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            touchTarget = when {
                minimap.contains(e.x) -> TOUCH_MINIMAP
                sticky.lineAt(e.y) != null -> TOUCH_STICKY
                else -> TOUCH_NONE
            }
        }
        val target = touchTarget
        if (target == TOUCH_NONE) return super.onTouchEvent(e)
        if (target == TOUCH_MINIMAP) scrollToLine(minimap.lineAt(e.y))
        if (target == TOUCH_STICKY && e.actionMasked == MotionEvent.ACTION_UP) sticky.lineAt(e.y)?.let { gotoLine(it, 1, flash = true) }
        if (e.actionMasked == MotionEvent.ACTION_UP || e.actionMasked == MotionEvent.ACTION_CANCEL) touchTarget = TOUCH_NONE
        return true
    }

    // [line] (1-basiert) in die Mitte des sichtbaren Bereichs scrollen, ohne den Cursor zu bewegen.
    private fun scrollToLine(line: Int) {
        val row = textLayout.getStartIndex(line)
        val y = (row * getLineHeight() - viewportHeight / 2).coerceIn(0, maxScrollY)
        scrollTo(scrollX, y)
        invalidate()
    }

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
        const val TOUCH_NONE = 0
        const val TOUCH_MINIMAP = 1
        const val TOUCH_STICKY = 2
    }
}
