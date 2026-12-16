/**
 * Modul: :code-plugins:auto-rename-tag
 *
 * Findet Tag-Paare in HTML/XML und leitet aus einer Änderung (alter → neuer Text) ab, ob der Name eines Tags
 * bearbeitet wurde; dann liefert [rename] die Änderung am Partner-Tag. Reine Logik – TagRenamerTest.
 */
package com.codeforge.plugin.autorenametag

/** Ein Tag: Name von [nameStart] bis [nameEnd] (exklusiv), [closing] für `</…>`. */
data class Tag(val name: String, val nameStart: Int, val nameEnd: Int, val closing: Boolean)

/** Änderung am Partner: [start] bis [end] im neuen Text durch [newText] ersetzen. */
data class TagEdit(val start: Int, val end: Int, val newText: String)

object TagRenamer {
    private val VOID = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr",
    )
    private const val MAX_TEXT = 2_000_000

    /** Alle öffnenden und schließenden Tags (ohne selbstschließende, void-Elemente, Kommentare, CDATA, `<?`/`<!`). */
    fun tags(text: String, html: Boolean): List<Tag> {
        val out = mutableListOf<Tag>()
        var i = 0
        while (i < text.length) {
            val lt = text.indexOf('<', i)
            if (lt < 0 || lt + 1 >= text.length) break
            i = when {
                text.startsWith("<!--", lt) -> text.indexOf("-->", lt + 4).let { if (it < 0) text.length else it + 3 }
                text.startsWith("<![CDATA[", lt) -> text.indexOf("]]>", lt).let { if (it < 0) text.length else it + 3 }
                text[lt + 1] == '!' || text[lt + 1] == '?' -> text.indexOf('>', lt).let { if (it < 0) text.length else it + 1 }
                else -> scanTag(text, lt, html, out)
            }
        }
        return out
    }

    // Liest ein Tag ab `<`; liefert die Position nach `>` (oder nach dem Namen, wenn keins folgt).
    private fun scanTag(text: String, lt: Int, html: Boolean, out: MutableList<Tag>): Int {
        val closing = text.getOrNull(lt + 1) == '/'
        val start = lt + if (closing) 2 else 1
        var end = start
        while (end < text.length && isNameChar(text[end], end == start)) end++
        if (end == start) return lt + 1
        val gt = findTagEnd(text, end)
        val selfClosing = gt > 0 && text[gt - 1] == '/'
        val name = text.substring(start, end)
        val void = html && name.lowercase() in VOID
        if (!selfClosing && !(void && !closing)) out += Tag(name, start, end, closing)
        return if (gt < 0) end else gt + 1
    }

    // Ende des Tags; Attributwerte in Anführungszeichen dürfen `>` enthalten.
    private fun findTagEnd(text: String, from: Int): Int {
        var quote = ' '
        for (i in from until text.length) {
            val c = text[i]
            when {
                quote != ' ' -> if (c == quote) quote = ' '
                c == '"' || c == '\'' -> quote = c
                c == '>' -> return i
                c == '<' -> return -1
            }
        }
        return -1
    }

    private fun isNameChar(c: Char, first: Boolean): Boolean =
        c.isLetter() || c == '_' || (!first && (c.isDigit() || c == '-' || c == ':' || c == '.'))

    /** Partner jedes Tags (Index → Index) über einen Stapel; nicht passende bleiben ohne Partner. */
    fun pairs(tags: List<Tag>): Map<Int, Int> {
        val result = HashMap<Int, Int>()
        val stack = ArrayDeque<Int>()
        tags.forEachIndexed { i, t ->
            if (!t.closing) {
                stack.addLast(i)
            } else {
                val match = stack.indexOfLast { tags[it].name == t.name }
                if (match >= 0) {
                    val open = stack[match]
                    while (stack.size > match) stack.removeLast()
                    result[open] = i
                    result[i] = open
                }
            }
        }
        return result
    }

    /**
     * Wenn sich zwischen [old] und [new] nur der Name eines Tags geändert hat, die passende Änderung am Partner
     * (im neuen Text); sonst `null`.
     */
    fun rename(old: String, new: String, html: Boolean): TagEdit? {
        if (old == new || old.length > MAX_TEXT || new.length > MAX_TEXT) return null
        var prefix = 0
        val max = minOf(old.length, new.length)
        while (prefix < max && old[prefix] == new[prefix]) prefix++
        var suffix = 0
        while (suffix < max - prefix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
        val oldEnd = old.length - suffix
        val delta = new.length - old.length
        val oldTags = tags(old, html)
        val index = oldTags.indexOfFirst { prefix >= it.nameStart && oldEnd <= it.nameEnd }
        if (index < 0) return null
        val edited = oldTags[index]
        val partner = pairs(oldTags)[index]?.let(oldTags::get) ?: return null
        val newName = nameAt(new, edited.nameStart) ?: return null
        if (newName.isEmpty() || newName == edited.name) return null
        // Partner liegt vollständig vor oder hinter der Änderung → Lage im neuen Text bekannt.
        val shift = if (partner.nameStart >= oldEnd) delta else 0
        val start = partner.nameStart + shift
        val end = partner.nameEnd + shift
        if (new.substring(start, end) != edited.name) return null
        return TagEdit(start, end, newName)
    }

    private fun nameAt(text: String, start: Int): String? {
        if (start > text.length) return null
        var end = start
        while (end < text.length && isNameChar(text[end], end == start)) end++
        return text.substring(start, end)
    }
}
