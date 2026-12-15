// Plugin: Error Lens
package com.codeforge.plugin.errorlens

import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.PluginDiagnostic

/** Einstellungen von Error Lens. [minSeverity] 1 = nur Fehler … 4 = auch Hinweise. */
data class ErrorLensSettings(
    val minSeverity: Int = WARNING,
    val showSource: Boolean = true,
    val showCount: Boolean = true,
    val maxLength: Int = DEFAULT_MAX_LENGTH
) {
    companion object {
        const val ERROR = 1
        const val WARNING = 2
        const val INFO = 3
        const val HINT = 4
        const val DEFAULT_MAX_LENGTH = 100

        /** Wert der Einstellung `minSeverity` → Schweregrad. */
        fun severityOf(value: String): Int = when (value) {
            "error" -> ERROR
            "info" -> INFO
            "hint" -> HINT
            else -> WARNING
        }
    }
}

/** Reine Logik: aus Diagnosen je Zeile einen Hinweis (der schwerste zuerst, Rest gezählt). */
object ErrorLens {

    /** Hinweise für [text] aus [diagnostics] (Schweregrad wie LSP: 1 Fehler … 4 Hinweis). */
    fun annotations(text: String, diagnostics: List<PluginDiagnostic>, settings: ErrorLensSettings): List<LineAnnotation> {
        val starts = lineStarts(text)
        return diagnostics
            .filter { it.severity in 1..settings.minSeverity && it.message.isNotBlank() }
            .groupBy { lineOf(starts, it.startOffset) }
            .toSortedMap()
            .map { (line, items) ->
                val sorted = items.sortedWith(compareBy<PluginDiagnostic> { it.severity }.thenBy { it.startOffset })
                LineAnnotation(line, label(sorted.first(), sorted.size - 1, settings), kindOf(sorted.first().severity))
            }
    }

    private fun label(d: PluginDiagnostic, more: Int, settings: ErrorLensSettings): String {
        val message = d.message.lineSequence().first().trim()
        val body = if (message.length > settings.maxLength) message.take(settings.maxLength - 1) + "…" else message
        val source = d.source?.takeIf { settings.showSource && it.isNotBlank() }?.let { "$it: " }.orEmpty()
        val count = if (settings.showCount && more > 0) "  (+$more)" else ""
        return source + body + count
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
