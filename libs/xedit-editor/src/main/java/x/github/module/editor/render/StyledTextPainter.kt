/*
 * Copyright © 2026 Github Lzhiyong
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package x.github.module.editor.render

import x.github.module.editor.layout.TabStops
import android.graphics.Canvas
import android.graphics.Typeface
import android.text.Spanned
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.CharacterStyle
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.StrikethroughSpan
import android.text.style.UnderlineSpan
import x.github.module.editor.layout.Inlay
import x.github.module.editor.layout.InlayHints

/**
 * Paints a piece of a line with the styles a [LineStyler] gave it.
 *
 * The text is cut into runs wherever a style begins or ends, and each run is painted
 * in turn. This is much cheaper than handing the line to a StaticLayout, and all a
 * code editor needs.
 *
 * It paints with a paint of its own. The editor's text paint is also what text is
 * measured with, possibly on another thread at the same moment, so it is only read
 * here (copied once per call), never changed.
 */
class StyledTextPainter {

    private val paint = TextPaint()

    // the advance of each char that is painted; grows as needed, never shrinks
    private var widths = FloatArray(256)

    /**
     * Paints text[start, end) with [spans].
     *
     * @param x where the text starts
     * @param baseline the baseline of the row
     * @param rowTop the top of the row, for backgrounds
     * @param rowBottom the bottom of the row
     * @param basePaint the editor's text paint: size, typeface and the color of
     *        text that has no color of its own
     */
    /**
     * How far apart the tab stops are (TextMetrics.tabWidth); [draw]'s [start] is the
     * start of the row they count from. 0: tabs as wide as their glyph.
     */
    var tabWidth: Float = 0f

    fun draw(
        canvas: Canvas, text: String, spans: Spanned, start: Int, end: Int,
        x: Float, baseline: Float, rowTop: Float, rowBottom: Float, basePaint: TextPaint,
        // everything bold, whatever the spans say (a matching bracket)
        forceBold: Boolean = false,
        // inlay hints of the buffer line the text is (text[0] is column 1); null for none
        inlays: InlayHints? = null,
        line: Int = 0,
    ) {
        if (end <= start) return
        val rowInlays = inlays?.on(line)?.filter { it.column - 1 in start..end }.orEmpty()

        if (widths.size < end - start) {
            widths = FloatArray(Math.max(end - start, widths.size * 2))
        }
        // measured in the plain style: bold and italic here are drawn by thickening
        // and slanting the same glyphs, which leaves their advances as they are
        basePaint.getTextWidths(text, start, end, widths)
        val hasTabs = tabWidth > 0f && TabStops.hasTab(text, start, end)
        if (hasTabs) {
            TabStops.applyTo(text, start, end, widths, tabWidth)
        }

        paint.set(basePaint)
        val plainColor = basePaint.color
        val underlineOffset = Math.max(1f, paint.descent() / 3f)
        val underlineThickness = Math.max(1f, paint.textSize / 14f)

        var runStart = start
        var runX = x
        while (runStart < end) {
            // a run ends where any style begins or ends (or at the end of the piece)
            var runEnd = spans.nextSpanTransition(runStart, end, CharacterStyle::class.java)
                .coerceIn(runStart + 1, end)
            // an inlay before a char ends the run there, and is drawn before the next one
            for (inlay in rowInlays) {
                val at = inlay.column - 1
                if (at in runStart + 1 until runEnd) runEnd = at
                if (at == runStart) runX += drawInlay(canvas, inlays!!, inlay, runX, baseline, rowTop, rowBottom)
            }

            var runWidth = 0f
            for (index in runStart until runEnd) {
                runWidth += widths[index - start]
            }

            // background color; a later span wins (a highlight drawn over a block color)
            spans.getSpans(runStart, runEnd, BackgroundColorSpan::class.java).lastOrNull()?.let {
                paint.color = it.backgroundColor
                canvas.drawRect(runX, rowTop, runX + runWidth, rowBottom, paint)
            }

            // foreground color; a later span wins (semantic colors laid over the syntax colors)
            paint.color = spans.getSpans(runStart, runEnd, ForegroundColorSpan::class.java)
                .lastOrNull()?.foregroundColor ?: plainColor

            // bold, italic
            val style = spans.getSpans(runStart, runEnd, StyleSpan::class.java).firstOrNull()?.style
                ?: Typeface.NORMAL
            paint.isFakeBoldText = forceBold || style == Typeface.BOLD || style == Typeface.BOLD_ITALIC
            paint.textSkewX = if (style == Typeface.ITALIC || style == Typeface.BOLD_ITALIC) -0.2f else 0f

            // the text; a tab is only room, up to its stop
            if (hasTabs && TabStops.hasTab(text, runStart, runEnd)) {
                drawAroundTabs(canvas, text, runStart, runEnd, runX, baseline, start)
            } else {
                canvas.drawText(text, runStart, runEnd, runX, baseline, paint)
            }

            // underline: a little below the baseline, in the color of the text
            if (spans.getSpans(runStart, runEnd, UnderlineSpan::class.java).isNotEmpty()) {
                val top = baseline + underlineOffset
                canvas.drawRect(runX, top, runX + runWidth, top + underlineThickness, paint)
            }

            // strikethrough (deprecated symbols): a line through the middle of the text
            if (spans.getSpans(runStart, runEnd, StrikethroughSpan::class.java).isNotEmpty()) {
                val middle = baseline + (paint.ascent() + paint.descent()) / 2f
                canvas.drawRect(runX, middle, runX + runWidth, middle + underlineThickness, paint)
            }

            // a diagnostic: a wavy line under the run, in its color
            spans.getSpans(runStart, runEnd, SquiggleSpan::class.java).firstOrNull()?.let {
                drawSquiggle(canvas, it, runX, runX + runWidth, baseline + underlineOffset, underlineThickness)
            }

            runX += runWidth
            runStart = runEnd
        }
        // inlays after the end of the line
        if (end == text.length) {
            for (inlay in rowInlays) {
                if (inlay.column - 1 >= end) runX += drawInlay(canvas, inlays!!, inlay, runX, baseline, rowTop, rowBottom)
            }
        }
    }

    private val inlayFill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    private val wavePath = android.graphics.Path()
    private val wavePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        style = android.graphics.Paint.Style.STROKE
    }

    // One inlay at [x]: a rounded pill with its label (a value: no pill, italic); returns its width.
    private fun drawInlay(
        canvas: Canvas, hints: InlayHints, inlay: Inlay, x: Float, baseline: Float, rowTop: Float, rowBottom: Float
    ): Float {
        val width = hints.width(inlay)
        val left = x + hints.gap
        val right = x + width - hints.gap
        val inset = (rowBottom - rowTop) * 0.12f
        val textPaint = hints.paint
        if (inlay.kind != Inlay.KIND_VALUE) {
            inlayFill.color = hints.background
            val radius = (rowBottom - rowTop) * 0.25f
            canvas.drawRoundRect(left, rowTop + inset, right, rowBottom - inset, radius, radius, inlayFill)
        }
        var textX = left + hints.padding
        inlay.swatch?.let { color ->
            val size = textPaint.textSize * 0.7f
            val top = baseline - size
            inlayFill.color = color
            canvas.drawRoundRect(textX, top, textX + size, baseline, size * 0.2f, size * 0.2f, inlayFill)
            textX += textPaint.textSize * 0.9f
        }
        textPaint.color = if (inlay.kind == Inlay.KIND_VALUE) hints.valueColor else hints.textColor
        textPaint.textSkewX = if (inlay.kind == Inlay.KIND_VALUE) -0.2f else 0f
        canvas.drawText(inlay.label, textX, baseline, textPaint)
        return width
    }

    private fun drawSquiggle(canvas: Canvas, span: SquiggleSpan, left: Float, right: Float, top: Float, thickness: Float) {
        wavePaint.color = span.color
        wavePaint.strokeWidth = thickness
        if (span.straight) {
            canvas.drawLine(left, top + thickness, right, top + thickness, wavePaint)
            return
        }
        val step = thickness * 3f
        wavePath.reset()
        wavePath.moveTo(left, top + step / 2)
        var x = left
        var up = true
        while (x < right) {
            val next = Math.min(x + step, right)
            wavePath.lineTo(next, if (up) top else top + step)
            up = !up
            x = next
        }
        canvas.drawPath(wavePath, wavePaint)
    }

    // A run with tabs: the pieces between them drawn where the widths put them.
    // [rowStart] is where the widths start.
    private fun drawAroundTabs(
        canvas: Canvas, text: String, runStart: Int, runEnd: Int, runX: Float, baseline: Float, rowStart: Int
    ) {
        var pieceStart = runStart
        var pieceX = runX
        var x = runX
        for (index in runStart until runEnd) {
            if (text[index] == '\t') {
                if (index > pieceStart) canvas.drawText(text, pieceStart, index, pieceX, baseline, paint)
                x += widths[index - rowStart]
                pieceStart = index + 1
                pieceX = x
            } else {
                x += widths[index - rowStart]
            }
        }
        if (pieceStart < runEnd) canvas.drawText(text, pieceStart, runEnd, pieceX, baseline, paint)
    }
}
