package com.codeforge.plugin.rainbowbrackets

import com.codeforge.libs.plugin_api.TextDecoration

/** Rainbow-Brackets-Logik: Klammern im Code (nicht in Text/Kommentaren) nach Verschachtelungstiefe färben. */
internal object BracketPairs {
    val DEFAULT_COLORS = listOf(0xFFFFD700.toInt(), 0xFFDA70D6.toInt(), 0xFF179FFF.toInt())
    private const val MISMATCH = 0xFFFF1744.toInt()
    private const val OPEN = "([{"
    private const val CLOSE = ")]}"

    fun decorations(text: String, language: String, colors: List<Int>, alpha: Int, max: Int): List<TextDecoration> {
        val mask = CodeScan.codeMask(text, CodeScan.spans(text, CodeScan.syntax(language)))
        val out = ArrayList<TextDecoration>()
        val stack = ArrayList<Char>()
        for (i in text.indices) {
            if (out.size >= max) break
            val c = text[i]
            if (!mask[i]) continue
            val open = OPEN.indexOf(c)
            val close = CLOSE.indexOf(c)
            when {
                open >= 0 -> {
                    val color = colors[stack.size % colors.size]
                    stack += c
                    out += TextDecoration(i, i + 1, Colors.withAlpha(color, alpha), color)
                }
                close >= 0 -> {
                    val matches = stack.isNotEmpty() && stack.last() == OPEN[close]
                    if (matches) {
                        stack.removeAt(stack.lastIndex)
                        val color = colors[stack.size % colors.size]
                        out += TextDecoration(i, i + 1, Colors.withAlpha(color, alpha), color)
                    } else {
                        out += TextDecoration(i, i + 1, Colors.withAlpha(MISMATCH, alpha), MISMATCH)
                    }
                }
            }
        }
        return out
    }
}
