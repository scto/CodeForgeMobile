package com.codeforge.plugin.bettercomments

import com.codeforge.libs.plugin_api.TextDecoration

/**
 * Better-Comments-Logik: Kommentarzeilen, deren Text mit einem Kennzeichen beginnt (`!`, `?`, `//`, `todo`, `*`),
 * werden farbig hinterlegt – je Zeile, auch innerhalb von Blockkommentaren.
 */
internal object CommentTags {
    /** Kennzeichen [tag] (Kleinschreibung egal) mit Farbe [color] (ARGB, Deckkraft wird gesetzt). */
    data class Tag(val tag: String, val color: Int)

    val DEFAULT_TAGS = "!=#FF2D00,?=#3498DB,//=#9E9E9E,todo=#FF8C00,*=#98C379"

    fun parseTags(value: String): List<Tag> = value.split(',').mapNotNull { entry ->
        val tag = entry.substringBeforeLast('=').trim()
        val color = Colors.parse(entry.substringAfterLast('=', ""))
        if (tag.isEmpty() || color == null) null else Tag(tag.lowercase(), color)
    }.sortedByDescending { it.tag.length }

    fun decorations(text: String, language: String, tags: List<Tag>, alpha: Int): List<TextDecoration> {
        val syntax = CodeScan.syntax(language)
        val markers = syntax.line + syntax.blocks.flatMap { listOf(it.first, it.second) }
        val out = ArrayList<TextDecoration>()
        CodeScan.spans(text, syntax).filter { it.kind == CodeScan.Kind.COMMENT }.forEach { span ->
            var lineStart = span.start
            while (lineStart < span.end) {
                val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0 || it > span.end) span.end else it }
                tagLine(text, lineStart, lineEnd, markers, tags)?.let { (from, tag) ->
                    if (from < lineEnd) out += TextDecoration(from, lineEnd, Colors.withAlpha(tag.color, alpha))
                }
                lineStart = lineEnd + 1
            }
        }
        return out
    }

    /** Beginn des Inhalts und passendes Kennzeichen der Kommentarzeile [start]..[end] – oder null. */
    private fun tagLine(text: String, start: Int, end: Int, markers: List<String>, tags: List<Tag>): Pair<Int, Tag>? {
        var i = start
        while (i < end && text[i].isWhitespace()) i++
        val contentStart = i
        val marker = markers.filter { text.startsWith(it, i) }.maxByOrNull { it.length }
        if (marker != null) i += marker.length
        // In Blockkommentaren: führende „*“ (Javadoc-Stil) überspringen, aber nicht das Kennzeichen „*“ selbst.
        if (marker == null && i < end && text[i] == '*' && i + 1 < end && text[i + 1].isWhitespace()) i++
        while (i < end && text[i] == ' ') i++
        val rest = text.substring(i, end).lowercase()
        // Kennzeichen braucht Text dahinter – so bleiben „/**“ und „*/“ ohne Färbung.
        val tag = tags.firstOrNull { rest.startsWith(it.tag) && rest.substring(it.tag.length).isNotBlank() } ?: return null
        return contentStart to tag
    }
}
