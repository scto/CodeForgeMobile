// Plugin: Lokale Historie – Zeit- und Größenangaben (reine Funktionen, getestet in HistoryTest).
package com.codeforge.plugin.localhistory

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object HistoryFormat {
    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR
    private const val KB = 1024.0
    private const val WEEK_DAYS = 7

    /** „gerade eben“, „vor 5 Min.“, „vor 3 Std.“, „vor 2 Tagen“, danach das Datum. */
    fun relative(timestamp: Long, now: Long): String {
        val d = (now - timestamp).coerceAtLeast(0)
        return when {
            d < MINUTE -> "gerade eben"
            d < HOUR -> "vor ${d / MINUTE} Min."
            d < DAY -> "vor ${d / HOUR} Std."
            d < 2 * DAY -> "gestern"
            d < WEEK_DAYS * DAY -> "vor ${d / DAY} Tagen"
            else -> absolute(timestamp)
        }
    }

    /** Datum und Uhrzeit, z. B. „16.12.2026 02:15“. */
    fun absolute(timestamp: Long): String = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY).format(Date(timestamp))

    /** „812 B“, „2,4 KB“, „1,1 MB“. */
    fun size(bytes: Long): String = when {
        bytes < KB -> "$bytes B"
        bytes < KB * KB -> String.format(Locale.GERMANY, "%.1f KB", bytes / KB)
        else -> String.format(Locale.GERMANY, "%.1f MB", bytes / (KB * KB))
    }

    /** Untertitel einer Zeile: Uhrzeit, Größe und – falls berechnet – Änderungen bis heute. */
    fun subtitle(row: HistoryRow): String {
        val parts = mutableListOf(absolute(row.entry.timestamp), size(row.entry.size))
        if (row.added != null && row.removed != null) {
            parts += if (row.added == 0 && row.removed == 0) "wie aktuell" else "+${row.added} −${row.removed} bis jetzt"
        }
        return parts.joinToString(" · ")
    }
}
