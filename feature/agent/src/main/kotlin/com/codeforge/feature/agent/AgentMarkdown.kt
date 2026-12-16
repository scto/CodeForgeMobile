package com.codeforge.feature.agent

import androidx.compose.runtime.Immutable

/** Block einer Agent-Antwort (vereinfachtes Markdown, wie es Sprachmodelle liefern). */
@Immutable
sealed interface MdBlock {
    /** Überschrift der Stufe [level] (1–6). */
    data class Heading(val level: Int, val text: String) : MdBlock

    /** Absatz (mehrere Zeilen möglich). */
    data class Paragraph(val text: String) : MdBlock

    /** Codeblock; [closed] = false, solange die Antwort noch gestreamt wird. */
    data class Code(val language: String, val code: String, val closed: Boolean) : MdBlock

    /** Listenpunkt mit Zeichen (• oder 1.) und Einrückungsstufe. */
    data class ListItem(val marker: String, val text: String, val indent: Int) : MdBlock

    /** Zitat. */
    data class Quote(val text: String) : MdBlock

    /** Trennlinie. */
    data object Rule : MdBlock
}

/** Inline-Abschnitt: Text mit Auszeichnung. */
data class MdSpan(val text: String, val bold: Boolean = false, val italic: Boolean = false, val code: Boolean = false, val link: String? = null)

/**
 * Zerlegt Markdown in Blöcke und Inline-Abschnitte. Fehlertolerant für gestreamte Antworten: ein noch offener
 * Codeblock wird als Code gezeigt ([MdBlock.Code.closed] = false).
 */
object AgentMarkdown {
    private val HEADING = Regex("""^(#{1,6})\s+(.*)$""")
    private val FENCE = Regex("""^\s*(```|~~~)\s*([\w+#.\-]*)\s*$""")
    private val LIST = Regex("""^(\s*)([-*+]|\d+[.)])\s+(.*)$""")
    private val RULE = Regex("""^\s*([-*_])(\s*\1){2,}\s*$""")
    private val INLINE = Regex("""`([^`]+)`|\*\*([^*]+)\*\*|__([^_]+)__|\[([^\]]+)]\(([^)\s]+)\)|(?<![\w*])\*([^*\n]+)\*(?![\w*])|(?<![\w_])_([^_\n]+)_(?![\w_])""")

    /** Blöcke von [text]. */
    fun parse(text: String): List<MdBlock> {
        val out = ArrayList<MdBlock>()
        val lines = text.replace("\r\n", "\n").split('\n')
        val paragraph = StringBuilder()
        fun flush() {
            if (paragraph.isNotBlank()) out += MdBlock.Paragraph(paragraph.toString().trim())
            paragraph.clear()
        }
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val fence = FENCE.find(line)
            if (fence != null) {
                flush()
                val marker = fence.groupValues[1]
                val end = (i + 1 until lines.size).firstOrNull { lines[it].trim().startsWith(marker) } ?: lines.size
                out += MdBlock.Code(fence.groupValues[2], lines.subList(i + 1, end).joinToString("\n"), closed = end < lines.size)
                i = end + 1
                continue
            }
            val block = lineBlock(line)
            when {
                line.isBlank() -> {
                    flush()
                }
                block != null -> {
                    flush()
                    out += block
                }
                else -> {
                    paragraph.append(if (paragraph.isEmpty()) "" else "\n").append(line.trimEnd())
                }
            }
            i++
        }
        flush()
        return out
    }

    // Einzeiliger Block (Trennlinie, Überschrift, Listenpunkt, Zitat) oder null für Absatztext.
    private fun lineBlock(line: String): MdBlock? {
        val heading = HEADING.find(line)
        val list = LIST.find(line)
        return when {
            heading != null -> MdBlock.Heading(heading.groupValues[1].length, heading.groupValues[2].trim().trimEnd('#').trim())
            RULE.matches(line) -> MdBlock.Rule
            list != null -> MdBlock.ListItem(
                list.groupValues[2].let { if (it.first().isDigit()) it else "•" },
                list.groupValues[3],
                list.groupValues[1].length / 2,
            )
            line.trimStart().startsWith(">") -> MdBlock.Quote(line.trimStart().removePrefix(">").trim())
            else -> null
        }
    }

    /** Inline-Auszeichnung von [text]: `code`, **fett**, *kursiv*, [Link](url). */
    fun spans(text: String): List<MdSpan> {
        val out = ArrayList<MdSpan>()
        var last = 0
        for (m in INLINE.findAll(text)) {
            if (m.range.first > last) out += MdSpan(text.substring(last, m.range.first))
            val g = m.groupValues
            out += when {
                g[1].isNotEmpty() -> MdSpan(g[1], code = true)
                g[2].isNotEmpty() -> MdSpan(g[2], bold = true)
                g[3].isNotEmpty() -> MdSpan(g[3], bold = true)
                g[4].isNotEmpty() -> MdSpan(g[4], link = g[5])
                g[6].isNotEmpty() -> MdSpan(g[6], italic = true)
                else -> MdSpan(g[7], italic = true)
            }
            last = m.range.last + 1
        }
        if (last < text.length) out += MdSpan(text.substring(last))
        return out
    }
}
