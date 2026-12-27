/**
 * Modul: :feature:editor
 *
 * Sticky Scroll und Minimap für xedit (wie in Sora): oben bleiben die Kopfzeilen der Blöcke stehen, in denen die
 * erste sichtbare Zeile liegt (Tipp springt hin); rechts zeigt eine verkleinerte Übersicht den ganzen Text mit
 * Syntaxfarben und dem sichtbaren Ausschnitt (Tippen/Ziehen scrollt). Gezeichnet über dem Text, in Inhaltskoordinaten.
 */
package com.codeforge.feature.editor.xedit

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.text.Spanned
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import x.github.module.editor.render.LineStyler

/** Farben der Überlagerungen (ARGB). */
internal data class OverlayColors(
    val background: Int = 0xFF1E1E1E.toInt(),
    val text: Int = 0xFFD4D4D4.toInt(),
    val lineNumber: Int = 0xFF858585.toInt(),
    val divider: Int = 0x33FFFFFF,
    val viewport: Int = 0x26FFFFFF,
)

/** Kopfzeilen der Blöcke um eine Zeile (rein, testbar). */
internal object StickyScopes {
    private const val MAX_SCAN = 3000

    /**
     * Kopfzeilen (1-basiert, äußerste zuerst) der Blöcke, die [line] umschließen. Mit [ranges] (Faltungsbereiche des
     * Sprachservers, 1-basiert) aus diesen, sonst nach Einrückung. Höchstens [max] Zeilen (die innersten).
     */
    fun headers(line: Int, max: Int, tabSize: Int, ranges: List<IntRange>, text: (Int) -> String): List<Int> {
        if (max <= 0 || line <= 1) return emptyList()
        val found = if (ranges.isNotEmpty()) {
            ranges.filter { it.first < line && line <= it.last }.map { it.first }.distinct().sorted()
        } else {
            byIndent(line, tabSize, text)
        }
        return found.takeLast(max)
    }

    private fun byIndent(line: Int, tabSize: Int, text: (Int) -> String): List<Int> {
        var current = indentOf(text(line), tabSize)
        var probe = line
        // Leere Zeile oben: Einrückung der nächsten Zeile mit Text
        while (current < 0 && probe > 1) current = indentOf(text(--probe), tabSize)
        if (current <= 0) return emptyList()
        val out = ArrayList<Int>()
        var l = line - 1
        var steps = 0
        while (l >= 1 && current > 0 && steps < MAX_SCAN) {
            val indent = indentOf(text(l), tabSize)
            if (indent in 0 until current) {
                out += l
                current = indent
            }
            l--
            steps++
        }
        return out.reversed()
    }

    /** Einrückung in Spalten; -1 für leere Zeilen. */
    fun indentOf(text: String, tabSize: Int): Int {
        var width = 0
        for (c in text) {
            width += when (c) {
                ' ' -> 1
                '\t' -> tabSize - width % tabSize
                else -> return width
            }
        }
        return -1
    }
}

/** Sticky Scroll: Kopfzeilen oben im sichtbaren Bereich. */
internal class XEditStickyScroll(private val view: CfXEditView) {
    var enabled = false
    var maxLines = DEFAULT_MAX
    var ranges: List<IntRange> = emptyList()
    var colors = OverlayColors()

    private val fill = Paint()
    private val numbers = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private var shown: List<Int> = emptyList()

    /** Zeichnet die Kopfzeilen; Canvas in Inhaltskoordinaten (Ursprung = Inhalt, verschoben um den Scroll). */
    fun draw(canvas: Canvas, paint: TextPaint, styler: LineStyler?) {
        shown = emptyList()
        val lh = view.getLineHeight()
        if (!enabled || lh <= 0 || view.getLineCount() < 2) return
        val topRow = view.scrollY / lh
        val topLine = view.textLayout.getBufferLine(topRow + 1)
        val headers = StickyScopes.headers(topLine, maxLines, view.getTabSize(), ranges) { view.getLine(it) }
        shown = headers
        if (headers.isNotEmpty()) drawHeaders(canvas, paint, styler, headers, lh)
    }

    private fun drawHeaders(canvas: Canvas, paint: TextPaint, styler: LineStyler?, headers: List<Int>, lh: Int) {
        val left = view.scrollX.toFloat()
        val top = view.scrollY.toFloat()
        val width = view.width.toFloat()
        fill.color = colors.background
        canvas.drawRect(left, top, left + width, top + headers.size * lh, fill)
        val gutter = view.gutterWidthPx()
        numbers.set(paint)
        numbers.color = colors.lineNumber
        numbers.textAlign = Paint.Align.RIGHT
        headers.forEachIndexed { i, line ->
            val baseline = top + i * lh + view.baselineOffset()
            if (gutter > 0) canvas.drawText(line.toString(), left + gutter - lh * NUMBER_GAP, baseline, numbers)
            OverlayText.drawStyled(canvas, paint, styler, view.getLine(line), line, left + view.textInset(), baseline, colors.text, view.getTabSize())
        }
        fill.color = colors.divider
        canvas.drawRect(left, top + headers.size * lh, left + width, top + headers.size * lh + view.resources.displayMetrics.density, fill)
    }

    /** Zeile unter [y] (Ansichtskoordinaten) im Sticky-Bereich oder `null`. */
    fun lineAt(y: Float): Int? {
        val lh = view.getLineHeight()
        if (shown.isEmpty() || lh <= 0) return null
        val index = ((y - view.paddingTop) / lh).toInt()
        return shown.getOrNull(index)
    }

    private companion object {
        const val DEFAULT_MAX = 3
        const val NUMBER_GAP = 0.4f
    }
}

/** Minimap rechts: Zeilen als farbige Striche, gepuffert als Bitmap. */
internal class XEditMinimap(private val view: CfXEditView) {
    var enabled = false
    var colors = OverlayColors()

    private val fill = Paint()
    private var bitmap: Bitmap? = null
    private var builtFor: Triple<Long, Int, Int>? = null
    private var firstLine = 1
    private var pendingRebuild = false
    private var lastTextVersion = -1L
    private var lastBuild = 0L

    private val density get() = view.resources.displayMetrics.density

    /** Breite der Minimap in px (0 = aus). */
    fun width(): Int = if (!enabled) 0 else (view.width * WIDTH_FRACTION).toInt().coerceAtMost((MAX_WIDTH_DP * density).toInt())

    private fun rowHeight(): Float = (ROW_DP * density).coerceAtLeast(2f)

    /** Zeichnet die Minimap; Canvas in Inhaltskoordinaten. */
    fun draw(canvas: Canvas, styler: LineStyler?) {
        val w = width()
        val h = view.height
        if (w <= 0 || h <= 0) return
        val rh = rowHeight()
        val lines = view.getLineCount()
        val visible = (h / rh).toInt().coerceAtLeast(1)
        val maxScroll = view.maxScrollY.coerceAtLeast(1)
        val fraction = (view.scrollY.toFloat() / maxScroll).coerceIn(0f, 1f)
        firstLine = if (lines <= visible) 1 else 1 + ((lines - visible) * fraction).toInt()
        ensureBitmap(w, h, styler)
        val left = view.scrollX + view.width - w.toFloat()
        val top = view.scrollY.toFloat()
        bitmap?.let { canvas.drawBitmap(it, left, top, null) }
        // sichtbarer Ausschnitt
        val lh = view.getLineHeight().coerceAtLeast(1)
        val topLine = view.textLayout.getBufferLine(view.scrollY / lh + 1)
        val bottomLine = view.textLayout.getBufferLine(((view.scrollY + view.viewportHeight) / lh).coerceAtLeast(1))
        fill.color = colors.viewport
        val y1 = top + (topLine - firstLine) * rh
        val y2 = top + (bottomLine - firstLine + 1) * rh
        canvas.drawRect(left, y1.coerceAtLeast(top), left + w, y2.coerceAtMost(top + h), fill)
        fill.color = colors.divider
        canvas.drawRect(left, top, left + density, top + h, fill)
    }

    /** Zeile unter [y] (Ansichtskoordinaten). */
    fun lineAt(y: Float): Int = (firstLine + ((y - view.paddingTop) / rowHeight()).toInt()).coerceIn(1, view.getLineCount())

    /** Ob [x] (Ansichtskoordinaten) auf der Minimap liegt. */
    fun contains(x: Float): Boolean = enabled && x >= view.width - width()

    private fun ensureBitmap(w: Int, h: Int, styler: LineStyler?) {
        val version = view.currentTextVersion
        val key = Triple(version, firstLine, w * MULT + h)
        if (builtFor == key && bitmap != null) return
        val now = System.currentTimeMillis()
        // Tippen: höchstens alle 300 ms neu aufbauen, dazwischen das alte Bild zeigen.
        val typing = version != lastTextVersion && builtFor?.second == firstLine
        if (bitmap != null && typing && now - lastBuild < THROTTLE_MS) {
            if (!pendingRebuild) {
                pendingRebuild = true
                view.postDelayed({ pendingRebuild = false; view.invalidate() }, THROTTLE_MS)
            }
            return
        }
        val bmp = bitmap?.takeIf { it.width == w && it.height == h } ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(colors.background)
        val canvas = Canvas(bmp)
        val rh = rowHeight()
        val cw = rh * CHAR_FACTOR
        val last = (firstLine + (h / rh).toInt()).coerceAtMost(view.getLineCount())
        for (line in firstLine..last) {
            val text = view.getLine(line)
            if (text.isBlank()) continue
            val y = (line - firstLine) * rh
            OverlayText.drawBlocks(canvas, fill, styler, text, line, y, rh * BAR, cw, colors.text, view.getTabSize())
        }
        bitmap = bmp
        builtFor = key
        lastTextVersion = version
        lastBuild = now
    }

    private companion object {
        const val WIDTH_FRACTION = 0.14f
        const val MAX_WIDTH_DP = 110
        const val ROW_DP = 2.5f
        const val CHAR_FACTOR = 0.45f
        const val BAR = 0.7f
        const val THROTTLE_MS = 300L
        const val MULT = 100_000
    }
}

/** Text einer Zeile mit Syntaxfarben zeichnen (Sticky) bzw. als Striche (Minimap). */
internal object OverlayText {
    // Farbe je Zeichen von [text] (Grundfarbe [base]).
    private fun colorsOf(styler: LineStyler?, text: String, line: Int, base: Int): IntArray {
        val colors = IntArray(text.length) { base }
        val spans = runCatching { styler?.styleLine(text, line, 0, 0, text.length) }.getOrNull() as? Spanned ?: return colors
        spans.getSpans(0, text.length, ForegroundColorSpan::class.java).forEach { s ->
            val from = spans.getSpanStart(s).coerceIn(0, text.length)
            val to = spans.getSpanEnd(s).coerceIn(from, text.length)
            for (i in from until to) colors[i] = s.foregroundColor
        }
        return colors
    }

    /** Zeichnet [text] ab [x] mit Syntaxfarben, Läufe gleicher Farbe am Stück. */
    fun drawStyled(canvas: Canvas, paint: TextPaint, styler: LineStyler?, text: String, line: Int, x: Float, baseline: Float, base: Int, tabSize: Int) {
        val expanded = expandTabs(text, tabSize)
        val colors = colorsOf(styler, text, line, base)
        val mapped = IntArray(expanded.first.length) { i -> colors.getOrElse(expanded.second[i]) { base } }
        val out = TextPaint(paint)
        var start = 0
        var cursor = x
        while (start < mapped.size) {
            var end = start + 1
            while (end < mapped.size && mapped[end] == mapped[start]) end++
            out.color = mapped[start]
            canvas.drawText(expanded.first, start, end, cursor, baseline, out)
            cursor += out.measureText(expanded.first, start, end)
            start = end
        }
    }

    /** Striche je Wort in Syntaxfarbe (Minimap). */
    fun drawBlocks(canvas: Canvas, fill: Paint, styler: LineStyler?, text: String, line: Int, y: Float, height: Float, charWidth: Float, base: Int, tabSize: Int) {
        val expanded = expandTabs(text, tabSize)
        val colors = colorsOf(styler, text, line, base)
        val chars = expanded.first
        var i = 0
        while (i < chars.length) {
            if (chars[i].isWhitespace()) {
                i++
                continue
            }
            val color = colors.getOrElse(expanded.second[i]) { base }
            var end = i + 1
            while (end < chars.length && !chars[end].isWhitespace() && colors.getOrElse(expanded.second[end]) { base } == color) end++
            fill.color = color
            canvas.drawRect(i * charWidth, y, end * charWidth, y + height, fill)
            i = end
        }
    }

    // Text mit Leerzeichen statt Tabs und Index des Originalzeichens je Zeichen.
    private fun expandTabs(text: String, tabSize: Int): Pair<String, IntArray> {
        if ('\t' !in text) return text to IntArray(text.length) { it }
        val sb = StringBuilder()
        val origin = ArrayList<Int>()
        text.forEachIndexed { i, c ->
            if (c == '\t') {
                val n = tabSize - sb.length % tabSize
                repeat(n) { sb.append(' '); origin += i }
            } else {
                sb.append(c)
                origin += i
            }
        }
        return sb.toString() to origin.toIntArray()
    }
}
