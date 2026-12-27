package com.codeforge.plugin.regextester

/** Optionen des Ausdrucks. */
enum class Flag(val label: String) { IGNORE_CASE("Aa"), MULTILINE("^$ je Zeile"), DOT_ALL("Punkt = alles"), COMMENTS("Kommentare") }

/** Eine Gruppe eines Treffers ([index] 0 = ganzer Treffer). */
data class Group(val index: Int, val name: String?, val value: String?, val start: Int, val end: Int)

/** Ein Treffer mit seinen Gruppen. */
data class Hit(val start: Int, val end: Int, val groups: List<Group>)

/** Ergebnis einer Auswertung. */
data class Evaluation(
    val hits: List<Hit> = emptyList(),
    val replaced: String? = null,
    val error: String? = null,
    val truncated: Boolean = false
)

/** Auswertung eines regulären Ausdrucks (java.util.regex, wie Kotlin `Regex`). */
object RegexEval {
    /** Höchstens so viele Treffer. */
    const val MAX_HITS = 1_000

    /** Zeitlimit gegen katastrophales Backtracking. */
    const val TIMEOUT_MS = 1_500L

    private val NAMED = Regex("""\(\?<([A-Za-z][A-Za-z0-9]*)>""")

    /** Wertet [pattern] auf [text] aus; mit [replacement] auch die Ersetzung. */
    fun evaluate(pattern: String, flags: Set<Flag>, text: String, replacement: String? = null, timeoutMs: Long = TIMEOUT_MS): Evaluation {
        if (pattern.isEmpty()) return Evaluation()
        val compiled = runCatching { java.util.regex.Pattern.compile(pattern, javaFlags(flags)) }
            .getOrElse { return Evaluation(error = it.message?.lineSequence()?.firstOrNull() ?: "Ungültiger Ausdruck") }
        val input = Deadline(text, System.currentTimeMillis() + timeoutMs)
        return runCatching {
            val names = groupNames(pattern)
            val m = compiled.matcher(input)
            val hits = ArrayList<Hit>()
            while (hits.size < MAX_HITS && m.find()) {
                hits += Hit(m.start(), m.end(), (0..m.groupCount()).map { g -> Group(g, names[g], m.group(g), m.start(g), m.end(g)) })
                if (m.end() == m.start() && m.end() >= text.length) break
            }
            val replaced = replacement?.let { r -> compiled.matcher(input).replaceAll(r) }
            Evaluation(hits, replaced, truncated = hits.size >= MAX_HITS)
        }.getOrElse { e ->
            Evaluation(error = if (e is TimeoutException) "Abgebrochen nach ${timeoutMs} ms (zu viel Backtracking?)" else e.message ?: e.javaClass.simpleName)
        }
    }

    /** Gruppennummer → Name, aus `(?<name>…)` im Ausdruck. */
    fun groupNames(pattern: String): Map<Int, String> {
        val out = HashMap<Int, String>()
        var index = 0
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            when {
                c == '\\' -> i++
                c == '[' -> i = skipClass(pattern, i)
                c == '(' && pattern.getOrNull(i + 1) != '?' -> index++
                c == '(' -> NAMED.matchAt(pattern, i)?.let { out[++index] = it.groupValues[1] }
            }
            i++
        }
        return out
    }

    /** Java-Konstanten für [flags]. */
    fun javaFlags(flags: Set<Flag>): Int = flags.fold(0) { acc, f ->
        acc or when (f) {
            Flag.IGNORE_CASE -> java.util.regex.Pattern.CASE_INSENSITIVE or java.util.regex.Pattern.UNICODE_CASE
            Flag.MULTILINE -> java.util.regex.Pattern.MULTILINE
            Flag.DOT_ALL -> java.util.regex.Pattern.DOTALL
            Flag.COMMENTS -> java.util.regex.Pattern.COMMENTS
        }
    }

    private fun skipClass(p: String, start: Int): Int {
        var i = start + 1
        while (i < p.length && p[i] != ']') { if (p[i] == '\\') i++; i++ }
        return i
    }

    private class TimeoutException : RuntimeException()

    // CharSequence, die beim Lesen die Frist prüft – java.util.regex hat kein eigenes Zeitlimit.
    private class Deadline(private val s: CharSequence, private val until: Long) : CharSequence {
        private var reads = 0
        override val length: Int get() = s.length

        override fun get(index: Int): Char {
            if (++reads and CHECK_MASK == 0 && System.currentTimeMillis() > until) throw TimeoutException()
            return s[index]
        }

        override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = Deadline(s.subSequence(startIndex, endIndex), until)
        override fun toString(): String = s.toString()
    }

    private const val CHECK_MASK = 0x3FF
}
