/**
 * Plugin: Web-Vorschau
 *
 * Markdown → HTML ohne Abhängigkeiten (CommonMark-Kern plus GFM): ATX- und Setext-Überschriften, Absätze mit harten
 * Umbrüchen, Zitate (verschachtelt), Listen (verschachtelt, nummeriert, Aufgaben), Code (Zäune und Einrückung),
 * Tabellen mit Ausrichtung, Trennlinien, HTML-Blöcke und eingebettetes HTML, Bilder, Links (auch Referenzen),
 * Autolinks, Fußnoten sowie fett, kursiv, durchgestrichen und Code.
 */
package com.codeforge.plugin.webpreview

object MarkdownHtml {
    private val ATX = Regex("^ {0,3}(#{1,6})(?:[ \t]+(.*?))?(?:[ \t]+#+)?[ \t]*$")
    private val SETEXT = Regex("^ {0,3}(=+|-+)[ \t]*$")
    private val FENCE = Regex("^( {0,3})(`{3,}|~{3,})[ \t]*([^`\\s]*)?.*$")
    private val RULE = Regex("^ {0,3}([-*_])([ \t]*\\1){2,}[ \t]*$")
    private val BULLET = Regex("^( {0,3})([-*+])([ \t]+|$)(.*)$")
    private val ORDERED = Regex("^( {0,3})(\\d{1,9})([.)])([ \t]+|$)(.*)$")
    private val TASK = Regex("^\\[([ xX])][ \t]+(.*)$", RegexOption.DOT_MATCHES_ALL)
    private val TABLE_SEP = Regex("^ {0,3}\\|?[ \t]*:?-+:?[ \t]*(\\|[ \t]*:?-+:?[ \t]*)*\\|?[ \t]*$")
    private val REF_DEF = Regex("^ {0,3}\\[([^\\]^][^\\]]*)]:[ \t]*<?(\\S+?)>?(?:[ \t]+[\"'(](.*)[\"')])?[ \t]*$")
    private val FOOTNOTE_DEF = Regex("^ {0,3}\\[\\^([^\\]]+)]:[ \t]*(.*)$")
    private val HTML_BLOCK = Regex(
        "^ {0,3}(?:<!--|<\\?|<![A-Z]|</?(?:address|article|aside|blockquote|body|center|details|dialog|dd|div|dl|dt|" +
            "fieldset|figcaption|figure|footer|form|h[1-6]|head|header|hr|html|iframe|legend|li|main|menu|nav|ol|p|" +
            "picture|pre|script|section|style|summary|table|tbody|td|tfoot|th|thead|title|tr|ul|video|audio|img|br|" +
            "svg|kbd|sub|sup)(?:\\s|/?>|$))",
        RegexOption.IGNORE_CASE,
    )

    /** Rendert [markdown] als HTML-Fragment (Inhalt von `<body>`). */
    fun render(markdown: String): String {
        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').replace("\t", "    ").split('\n')
        val ctx = Context()
        val content = lines.filter { line -> !collectDefinition(line, ctx) }
        val body = StringBuilder()
        renderBlocks(content, ctx, body)
        if (ctx.footnotes.isNotEmpty()) {
            body.append("<section class=\"footnotes\"><hr><ol>")
            ctx.footnotes.forEach { (id, text) ->
                body.append("<li id=\"fn-").append(attr(id)).append("\">").append(inline(text, ctx))
                    .append(" <a href=\"#fnref-").append(attr(id)).append("\">↩</a></li>")
            }
            body.append("</ol></section>")
        }
        return body.toString()
    }

    /** Vollständige Seite mit [css] und eingebettetem [body]. */
    fun page(title: String, body: String, css: String): String =
        "<!DOCTYPE html><html><head><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">" +
            "<title>${escape(title)}</title><style>$css</style></head><body>$body</body></html>"

    private class Context {
        val refs = HashMap<String, Pair<String, String?>>()
        val footnotes = LinkedHashMap<String, String>()
    }

    private fun collectDefinition(line: String, ctx: Context): Boolean {
        FOOTNOTE_DEF.matchEntire(line)?.let { m ->
            ctx.footnotes[m.groupValues[1]] = m.groupValues[2]
            return true
        }
        val m = REF_DEF.matchEntire(line) ?: return false
        ctx.refs[m.groupValues[1].lowercase()] = m.groupValues[2] to m.groupValues[3].ifEmpty { null }
        return true
    }

    @Suppress("CyclomaticComplexMethod", "LongMethod", "LoopWithTooManyJumpStatements")
    private fun renderBlocks(lines: List<String>, ctx: Context, out: StringBuilder) {
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            when {
                line.isBlank() -> i++
                FENCE.matches(line) -> i = fence(lines, i, out)
                indent(line) >= CODE_INDENT -> i = indentedCode(lines, i, out)
                RULE.matches(line) -> { out.append("<hr>"); i++ }
                ATX.matches(line) -> {
                    val m = ATX.matchEntire(line)!!
                    heading(m.groupValues[1].length, m.groupValues[2], ctx, out)
                    i++
                }
                line.trimStart().startsWith(">") -> i = quote(lines, i, ctx, out)
                BULLET.matches(line) || ORDERED.matches(line) -> i = list(lines, i, ctx, out)
                HTML_BLOCK.containsMatchIn(line) -> i = htmlBlock(lines, i, out)
                i + 1 < lines.size && line.contains('|') && TABLE_SEP.matches(lines[i + 1]) -> i = table(lines, i, ctx, out)
                else -> i = paragraph(lines, i, ctx, out)
            }
        }
    }

    private fun indent(line: String): Int = line.length - line.trimStart(' ').length

    private fun heading(level: Int, text: String, ctx: Context, out: StringBuilder) {
        val id = text.lowercase().replace(Regex("[^\\p{L}\\p{N} -]"), "").trim().replace(' ', '-')
        out.append("<h").append(level).append(" id=\"").append(attr(id)).append("\">")
            .append(inline(text, ctx)).append("</h").append(level).append('>')
    }

    private fun fence(lines: List<String>, start: Int, out: StringBuilder): Int {
        val m = FENCE.matchEntire(lines[start])!!
        val pad = m.groupValues[1].length
        val marker = m.groupValues[2]
        val lang = m.groupValues[3]
        var i = start + 1
        val body = StringBuilder()
        while (i < lines.size) {
            val t = lines[i].trimStart()
            if (t.startsWith(marker.substring(0, MIN_FENCE)) && t.trimEnd().all { it == marker[0] } && t.trimEnd().length >= marker.length) break
            body.append(lines[i].drop(minOf(pad, indent(lines[i])))).append('\n')
            i++
        }
        out.append("<pre><code")
        if (lang.isNotEmpty()) out.append(" class=\"language-").append(attr(lang)).append('"')
        out.append('>').append(escape(body.toString())).append("</code></pre>")
        return i + 1
    }

    private fun indentedCode(lines: List<String>, start: Int, out: StringBuilder): Int {
        var i = start
        val body = ArrayList<String>()
        while (i < lines.size && (lines[i].isBlank() || indent(lines[i]) >= CODE_INDENT)) {
            body += lines[i].drop(CODE_INDENT)
            i++
        }
        while (body.isNotEmpty() && body.last().isBlank()) body.removeAt(body.lastIndex)
        out.append("<pre><code>").append(escape(body.joinToString("\n") + "\n")).append("</code></pre>")
        return i
    }

    private fun quote(lines: List<String>, start: Int, ctx: Context, out: StringBuilder): Int {
        var i = start
        val inner = ArrayList<String>()
        while (i < lines.size && lines[i].isNotBlank()) {
            val t = lines[i].trimStart()
            // Fortsetzungszeilen ohne „>“ gehören zum Absatz des Zitats (lazy continuation).
            inner += if (t.startsWith(">")) t.removePrefix(">").removePrefix(" ") else t
            i++
        }
        out.append("<blockquote>")
        renderBlocks(inner, ctx, out)
        out.append("</blockquote>")
        return i
    }

    private data class Marker(val ordered: Boolean, val start: Int, val contentIndent: Int, val first: String, val bullet: String)

    private fun marker(line: String): Marker? {
        BULLET.matchEntire(line)?.let { m ->
            val pad = m.groupValues[1].length
            val space = m.groupValues[3].length.coerceIn(1, MAX_MARKER_SPACE)
            return Marker(false, 1, pad + 1 + space, m.groupValues[4], m.groupValues[2])
        }
        ORDERED.matchEntire(line)?.let { m ->
            val pad = m.groupValues[1].length
            val space = m.groupValues[4].length.coerceIn(1, MAX_MARKER_SPACE)
            return Marker(true, m.groupValues[2].toInt(), pad + m.groupValues[2].length + 1 + space, m.groupValues[5], m.groupValues[3])
        }
        return null
    }

    @Suppress("CyclomaticComplexMethod", "NestedBlockDepth", "LoopWithTooManyJumpStatements")
    private fun list(lines: List<String>, start: Int, ctx: Context, out: StringBuilder): Int {
        val first = marker(lines[start])!!
        val items = ArrayList<MutableList<String>>()
        var loose = false
        var i = start
        var listEnded = false
        while (i < lines.size && !listEnded) {
            val m = marker(lines[i])
            if (m == null || m.ordered != first.ordered || m.bullet != first.bullet || RULE.matches(lines[i])) break
            val item = mutableListOf(m.first)
            i++
            while (i < lines.size) {
                val l = lines[i]
                if (l.isBlank()) {
                    var n = i + 1
                    while (n < lines.size && lines[n].isBlank()) n++
                    val next = lines.getOrNull(n)
                    when {
                        next != null && indent(next) >= m.contentIndent -> {
                            repeat(n - i) { item += "" }
                            i = n
                        }
                        next != null && marker(next)?.let { it.ordered == first.ordered && it.bullet == first.bullet } == true -> {
                            loose = true
                            i = n
                            break
                        }
                        else -> {
                            i = n
                            listEnded = true
                            break
                        }
                    }
                    continue
                }
                when {
                    indent(l) >= m.contentIndent -> item += l.drop(m.contentIndent)
                    marker(l) != null -> break
                    item.last().isNotBlank() && !isBlockStart(l) -> item += l.trimStart() // Fortsetzung des Absatzes
                    else -> { listEnded = true; break }
                }
                i++
            }
            // Leerzeile zwischen Blöcken innerhalb eines Punkts macht die Liste „locker“ (Absätze bleiben <p>).
            val trimmed = item.dropLastWhile { it.isBlank() }
            if (trimmed.any { it.isBlank() } && trimmed.zipWithNext().any { (a, b) -> a.isBlank() && indent(b) == 0 && marker(b) == null }) loose = true
            items += trimmed.toMutableList()
        }
        val tag = if (first.ordered) "ol" else "ul"
        out.append('<').append(tag)
        if (first.ordered && first.start != 1) out.append(" start=\"").append(first.start).append('"')
        out.append('>')
        items.forEach { item -> listItem(item, loose, ctx, out) }
        out.append("</").append(tag).append('>')
        return i
    }

    private fun listItem(item: MutableList<String>, loose: Boolean, ctx: Context, out: StringBuilder) {
        val task = TASK.matchEntire(item.first())
        if (task != null) item[0] = task.groupValues[2]
        val html = StringBuilder()
        renderBlocks(item, ctx, html)
        var inner = html.toString()
        if (!loose && inner.startsWith("<p>")) {
            val end = inner.indexOf("</p>")
            inner = inner.substring(PARA_OPEN, end) + inner.substring(end + PARA_CLOSE)
        }
        if (task != null) {
            val checked = if (task.groupValues[1] != " ") " checked" else ""
            out.append("<li class=\"task\"><input type=\"checkbox\" disabled$checked> ").append(inner).append("</li>")
        } else {
            out.append("<li>").append(inner).append("</li>")
        }
    }

    private fun isBlockStart(line: String): Boolean =
        FENCE.matches(line) || ATX.matches(line) || RULE.matches(line) || line.trimStart().startsWith(">") ||
            HTML_BLOCK.containsMatchIn(line)

    private fun htmlBlock(lines: List<String>, start: Int, out: StringBuilder): Int {
        var i = start
        val comment = lines[start].trimStart().startsWith("<!--")
        while (i < lines.size && lines[i].isNotBlank()) {
            out.append(lines[i]).append('\n')
            i++
            if (comment && lines[i - 1].contains("-->")) break
        }
        return i
    }

    private fun cells(line: String): List<String> {
        val t = line.trim().removePrefix("|").let { if (it.endsWith("\\|")) it else it.removeSuffix("|") }
        val result = ArrayList<String>()
        val cur = StringBuilder()
        var code = false
        var k = 0
        while (k < t.length) {
            val c = t[k]
            when {
                c == '\\' && k + 1 < t.length && t[k + 1] == '|' -> { cur.append('|'); k++ }
                c == '`' -> { code = !code; cur.append(c) }
                c == '|' && !code -> { result += cur.toString().trim(); cur.clear() }
                else -> cur.append(c)
            }
            k++
        }
        result += cur.toString().trim()
        return result
    }

    private fun table(lines: List<String>, start: Int, ctx: Context, out: StringBuilder): Int {
        val header = cells(lines[start])
        val align = cells(lines[start + 1]).map { s ->
            when {
                s.startsWith(":") && s.endsWith(":") -> "center"
                s.endsWith(":") -> "right"
                s.startsWith(":") -> "left"
                else -> null
            }
        }
        fun style(col: Int) = align.getOrNull(col)?.let { " style=\"text-align:$it\"" }.orEmpty()
        out.append("<table><thead><tr>")
        header.forEachIndexed { c, h -> out.append("<th").append(style(c)).append('>').append(inline(h, ctx)).append("</th>") }
        out.append("</tr></thead><tbody>")
        var i = start + 2
        while (i < lines.size && lines[i].isNotBlank() && lines[i].contains('|')) {
            val row = cells(lines[i])
            out.append("<tr>")
            header.indices.forEach { c ->
                out.append("<td").append(style(c)).append('>').append(inline(row.getOrElse(c) { "" }, ctx)).append("</td>")
            }
            out.append("</tr>")
            i++
        }
        out.append("</tbody></table>")
        return i
    }

    private fun paragraph(lines: List<String>, start: Int, ctx: Context, out: StringBuilder): Int {
        var i = start
        val para = ArrayList<String>()
        while (i < lines.size && lines[i].isNotBlank()) {
            val l = lines[i]
            if (para.isNotEmpty()) {
                SETEXT.matchEntire(l)?.let { m ->
                    heading(if (m.groupValues[1].startsWith("=")) 1 else 2, para.joinToString("\n") { it.trim() }, ctx, out)
                    return i + 1
                }
                if (isBlockStart(l) || BULLET.matches(l) && marker(l)?.first?.isNotBlank() == true) break
            }
            para += l
            i++
        }
        val text = para.joinToString("\n") { it.trimStart() }
        val withBreaks = text.split('\n').mapIndexed { idx, s ->
            val last = idx == para.lastIndex
            val hard = !last && (s.endsWith("  ") || s.endsWith("\\"))
            inline(if (hard) s.trimEnd().removeSuffix("\\") else s.trimEnd(), ctx) + if (hard) "<br>\n" else if (last) "" else "\n"
        }.joinToString("")
        out.append("<p>").append(withBreaks).append("</p>")
        return i
    }

    // ---- Inline ---------------------------------------------------------------------------------------------------

    private val INLINE_HTML = Regex("^(?:<!--.*?-->|</?[A-Za-z][A-Za-z0-9-]*(?:\\s+[A-Za-z_:][\\w:.-]*(?:\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s\"'=<>`]+))?)*\\s*/?>)", RegexOption.DOT_MATCHES_ALL)
    private val AUTOLINK = Regex("^<((?:https?|ftp|mailto):[^\\s<>]+)>")
    private val BARE_URL = Regex("^https?://[^\\s<>()\\[\\]]*[^\\s<>()\\[\\].,;:!?'\"]")
    private val ENTITY = Regex("^&(?:#\\d{1,7}|#[xX][0-9a-fA-F]{1,6}|[A-Za-z][A-Za-z0-9]{1,31});")

    /** Inline-Auszeichnung von [text] als HTML. */
    internal fun inline(text: String, refs: Map<String, Pair<String, String?>> = emptyMap()): String =
        inline(text, Context().also { it.refs.putAll(refs) })

    @Suppress("CyclomaticComplexMethod", "LongMethod", "ComplexCondition")
    private fun inline(text: String, ctx: Context): String {
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            val rest = text.substring(i)
            when {
                c == '\\' && i + 1 < text.length && text[i + 1] in ESCAPABLE -> { out.append(escape(text[i + 1].toString())); i += 2 }
                c == '`' -> {
                    val ticks = rest.takeWhile { it == '`' }.length
                    val close = text.indexOf("`".repeat(ticks), i + ticks)
                    if (close < 0) {
                        out.append("`".repeat(ticks)); i += ticks
                    } else {
                        val code = text.substring(i + ticks, close).let { s -> if (s.startsWith(' ') && s.endsWith(' ') && s.isNotBlank()) s.substring(1, s.length - 1) else s }
                        out.append("<code>").append(escape(code)).append("</code>")
                        i = close + ticks
                    }
                }
                c == '!' && rest.startsWith("![") -> {
                    val link = link(text, i + 1, ctx)
                    if (link == null) { out.append('!'); i++ } else {
                        out.append("<img src=\"").append(attr(link.url)).append("\" alt=\"").append(attr(stripTags(inline(link.label, ctx)))).append('"')
                        link.title?.let { out.append(" title=\"").append(attr(it)).append('"') }
                        out.append('>')
                        i = link.end
                    }
                }
                c == '[' && rest.startsWith("[^") -> {
                    val close = text.indexOf(']', i)
                    val id = if (close > 0) text.substring(i + 2, close) else ""
                    if (id.isNotEmpty() && ctx.footnotes.containsKey(id)) {
                        val n = ctx.footnotes.keys.indexOf(id) + 1
                        out.append("<sup id=\"fnref-").append(attr(id)).append("\"><a href=\"#fn-").append(attr(id)).append("\">").append(n).append("</a></sup>")
                        i = close + 1
                    } else { out.append('['); i++ }
                }
                c == '[' -> {
                    val link = link(text, i, ctx)
                    if (link == null) { out.append('['); i++ } else {
                        out.append("<a href=\"").append(attr(link.url)).append('"')
                        link.title?.let { out.append(" title=\"").append(attr(it)).append('"') }
                        out.append('>').append(inline(link.label, ctx)).append("</a>")
                        i = link.end
                    }
                }
                c == '<' && AUTOLINK.containsMatchIn(rest) -> {
                    val m = AUTOLINK.find(rest)!!
                    val url = m.groupValues[1]
                    out.append("<a href=\"").append(attr(url)).append("\">").append(escape(url.removePrefix("mailto:"))).append("</a>")
                    i += m.value.length
                }
                c == '<' && INLINE_HTML.containsMatchIn(rest) -> {
                    val m = INLINE_HTML.find(rest)!!
                    out.append(m.value)
                    i += m.value.length
                }
                c == 'h' && (i == 0 || !text[i - 1].isLetterOrDigit()) && BARE_URL.containsMatchIn(rest) -> {
                    val url = BARE_URL.find(rest)!!.value
                    out.append("<a href=\"").append(attr(url)).append("\">").append(escape(url)).append("</a>")
                    i += url.length
                }
                c == '&' && ENTITY.containsMatchIn(rest) -> {
                    val e = ENTITY.find(rest)!!.value
                    out.append(e)
                    i += e.length
                }
                (c == '*' || c == '_' || c == '~') -> {
                    val r = emphasis(text, i, ctx)
                    if (r == null) { out.append(escape(c.toString())); i++ } else { out.append(r.first); i = r.second }
                }
                else -> { out.append(escape(c.toString())); i++ }
            }
        }
        return out.toString()
    }

    private data class Link(val label: String, val url: String, val title: String?, val end: Int)

    // `[label](url "titel")`, `[label][ref]`, `[label][]` und `[label]` (Kurzreferenz).
    private fun link(text: String, open: Int, ctx: Context): Link? {
        var depth = 0
        var close = -1
        var k = open
        while (k < text.length) {
            when (text[k]) {
                '\\' -> k++
                '[' -> depth++
                ']' -> { depth--; if (depth == 0) { close = k; break } }
            }
            k++
        }
        if (close < 0) return null
        val label = text.substring(open + 1, close)
        if (close + 1 < text.length && text[close + 1] == '(') {
            var p = close + 2
            var parens = 1
            while (p < text.length) {
                if (text[p] == '(') parens++
                if (text[p] == ')') { parens--; if (parens == 0) break }
                p++
            }
            if (p >= text.length) return null
            val inside = text.substring(close + 2, p).trim()
            val m = Regex("^<?([^\\s>]*)>?(?:\\s+[\"'(](.*)[\"')])?$", RegexOption.DOT_MATCHES_ALL).matchEntire(inside) ?: return null
            return Link(label, m.groupValues[1], m.groupValues[2].ifEmpty { null }, p + 1)
        }
        val refEnd = if (close + 1 < text.length && text[close + 1] == '[') text.indexOf(']', close + 2) else -1
        val key = if (refEnd > 0) text.substring(close + 2, refEnd).ifEmpty { label } else label
        val ref = ctx.refs[key.lowercase()] ?: return null
        return Link(label, ref.first, ref.second, if (refEnd > 0) refEnd + 1 else close + 1)
    }

    // Fett (`**`/`__`), kursiv (`*`/`_`), durchgestrichen (`~~`); `_` innerhalb von Wörtern bleibt Text.
    private fun emphasis(text: String, i: Int, ctx: Context): Pair<String, Int>? {
        val c = text[i]
        val run = text.substring(i).takeWhile { it == c }.length
        if (c == '~' && run < 2) return null
        if (c == '_' && i > 0 && text[i - 1].isLetterOrDigit()) return null
        val size = when {
            c == '~' -> 2
            run >= 3 -> 3
            else -> run
        }
        val delim = c.toString().repeat(size)
        val startContent = i + size
        if (startContent >= text.length || text[startContent].isWhitespace()) return null
        var k = startContent
        while (true) {
            val close = text.indexOf(delim, k)
            if (close < 0) return null
            val before = text[close - 1]
            val after = text.getOrNull(close + size)
            val okEnd = !before.isWhitespace() && (c != '_' || after == null || !after.isLetterOrDigit()) && after != c
            if (okEnd && close > startContent) {
                val inner = inline(text.substring(startContent, close), ctx)
                val html = when {
                    c == '~' -> "<del>$inner</del>"
                    size == 3 -> "<strong><em>$inner</em></strong>"
                    size == 2 -> "<strong>$inner</strong>"
                    else -> "<em>$inner</em>"
                }
                return html to close + size
            }
            k = close + 1
        }
    }

    private fun stripTags(html: String): String = html.replace(Regex("<[^>]*>"), "")

    /** HTML-Text maskieren. */
    fun escape(s: String): String = buildString(s.length) {
        s.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                else -> append(ch)
            }
        }
    }

    private fun attr(s: String): String = escape(s).replace("'", "&#39;")

    private const val CODE_INDENT = 4
    private const val MIN_FENCE = 3
    private const val MAX_MARKER_SPACE = 4
    private const val PARA_OPEN = 3
    private const val PARA_CLOSE = 4
    private const val ESCAPABLE = "\\`*_{}[]()#+-.!|~<>\"'&"
}
