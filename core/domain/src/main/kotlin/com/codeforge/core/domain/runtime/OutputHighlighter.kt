// Modul: :core:domain
package com.codeforge.core.domain.runtime

/** Farbrolle eines Ausgabe-Abschnitts; die UI ordnet jeder Rolle eine Theme-Farbe zu. */
enum class OutputTone { ERROR, WARNING, SUCCESS, HEADER, TASK, COMMAND, STEP, MUTED, LINK, ACCENT, NORMAL }

/** Abschnitt [start] bis [end] (exklusiv) einer Zeile in der Rolle [tone], optional fett. */
data class ToneSpan(val start: Int, val end: Int, val tone: OutputTone, val bold: Boolean = false)

/** Zeile ohne ANSI-Steuerzeichen ([text]) mit Grundfarbe ([base]) und hervorgehobenen Abschnitten ([spans]). */
data class HighlightedLine(val text: String, val base: OutputTone, val spans: List<ToneSpan>, val bold: Boolean = false)

/**
 * Färbt Ausgabezeilen (Gradle, Compiler, Paketverwaltung, Tests, Werkzeuge) einheitlich für alle Ausgabe-Reiter:
 * Grundfarbe nach Inhalt der Zeile, darüber Abschnitte (Gradle-Task-Pfad, Task-Ergebnis, Prozent, Dauer, URL) und die
 * Farben aus ANSI-Escape-Sequenzen (npm, cargo, pytest …), die dabei aus dem Text entfernt werden.
 */
object OutputHighlighter {
    private val ERROR_LINE = Regex(
        """^(e:|error:|ERROR\b|FATAL\b|FAILURE:|BUILD FAILED|\* What went wrong|Execution failed|Caused by:|""" +
            """\S*(Exception|Error)(:|\s|$)|npm ERR!|E: |✗|✘|FAILED\b|Fehler\b|Nicht installiert)|""" +
            """\berror(\[E\d+])?:|: error:""",
        RegexOption.IGNORE_CASE
    )
    private val WARNING_LINE = Regex(
        """^(w:|warning:|WARN\b|W: |⚠|npm WARN|Warnung\b)|\bwarning:|\bdeprecated\b""",
        RegexOption.IGNORE_CASE
    )
    private val SUCCESS_LINE = Regex(
        """^(BUILD SUCCESSFUL|✓|✔|PASSED\b|OK\b|Done\b|Fertig\b|Erfolg|Installed\b|Successfully\b|added \d+ packages?)""" +
            """|\btests? passed\b""",
        RegexOption.IGNORE_CASE
    )
    private val HEADER_PREFIXES = listOf("> Configure project", "* Try:", "* Where:", "* Exception is:", "▶", "==>", "=== ", "### ")
    private val COMMAND_PREFIXES = listOf("$ ", "> ", "+ ", "# ")
    private val STEP_PREFIXES = listOf(
        "Setting up", "Unpacking", "Preparing", "Selecting", "Installing", "Extracting", "Entpacke", "Installiere",
        "Compiling", "Building", "Linking", "Running", "Starting", "Resolving", "Downloading", "Collecting"
    )
    private val MUTED_PREFIXES = listOf(
        "Get:", "Hit:", "Ign:", "Fetched", "Reading", "Download", "Lade", "Picked up", "Starting a Gradle Daemon",
        "To honour the JVM settings", "Configuration cache", "Daemon will be stopped", "Using cached", "Requirement already",
        "<-------------", "Calculating task graph"
    )
    // Detailzeilen von Gradle (`--info`/`--debug`), die sonst als normaler Text die Ausgabe dominieren.
    private val GRADLE_DETAIL_PREFIXES = listOf(
        "Stored cache entry", "Loaded cache entry", "Caching disabled for", "Not worth caching", "Caching not enabled",
        "No history is available", "Resolve mutations for", "Skipping task", "Up-to-date check for", "Build cache key for",
        "All input files are considered", "The input changes require", "Custom actions are attached", "Transforming ",
        "Watching the file system", "Watching ", "Tasks to be executed", "Tasks that were excluded", "Invalidating ",
        "Creating new cache", "Evaluating ", "Resource missing", "Cached resource", "Deleting stale output",
        "Starting process", "Successfully started process", "Command: ", "Build operation", "Finished executing",
        "Snapshotting ", "Output file ", "Input property", "Value of input property", "Class path of task",
        "Implementation of input property", "Reason:", "file or directory", "Received ", "Virtual file system",
        "Kotlin source files", "Compiling with", "Using Kotlin", "Options for KOTLIN", "Kotlin compiler",
    )
    private val GRADLE_DETAIL = Regex(
        """^Task '[^']+' is (not )?up-to-date\b|\(Thread\[#?\d+[^)]*\]\) (started|completed)\.?$|^Resolve mutations\b"""
    )
    private val TASK = Regex("""> Task (\S+)(?:\s+(UP-TO-DATE|FROM-CACHE|NO-SOURCE|SKIPPED|FAILED))?""")
    private val URL = Regex("""https?://[^\s)>\]"']+""")
    private val PERCENT = Regex("""\b\d{1,3}(?:[.,]\d)? ?%""")
    private val DURATION = Regex("""\b(?:in )?\d+(?:h \d+m)?(?:m \d+s|\.\d+s|s|ms)\b""")
    private val LOG_PREFIX = Regex("""^\s*(e|w|i|E|W|I|D|ERROR|FATAL|WARN|WARNING|INFO):""")
    private val ESCAPE = Regex("""\u001B\[[0-9;?]*[ -/]*[@-~]|\u001B][^\u0007\u001B]*(?:\u0007|\u001B\\)|\u001B[@-Z\\-_]""")
    private val SGR_TONES = mapOf(
        31 to OutputTone.ERROR, 91 to OutputTone.ERROR,
        32 to OutputTone.SUCCESS, 92 to OutputTone.SUCCESS,
        33 to OutputTone.WARNING, 93 to OutputTone.WARNING,
        34 to OutputTone.STEP, 94 to OutputTone.STEP, 36 to OutputTone.STEP, 96 to OutputTone.STEP,
        35 to OutputTone.HEADER, 95 to OutputTone.HEADER,
        30 to OutputTone.MUTED, 90 to OutputTone.MUTED, 37 to OutputTone.NORMAL, 97 to OutputTone.NORMAL,
    )

    /**
     * Hebt [raw] hervor; [level] (falls bekannt) hat bei Fehler/Warnung/Erfolg/Kopf Vorrang vor der Erkennung.
     * [dimDetails] dämpft Gradle-Detailzeilen (siehe [isGradleDetail]).
     */
    fun highlight(raw: String, level: OutputLevel = OutputLevel.INFO, dimDetails: Boolean = true): HighlightedLine {
        val (text, ansi) = parseAnsi(raw)
        val trimmed = text.trimStart()
        val base = when (level) {
            OutputLevel.ERROR -> OutputTone.ERROR
            OutputLevel.WARNING -> OutputTone.WARNING
            OutputLevel.SUCCESS -> OutputTone.SUCCESS
            OutputLevel.HEADER -> OutputTone.HEADER
            OutputLevel.INFO -> lineTone(trimmed).let { tone ->
                if (dimDetails && tone == OutputTone.NORMAL && isGradleDetail(trimmed)) OutputTone.MUTED else tone
            }
        }
        val spans = ArrayList<ToneSpan>()
        if (base == OutputTone.TASK) taskSpans(text, spans)
        tokenSpans(text, spans)
        spans += ansi
        val bold = base == OutputTone.TASK || base == OutputTone.HEADER || trimmed.startsWith("BUILD ")
        return HighlightedLine(text, base, spans.sortedBy { it.start }, bold)
    }

    /** Ob [line] eine Detailzeile von Gradle (`--info`/`--debug`) ist, z. B. „Stored cache entry …“. */
    fun isGradleDetail(line: String): Boolean {
        val t = line.trimStart()
        return GRADLE_DETAIL_PREFIXES.any { t.startsWith(it) } || GRADLE_DETAIL.containsMatchIn(t)
    }

    /** Grundfarbe einer Zeile (ohne ANSI) nach typischen Präfixen und Schlüsselwörtern. */
    fun lineTone(line: String): OutputTone {
        val t = line.trimStart()
        return when {
            t.startsWith("> Task ") -> OutputTone.TASK
            ERROR_LINE.containsMatchIn(t) -> OutputTone.ERROR
            WARNING_LINE.containsMatchIn(t) -> OutputTone.WARNING
            SUCCESS_LINE.containsMatchIn(t) -> OutputTone.SUCCESS
            HEADER_PREFIXES.any { t.startsWith(it) } -> OutputTone.HEADER
            COMMAND_PREFIXES.any { t.startsWith(it) } -> OutputTone.COMMAND
            STEP_PREFIXES.any { t.startsWith(it) } -> OutputTone.STEP
            MUTED_PREFIXES.any { t.startsWith(it) } || t.startsWith("at ") || t.startsWith("...") -> OutputTone.MUTED
            else -> OutputTone.NORMAL
        }
    }

    /** Entfernt ANSI-Escape-Sequenzen und liefert die SGR-Farben (30–37, 90–97, fett) als Abschnitte. */
    fun parseAnsi(raw: String): Pair<String, List<ToneSpan>> {
        if ('\u001B' !in raw) return raw to emptyList()
        val state = AnsiState()
        var i = 0
        while (i < raw.length) {
            val m = ESCAPE.matchAt(raw, i)
            if (m == null) {
                state.out.append(raw[i])
                i++
            } else {
                if (m.value.startsWith("\u001B[") && m.value.endsWith("m")) state.apply(m.value.substring(2, m.value.length - 1))
                i = m.range.last + 1
            }
        }
        state.close()
        return state.out.toString() to state.spans
    }

    // Laufender SGR-Zustand beim Entfernen der Escape-Sequenzen.
    private class AnsiState {
        val out = StringBuilder()
        val spans = ArrayList<ToneSpan>()
        private var tone: OutputTone? = null
        private var bold = false
        private var start = 0

        fun apply(params: String) {
            close()
            val codes = params.split(';').mapNotNull { it.toIntOrNull() }.ifEmpty { listOf(0) }
            codes.forEach(::code)
        }

        fun close() {
            if ((tone != null || bold) && out.length > start) spans += ToneSpan(start, out.length, tone ?: OutputTone.NORMAL, bold)
            start = out.length
        }

        private fun code(c: Int) {
            when (c) {
                0 -> {
                    tone = null
                    bold = false
                }
                1 -> {
                    bold = true
                }
                22 -> {
                    bold = false
                }
                39 -> {
                    tone = null
                }
                else -> {
                    SGR_TONES[c]?.let { tone = it }
                }
            }
        }
    }

    // `> Task :app:compileDebugKotlin UP-TO-DATE`: Pfad fett, Ergebnis gedämpft bzw. rot.
    private fun taskSpans(text: String, spans: MutableList<ToneSpan>) {
        TASK.find(text)?.let { m ->
            val path = m.groups[1]!!
            spans += ToneSpan(path.range.first, path.range.last + 1, OutputTone.TASK, bold = true)
            m.groups[2]?.let { outcome ->
                val tone = if (outcome.value == "FAILED") OutputTone.ERROR else OutputTone.MUTED
                spans += ToneSpan(outcome.range.first, outcome.range.last + 1, tone, bold = tone == OutputTone.ERROR)
            }
        }
    }

    private fun tokenSpans(text: String, spans: MutableList<ToneSpan>) {
        URL.findAll(text).forEach { spans += ToneSpan(it.range.first, it.range.last + 1, OutputTone.LINK) }
        PERCENT.findAll(text).forEach { spans += ToneSpan(it.range.first, it.range.last + 1, OutputTone.ACCENT, bold = true) }
        DURATION.findAll(text).forEach { spans += ToneSpan(it.range.first, it.range.last + 1, OutputTone.ACCENT) }
        LOG_PREFIX.find(text)?.let { m ->
            val tone = when (m.groupValues[1]) {
                "e", "E", "ERROR", "FATAL" -> OutputTone.ERROR
                "w", "W", "WARN", "WARNING" -> OutputTone.WARNING
                else -> OutputTone.STEP
            }
            spans += ToneSpan(m.range.first, m.range.last + 1, tone, bold = true)
        }
    }
}
