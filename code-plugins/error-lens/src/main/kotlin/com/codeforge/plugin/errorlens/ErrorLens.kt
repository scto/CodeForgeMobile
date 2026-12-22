// Plugin: Error Lens
package com.codeforge.plugin.errorlens

import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.PluginDiagnostic
import com.codeforge.libs.plugin_api.TextDecoration

/**
 * Einstellungen von Error Lens (Namen wie in usernamehw.errorlens). [minSeverity] 1 = nur Fehler … 4 = auch Hinweise.
 *
 * @property followCursor `all` = alle Zeilen, `activeLine` = nur die Cursorzeile, `closestProblem` = nur das Problem
 *   am nächsten zum Cursor
 * @property messageTemplate Platzhalter `$message`, `$source`, `$code`, `$severity`, `$count`
 * @property excludeMessages Muster (regulärer Ausdruck, Groß-/Kleinschreibung egal) für auszublendende Meldungen
 * @property excludeSources Quellen, deren Meldungen ausgeblendet werden (z. B. `typos`)
 * @property background `none`, `line` (ganze Zeile hinterlegen) oder `range` (nur den betroffenen Bereich)
 */
data class ErrorLensSettings(
    val minSeverity: Int = WARNING,
    val showSource: Boolean = true,
    val showCount: Boolean = true,
    val maxLength: Int = DEFAULT_MAX_LENGTH,
    val followCursor: String = FOLLOW_ALL,
    val messageTemplate: String = "",
    val excludeMessages: List<Regex> = emptyList(),
    val excludeSources: Set<String> = emptySet(),
    val background: String = BACKGROUND_LINE,
) {
    companion object {
        const val ERROR = 1
        const val WARNING = 2
        const val INFO = 3
        const val HINT = 4
        const val DEFAULT_MAX_LENGTH = 100
        const val FOLLOW_ALL = "all"
        const val FOLLOW_ACTIVE_LINE = "activeLine"
        const val FOLLOW_CLOSEST = "closestProblem"
        const val BACKGROUND_NONE = "none"
        const val BACKGROUND_LINE = "line"
        const val BACKGROUND_RANGE = "range"

        /** Wert der Einstellung `minSeverity` → Schweregrad. */
        fun severityOf(value: String): Int = when (value) {
            "error" -> ERROR
            "info" -> INFO
            "hint" -> HINT
            else -> WARNING
        }

        /** Durch Zeilenumbruch oder `;` getrennte Muster; ungültige werden übergangen. */
        fun patternsOf(value: String): List<Regex> = value.split('\n', ';').map { it.trim() }.filter { it.isNotEmpty() }
            .mapNotNull { runCatching { Regex(it, RegexOption.IGNORE_CASE) }.getOrNull() }

        /** Durch Komma getrennte Quellen, klein geschrieben. */
        fun sourcesOf(value: String): Set<String> =
            value.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
    }
}

/** Reine Logik: aus Diagnosen je Zeile einen Hinweis (der schwerste zuerst, Rest gezählt) und Hinterlegungen. */
object ErrorLens {
    private const val ERROR_BG = 0x33E53935
    private const val WARNING_BG = 0x2EFFB300
    private const val INFO_BG = 0x262196F3
    private const val HINT_BG = 0x1F9E9E9E

    /** Hinweise für [text] aus [diagnostics] (Schweregrad wie LSP: 1 Fehler … 4 Hinweis), [cursor] = Cursor-Offset. */
    fun annotations(
        text: String,
        diagnostics: List<PluginDiagnostic>,
        settings: ErrorLensSettings,
        cursor: Int = 0,
    ): List<LineAnnotation> {
        val starts = lineStarts(text)
        return visible(text, diagnostics, settings, cursor)
            .groupBy { lineOf(starts, it.startOffset) }
            .toSortedMap()
            .map { (line, items) ->
                val sorted = items.sortedWith(compareBy<PluginDiagnostic> { it.severity }.thenBy { it.startOffset })
                LineAnnotation(line, label(sorted.first(), sorted.size - 1, settings), kindOf(sorted.first().severity))
            }
    }

    /** Hinterlegung der Problemzeilen bzw. -bereiche in der Farbe des schwersten Problems. */
    fun decorations(
        text: String,
        diagnostics: List<PluginDiagnostic>,
        settings: ErrorLensSettings,
        cursor: Int = 0,
    ): List<TextDecoration> {
        if (settings.background == ErrorLensSettings.BACKGROUND_NONE || text.isEmpty()) return emptyList()
        val items = visible(text, diagnostics, settings, cursor)
        if (settings.background == ErrorLensSettings.BACKGROUND_RANGE) {
            return items.map { d ->
                val start = d.startOffset.coerceIn(0, text.length)
                TextDecoration(start, d.endOffset.coerceIn(start, text.length).coerceAtLeast(minOf(start + 1, text.length)), colorOf(d.severity))
            }
        }
        val starts = lineStarts(text)
        return items.groupBy { lineOf(starts, it.startOffset) }.map { (line, list) ->
            val start = starts[line]
            val end = if (line + 1 < starts.size) starts[line + 1] - 1 else text.length
            TextDecoration(start, end.coerceAtLeast(start), colorOf(list.minOf { it.severity }))
        }
    }

    // Gefilterte Meldungen; bei followCursor nur die der Cursorzeile bzw. die nächste.
    private fun visible(text: String, diagnostics: List<PluginDiagnostic>, s: ErrorLensSettings, cursor: Int): List<PluginDiagnostic> {
        val shown = diagnostics.filter { d ->
            d.severity in 1..s.minSeverity && d.message.isNotBlank() &&
                d.source?.lowercase() !in s.excludeSources &&
                s.excludeMessages.none { it.containsMatchIn(d.message) }
        }
        return when (s.followCursor) {
            ErrorLensSettings.FOLLOW_ACTIVE_LINE -> {
                val starts = lineStarts(text)
                val line = lineOf(starts, cursor)
                shown.filter { lineOf(starts, it.startOffset) == line }
            }
            ErrorLensSettings.FOLLOW_CLOSEST -> listOfNotNull(shown.minByOrNull { distance(it, cursor) })
            else -> shown
        }
    }

    private fun distance(d: PluginDiagnostic, cursor: Int): Int = when {
        cursor < d.startOffset -> d.startOffset - cursor
        cursor > d.endOffset -> cursor - d.endOffset
        else -> 0
    }

    private fun label(d: PluginDiagnostic, more: Int, settings: ErrorLensSettings): String {
        val message = d.message.lineSequence().first().trim()
        val body = if (message.length > settings.maxLength) message.take(settings.maxLength - 1) + "…" else message
        if (settings.messageTemplate.isNotBlank()) return template(settings.messageTemplate, d, body, more)
        val source = d.source?.takeIf { settings.showSource && it.isNotBlank() }?.let { "$it: " }.orEmpty()
        val count = if (settings.showCount && more > 0) "  (+$more)" else ""
        return source + body + count
    }

    private fun template(template: String, d: PluginDiagnostic, message: String, more: Int): String = template
        .replace("\$message", message)
        .replace("\$source", d.source.orEmpty())
        .replace("\$code", d.code.orEmpty())
        .replace("\$severity", severityName(d.severity))
        .replace("\$count", if (more > 0) "+$more" else "")
        .trim()

    private fun severityName(severity: Int): String = when (severity) {
        ErrorLensSettings.ERROR -> "Fehler"
        ErrorLensSettings.WARNING -> "Warnung"
        ErrorLensSettings.INFO -> "Info"
        else -> "Hinweis"
    }

    private fun colorOf(severity: Int): Int = when (severity) {
        ErrorLensSettings.ERROR -> ERROR_BG
        ErrorLensSettings.WARNING -> WARNING_BG
        ErrorLensSettings.INFO -> INFO_BG
        else -> HINT_BG
    }

    private fun kindOf(severity: Int): Int = when (severity) {
        ErrorLensSettings.ERROR -> LineAnnotation.KIND_ERROR
        ErrorLensSettings.WARNING -> LineAnnotation.KIND_WARNING
        ErrorLensSettings.INFO -> LineAnnotation.KIND_INFO
        else -> LineAnnotation.KIND_HINT
    }

    // Offsets der Zeilenanfänge.
    internal fun lineStarts(text: String): IntArray {
        val starts = ArrayList<Int>()
        starts += 0
        text.forEachIndexed { i, c -> if (c == '\n') starts += i + 1 }
        return starts.toIntArray()
    }

    // Zeile eines Offsets (binäre Suche über die Zeilenanfänge).
    internal fun lineOf(starts: IntArray, offset: Int): Int {
        val i = starts.binarySearch(offset.coerceAtLeast(0))
        return if (i >= 0) i else -i - 2
    }
}
