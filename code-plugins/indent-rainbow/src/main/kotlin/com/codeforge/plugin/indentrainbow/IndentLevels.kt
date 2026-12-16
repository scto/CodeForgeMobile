package com.codeforge.plugin.indentrainbow

import com.codeforge.libs.plugin_api.TextDecoration

/** Indent-Rainbow-Logik: Einrückungsstufen am Zeilenanfang abwechselnd färben, falsche Einrückung rot. */
internal object IndentLevels {
    val DEFAULT_COLORS = listOf(0xFFFFFF40.toInt(), 0xFF7FFF7F.toInt(), 0xFFFF7FFF.toInt(), 0xFF4FECEC.toInt())
    private const val ERROR = 0xFFFF1744.toInt()

    @Suppress("LongParameterList")
    fun decorations(text: String, tabSize: Int, colors: List<Int>, alpha: Int, errorAlpha: Int, max: Int): List<TextDecoration> {
        val out = ArrayList<TextDecoration>()
        var lineStart = 0
        while (lineStart <= text.length && out.size < max) {
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
            var i = lineStart
            while (i < lineEnd && (text[i] == ' ' || text[i] == '\t')) i++
            // Leerzeilen und reine Leerraum-Zeilen bleiben ohne Färbung.
            if (i in (lineStart + 1) until lineEnd) line(text, lineStart, i, tabSize, colors, alpha, errorAlpha, out)
            lineStart = lineEnd + 1
        }
        return if (out.size > max) out.subList(0, max) else out
    }

    @Suppress("LongParameterList")
    private fun line(
        text: String,
        start: Int,
        end: Int,
        tabSize: Int,
        colors: List<Int>,
        alpha: Int,
        errorAlpha: Int,
        out: MutableList<TextDecoration>,
    ) {
        val spaces = (start until end).count { text[it] == ' ' }
        val mixed = spaces in 1 until end - start
        if (mixed || (spaces == end - start && spaces % tabSize != 0)) {
            out += TextDecoration(start, end, Colors.withAlpha(ERROR, errorAlpha))
            return
        }
        var i = start
        var level = 0
        while (i < end) {
            val unit = if (text[i] == '\t') 1 else tabSize
            out += TextDecoration(i, i + unit, Colors.withAlpha(colors[level % colors.size], alpha))
            i += unit
            level++
        }
    }

    /** Einrückungsbreite: aus der Einstellung oder aus dem häufigsten Abstand der Zeilen (2, 4 oder 8). */
    fun detectTabSize(text: String): Int {
        val counts = IntArray(9)
        text.lineSequence().take(SAMPLE_LINES).forEach { line ->
            val n = line.takeWhile { it == ' ' }.length
            if (n in 1 until line.length) {
                for (size in intArrayOf(8, 4, 2)) if (n % size == 0) counts[size]++
            }
        }
        val total = counts[2]
        return when {
            total == 0 -> DEFAULT_TAB
            counts[4] * 10 >= total * 9 -> if (counts[8] * 10 >= total * 9) 8 else 4
            else -> 2
        }
    }

    const val DEFAULT_TAB = 4
    private const val SAMPLE_LINES = 2_000
}
