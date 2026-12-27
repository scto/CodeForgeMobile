package com.codeforge.plugin.markdowntools

/** Eine Überschrift (Ebene 1–6) mit Zeile. */
data class Heading(val level: Int, val text: String, val line: Int)

/** Reine Markdown-Umformungen (ohne Editor). */
object MdTools {
    /** Anfang des Inhaltsverzeichnisses. */
    const val TOC_START = "<!-- toc -->"

    /** Ende des Inhaltsverzeichnisses. */
    const val TOC_END = "<!-- tocstop -->"

    private val ATX = Regex("""^ {0,3}(#{1,6})\s+(.*?)\s*#*\s*$""")
    private val FENCE = Regex("""^ {0,3}(```|~~~)""")
    private val ORDERED = Regex("""^(\s*)(\d+)([.)])(\s+.*)$""")
    private val TASK = Regex("""^(\s*[-*+]\s+)\[([ xX])\]\s?(.*)$""")
    private val BULLET = Regex("""^(\s*[-*+]\s+)(.*)$""")
    private val ALIGN_CELL = Regex("""^\s*:?-{1,}:?\s*$""")
    private val LINK = Regex("""\[([^\]]*)\]\([^)]*\)""")

    /** Überschriften außerhalb von Codeblöcken. */
    fun headings(text: String): List<Heading> {
        var inFence = false
        return text.lines().mapIndexedNotNull { i, line ->
            if (FENCE.containsMatchIn(line)) inFence = !inFence
            if (inFence) null else ATX.find(line)?.let { Heading(it.groupValues[1].length, it.groupValues[2], i) }
        }
    }

    /** GitHub-Anker einer Überschrift (ohne Doppel-Zähler). */
    fun slug(heading: String): String =
        LINK.replace(heading) { it.groupValues[1] }.lowercase()
            .replace(Regex("""[`*_~]"""), "")
            .filter { it.isLetterOrDigit() || it == ' ' || it == '-' }
            .replace(' ', '-')

    /** Inhaltsverzeichnis für Ebenen [min]..[max] als Markdown-Liste. */
    fun toc(text: String, min: Int = 2, max: Int = 3): String {
        val seen = HashMap<String, Int>()
        return headings(text).filter { it.level in min..max }.joinToString("\n") { h ->
            val base = slug(h.text)
            val n = seen.merge(base, 1, Int::plus)!! - 1
            val anchor = if (n == 0) base else "$base-$n"
            "  ".repeat(h.level - min) + "- [${LINK.replace(h.text) { it.groupValues[1] }}](#$anchor)"
        }
    }

    /** Text mit aktualisiertem Inhaltsverzeichnis zwischen den Markierungen, sonst `null`. */
    fun updateToc(text: String, min: Int = 2, max: Int = 3): String? {
        val a = text.indexOf(TOC_START)
        val b = text.indexOf(TOC_END, startIndex = a + 1)
        if (a < 0 || b < 0) return null
        val body = toc(text.removeRange(a, b + TOC_END.length), min, max)
        return text.substring(0, a) + TOC_START + "\n" + body + "\n" + TOC_END + text.substring(b + TOC_END.length)
    }

    /** Neues Inhaltsverzeichnis mit Markierungen (zum Einfügen). */
    fun tocBlock(text: String, min: Int = 2, max: Int = 3): String = "$TOC_START\n${toc(text, min, max)}\n$TOC_END\n"

    /** Ebenen aus „2-3“ oder „2“. */
    fun levels(spec: String): IntRange {
        val parts = spec.split('-').mapNotNull { it.trim().toIntOrNull()?.coerceIn(1, MAX_LEVEL) }
        return when (parts.size) {
            0 -> 2..3
            1 -> parts[0]..parts[0]
            else -> minOf(parts[0], parts[1])..maxOf(parts[0], parts[1])
        }
    }

    /** Richtet eine Tabelle (Zeilen mit `|`) spaltenweise aus. */
    fun formatTable(lines: List<String>): List<String> {
        val rows = lines.map(::cells)
        val cols = rows.maxOf { it.size }
        val alignRow = rows.getOrNull(1)?.takeIf { r -> r.isNotEmpty() && r.all { ALIGN_CELL.matches(it) } }
        val widths = IntArray(cols) { c ->
            maxOf(MIN_WIDTH, rows.filter { it !== alignRow }.maxOf { it.getOrElse(c) { "" }.length })
        }
        return rows.map { r ->
            if (r === alignRow) {
                "| " + (0 until cols).joinToString(" | ") { c -> alignCell(r.getOrElse(c) { "-" }, widths[c]) } + " |"
            } else {
                "| " + (0 until cols).joinToString(" | ") { c -> r.getOrElse(c) { "" }.padEnd(widths[c]) } + " |"
            }
        }
    }

    /** Alle Tabellen außerhalb von Codeblöcken ausgerichtet. */
    fun formatAllTables(text: String): String {
        val lines = text.lines()
        val out = ArrayList<String>(lines.size)
        var inFence = false
        var i = 0
        while (i < lines.size) {
            if (FENCE.containsMatchIn(lines[i])) inFence = !inFence
            val isRow = !inFence && lines[i].trimStart().startsWith("|")
            if (!isRow) {
                out += lines[i++]
                continue
            }
            var j = i
            while (j < lines.size && lines[j].trimStart().startsWith("|")) j++
            out += if (j - i >= 2) formatTable(lines.subList(i, j)) else lines.subList(i, j)
            i = j
        }
        return out.joinToString("\n")
    }

    /** Geordnete Listen fortlaufend nummeriert (je Einrückung ab der ersten Zahl des Blocks). */
    fun renumber(text: String): String {
        val counters = HashMap<Int, Int>()
        var inFence = false
        return text.lines().joinToString("\n") { line ->
            if (FENCE.containsMatchIn(line)) inFence = !inFence
            val m = if (inFence) null else ORDERED.find(line)
            when {
                m != null -> {
                    val indent = m.groupValues[1].length
                    counters.keys.filter { it > indent }.forEach(counters::remove)
                    val n = counters[indent]?.plus(1) ?: m.groupValues[2].toInt()
                    counters[indent] = n
                    m.groupValues[1] + n + m.groupValues[3] + m.groupValues[4]
                }
                line.isBlank() -> line
                else -> {
                    if (!line.startsWith(" ") && !line.startsWith("\t")) counters.clear()
                    line
                }
            }
        }
    }

    /** Aufgabe umschalten: `- [ ]` ↔ `- [x]`, Listenpunkt → Aufgabe, sonst neue Aufgabe. */
    fun toggleTask(line: String): String {
        TASK.find(line)?.let { m ->
            val done = m.groupValues[2].isBlank()
            return m.groupValues[1] + (if (done) "[x] " else "[ ] ") + m.groupValues[3]
        }
        BULLET.find(line)?.let { return it.groupValues[1] + "[ ] " + it.groupValues[2] }
        val indent = line.takeWhile { it == ' ' }
        return "$indent- [ ] ${line.trimStart()}"
    }

    private fun cells(line: String): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var i = 0
        val t = line.trim().removePrefix("|")
        while (i < t.length) {
            val c = t[i]
            when {
                c == '\\' && i + 1 < t.length -> { sb.append(c).append(t[i + 1]); i++ }
                c == '|' -> { out += sb.toString().trim(); sb.clear() }
                else -> sb.append(c)
            }
            i++
        }
        if (sb.isNotBlank()) out += sb.toString().trim()
        return out
    }

    private fun alignCell(cell: String, width: Int): String {
        val left = cell.trim().startsWith(":")
        val right = cell.trim().endsWith(":")
        val dashes = width - (if (left) 1 else 0) - (if (right) 1 else 0)
        return (if (left) ":" else "") + "-".repeat(dashes) + (if (right) ":" else "")
    }

    private const val MIN_WIDTH = 3
    private const val MAX_LEVEL = 6
}
