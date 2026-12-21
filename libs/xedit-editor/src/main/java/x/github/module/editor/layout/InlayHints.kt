/*
 * CodeForgeMobile: inlay hints for the xedit editor (Plugin-Basis-Plan, Phase 3c).
 * Licensed under the Apache License, Version 2.0.
 */
package x.github.module.editor.layout

import android.graphics.Paint
import android.text.TextPaint

/**
 * A hint drawn inside the text without being part of it: a type after a name, a parameter name before an argument,
 * the value behind a resource reference. [column] is the 1-based column of the char it stands before; one past the
 * end of the line puts it after the text.
 */
class Inlay(
    val column: Int,
    val label: String,
    val kind: Int = KIND_TYPE,
    /** A color shown as a small swatch before the label (a color resource); null for none. */
    val swatch: Int? = null,
    /** Anything the owner wants back on a tap. */
    val tag: Any? = null,
) {
    companion object {
        const val KIND_TYPE = 0
        const val KIND_PARAMETER = 1
        const val KIND_VALUE = 2
    }
}

/**
 * The inlays of a document, by line, and how wide they are. Read by the layout (maybe on its own thread), so the
 * lines are swapped as a whole.
 */
class InlayHints {
    @Volatile
    private var byLine: Map<Int, List<Inlay>> = emptyMap()

    /** Text of the inlays: set from the editor's paint (smaller), see [syncWith]. */
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    /** Room left and right of the label inside its pill. */
    var padding: Float = 6f

    /** Room between the pill and the text around it. */
    var gap: Float = 4f

    var textColor: Int = 0xFF8C8C8C.toInt()
    var valueColor: Int = 0xFF8C8C8C.toInt()
    var background: Int = 0x22888888

    val isEmpty: Boolean get() = byLine.isEmpty()

    /** Replaces all inlays; [lines] by 1-based buffer line. */
    fun set(lines: Map<Int, List<Inlay>>) {
        byLine = lines.filterValues { it.isNotEmpty() }.mapValues { (_, v) -> v.sortedBy { it.column } }
    }

    fun on(line: Int): List<Inlay> = byLine[line] ?: emptyList()

    /** Size and typeface from the editor's text paint, a little smaller. */
    fun syncWith(textPaint: TextPaint) {
        paint.textSize = textPaint.textSize * SIZE
        paint.typeface = textPaint.typeface
        padding = textPaint.textSize * 0.3f
        gap = textPaint.textSize * 0.2f
    }

    fun width(inlay: Inlay): Float {
        val swatch = if (inlay.swatch != null) paint.textSize * 0.9f else 0f
        return paint.measureText(inlay.label) + swatch + 2 * padding + 2 * gap
    }

    /**
     * Adds the inlays of [line] to [widths] (the chars text[start, end), text[0] at [firstColumn]): an inlay widens
     * the char it stands before. Inlays past the end are not counted here.
     */
    fun addTo(widths: FloatArray, line: Int, firstColumn: Int, start: Int) {
        for (inlay in on(line)) {
            val index = inlay.column - firstColumn - start
            if (index in widths.indices) widths[index] += width(inlay)
        }
    }

    /** Width of the inlays after the end of [line] (column [endColumn] or later). */
    fun endWidth(line: Int, endColumn: Int): Float = on(line).filter { it.column >= endColumn }.sumOf { width(it).toDouble() }.toFloat()

    private companion object {
        const val SIZE = 0.85f
    }
}
