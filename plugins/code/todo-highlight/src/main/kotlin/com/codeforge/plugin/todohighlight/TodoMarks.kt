package com.codeforge.plugin.todohighlight

import com.codeforge.libs.plugin_api.TextDecoration

/** TODO-Highlight-Logik: Schlüsselwörter (TODO, FIXME …) samt folgendem Doppelpunkt hinterlegen und umrahmen. */
internal object TodoMarks {
    /** Schlüsselwort [word] (Großschreibung wie angegeben) mit Farbe [color]. */
    data class Keyword(val word: String, val color: Int)

    val DEFAULT_KEYWORDS = "TODO=#FFBD2A,FIXME=#F06292,BUG=#E53935,HACK=#FF7043,XXX=#AB47BC,NOTE=#42A5F5,REVIEW=#26A69A"

    fun parseKeywords(value: String): List<Keyword> = value.split(',').mapNotNull { entry ->
        val word = entry.substringBefore('=').trim()
        val color = Colors.parse(entry.substringAfter('=', "#FFBD2A"))
        if (word.isEmpty() || color == null) null else Keyword(word, color)
    }

    fun decorations(
        text: String,
        language: String,
        keywords: List<Keyword>,
        onlyComments: Boolean,
        caseSensitive: Boolean,
    ): List<TextDecoration> {
        if (keywords.isEmpty()) return emptyList()
        val byWord = keywords.associateBy { if (caseSensitive) it.word else it.word.uppercase() }
        val pattern = keywords.joinToString("|") { Regex.escape(it.word) }
        val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
        val regex = Regex("(?<![\\w])($pattern)(?![\\w])(\\([^)\\n]{0,40}\\))?:?", options)
        val ranges = if (onlyComments) {
            CodeScan.spans(text, CodeScan.syntax(language)).filter { it.kind == CodeScan.Kind.COMMENT }.map { it.start until it.end }
        } else {
            listOf(text.indices)
        }
        val out = ArrayList<TextDecoration>()
        ranges.forEach { range ->
            if (range.isEmpty()) return@forEach
            regex.findAll(text.substring(range.first, range.last + 1)).forEach { m ->
                val key = if (caseSensitive) m.groupValues[1] else m.groupValues[1].uppercase()
                val kw = byWord[key] ?: return@forEach
                val start = range.first + m.range.first
                out += TextDecoration(start, range.first + m.range.last + 1, Colors.withAlpha(kw.color, BACKGROUND_ALPHA), kw.color)
            }
        }
        return out
    }

    private const val BACKGROUND_ALPHA = 0x66
}
