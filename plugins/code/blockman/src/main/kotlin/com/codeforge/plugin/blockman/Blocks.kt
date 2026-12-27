package com.codeforge.plugin.blockman

import com.codeforge.libs.plugin_api.TextDecoration

/**
 * Blockman-Logik: mehrzeilige Klammerblöcke als hinterlegte Kästen ab der Einrückung der öffnenden Zeile; verschachtelte
 * Blöcke überlagern sich (tiefer = dunkler), der Block um den Cursor und seine Eltern etwas kräftiger.
 */
internal object Blocks {
    /** Block von [open] bis [close] (Offsets der Klammern), Tiefe [depth] ab 0. */
    data class Block(val open: Int, val close: Int, val depth: Int)

    val DEFAULT_COLORS = listOf(0xFF4FC3F7.toInt(), 0xFF81C784.toInt(), 0xFFFFB74D.toInt(), 0xFFBA68C8.toInt())

    fun blocks(text: String, language: String, pairs: String): List<Block> {
        val mask = CodeScan.codeMask(text, CodeScan.spans(text, CodeScan.syntax(language)))
        val opens = pairs.filterIndexed { i, _ -> i % 2 == 0 }
        val closes = pairs.filterIndexed { i, _ -> i % 2 == 1 }
        val stack = ArrayList<Int>()
        val out = ArrayList<Block>()
        for (i in text.indices) {
            if (!mask[i]) continue
            val c = text[i]
            when {
                opens.indexOf(c) >= 0 -> stack += i
                closes.indexOf(c) >= 0 -> {
                    val want = opens[closes.indexOf(c)]
                    val at = stack.indexOfLast { text[it] == want }
                    if (at >= 0) {
                        val open = stack[at]
                        while (stack.size > at) stack.removeAt(stack.lastIndex)
                        if (text.indexOf('\n', open).let { it in 0 until i }) out += Block(open, i, stack.size)
                    }
                }
            }
        }
        return out.sortedBy { it.open }
    }

    @Suppress("LongParameterList")
    fun decorations(
        text: String,
        blocks: List<Block>,
        cursor: Int,
        colors: List<Int>,
        alpha: Int,
        focusAlpha: Int,
        max: Int,
    ): List<TextDecoration> {
        // Blöcke um den Cursor zuerst, dann nach Abstand zum Cursor – so bleibt die Umgebung bei vielen Blöcken vollständig.
        val ordered = blocks.sortedWith(
            compareBy<Block> { if (cursor in it.open..it.close) 0 else 1 }.thenBy { distance(it, cursor) },
        )
        val out = ArrayList<TextDecoration>()
        for (b in ordered) {
            val focus = cursor in b.open..b.close
            val lines = segments(text, b)
            if (out.size + lines.size > max) continue
            val color = Colors.withAlpha(colors[b.depth % colors.size], if (focus) focusAlpha else alpha)
            lines.forEach { (s, e) -> out += TextDecoration(s, e, color) }
        }
        return out
    }

    private fun distance(b: Block, cursor: Int): Int = when {
        cursor < b.open -> b.open - cursor
        cursor > b.close -> cursor - b.close
        else -> 0
    }

    /** Je Zeile des Blocks der Bereich ab der Einrückungsspalte der öffnenden Zeile bis Zeilenende (ohne Leerzeilen). */
    private fun segments(text: String, b: Block): List<Pair<Int, Int>> {
        val firstLine = text.lastIndexOf('\n', b.open - 1) + 1
        var indent = 0
        while (firstLine + indent < b.open && text[firstLine + indent].let { it == ' ' || it == '\t' }) indent++
        val out = ArrayList<Pair<Int, Int>>()
        var lineStart = firstLine
        while (lineStart <= b.close) {
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
            val end = if (lineEnd > b.close) b.close + 1 else lineEnd
            val start = lineStart + minOf(indent, end - lineStart)
            if (start < end) out += start to end
            lineStart = lineEnd + 1
        }
        return out
    }
}
