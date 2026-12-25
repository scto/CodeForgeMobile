// Modul: :libs:lsp-client
package com.codeforge.libs.lsp_client

import java.util.concurrent.ConcurrentHashMap

/**
 * Bereitet Server-Meldungen für die Meldungsleiste auf: Stacktraces werden auf die erste Zeile und die eigentliche
 * Ursache gekürzt, gleiche Meldungen eines Servers erscheinen höchstens einmal je [REPEAT_WINDOW_MS], und bekanntes
 * Rauschen ohne Folgen wird verworfen (kotlin-language-server: „URI is excluded“ während der Indizierung, Analyse von
 * Gradle-Skripten, die er trotz `scripts.enabled = false` beim Start einliest).
 */
internal class LspLogFilter(private val clock: () -> Long = System::currentTimeMillis) {
    private val lastSeen = ConcurrentHashMap<String, Long>()

    /** Anzuzeigende Zeilen für [text] von [server]; leer = nichts anzeigen. */
    fun lines(server: String, text: String): List<String> {
        if (NOISE.any { it.containsMatchIn(text) }) return emptyList()
        val summary = summarize(text)
        val key = "$server|${summary.joinToString("\n")}"
        val now = clock()
        val before = lastSeen.put(key, now)
        if (before != null && now - before < REPEAT_WINDOW_MS) return emptyList()
        if (lastSeen.size > MAX_KEYS) lastSeen.clear()
        return summary
    }

    companion object {
        private const val REPEAT_WINDOW_MS = 60_000L
        private const val MAX_KEYS = 500
        private val NOISE = listOf(
            Regex("""URI is excluded, therefore cannot be recovered"""),
            Regex("""Failed to analyze declaration \w*_gradle"""),
            Regex("""File being compiled: .*\.gradle\.kts"""),
        )

        /** Erste Zeile und tiefste „Caused by“-Zeile; Stackframes entfallen. */
        fun summarize(text: String): List<String> {
            val lines = text.lineSequence().map { it.trimEnd() }.filter { it.isNotBlank() }.toList()
            if (lines.none { isFrame(it) }) return lines
            val head = lines.first()
            val cause = lines.lastOrNull { it.trimStart().startsWith("Caused by:") }?.trim()
            return listOfNotNull(head, cause?.takeIf { it != head })
        }

        private fun isFrame(line: String): Boolean {
            val t = line.trimStart()
            return t.startsWith("at ") || (t.startsWith("...") && t.endsWith("more"))
        }
    }
}
