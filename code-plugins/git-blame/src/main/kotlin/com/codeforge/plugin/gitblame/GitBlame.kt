// Plugin: Git Blame
package com.codeforge.plugin.gitblame

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Eine Zeile aus `git blame --porcelain`. */
data class BlameInfo(
    val hash: String,
    val author: String,
    val authorTime: Long,
    val summary: String
) {
    /** Noch nicht committet (Hash aus Nullen). */
    val uncommitted: Boolean get() = hash.all { it == '0' }
}

/** Einstellungen der Anzeige. */
data class BlameSettings(
    val format: String = FORMAT_FULL,
    val relativeDate: Boolean = true,
    val showUncommitted: Boolean = true
) {
    companion object {
        const val FORMAT_FULL = "full"
        const val FORMAT_AUTHOR = "author"
        const val FORMAT_HASH = "hash"
    }
}

/** Reine Logik: Porcelain-Ausgabe lesen und als Zeilenhinweis formatieren. */
object GitBlame {

    private const val HASH_LENGTH = 40
    private const val SHORT_HASH = 7
    private const val MAX_SUMMARY = 60
    private const val DAYS_PER_MONTH = 30
    private const val DAYS_PER_YEAR = 365
    private const val SECONDS_PER_MINUTE = 60L

    /** Liest die erste Zeile aus `git blame --porcelain -L n,n`; `null` bei unerwarteter Ausgabe. */
    fun parsePorcelain(output: String): BlameInfo? {
        val lines = output.lineSequence().toList()
        val header = lines.firstOrNull()?.split(' ') ?: return null
        val hash = header.first().takeIf { it.length == HASH_LENGTH && it.all { c -> c.isLetterOrDigit() } } ?: return null
        fun field(key: String) = lines.firstOrNull { it.startsWith("$key ") }?.substring(key.length + 1)
        return BlameInfo(
            hash = hash,
            author = field("author").orEmpty().trim(),
            authorTime = field("author-time")?.trim()?.toLongOrNull() ?: 0L,
            summary = field("summary").orEmpty().trim()
        )
    }

    /** Text am Zeilenende; `null` = nichts anzeigen. */
    fun format(info: BlameInfo, settings: BlameSettings, nowSeconds: Long, locale: Locale = Locale.GERMAN): String? {
        if (info.uncommitted) return if (settings.showUncommitted) "Du · noch nicht committet" else null
        val time = if (settings.relativeDate) relative(nowSeconds - info.authorTime) else absolute(info.authorTime, locale)
        val summary = info.summary.let { if (it.length > MAX_SUMMARY) it.take(MAX_SUMMARY - 1) + "…" else it }
        return when (settings.format) {
            BlameSettings.FORMAT_AUTHOR -> "${info.author}, $time"
            BlameSettings.FORMAT_HASH -> "${info.hash.take(SHORT_HASH)} · ${info.author}, $time"
            else -> listOf("${info.author}, $time", summary).filter { it.isNotBlank() }.joinToString(" · ")
        }
    }

    /** Zeitabstand als „vor 3 Tagen“. */
    fun relative(seconds: Long): String {
        val s = seconds.coerceAtLeast(0)
        val minutes = TimeUnit.SECONDS.toMinutes(s)
        val hours = TimeUnit.SECONDS.toHours(s)
        val days = TimeUnit.SECONDS.toDays(s)
        return when {
            s < SECONDS_PER_MINUTE -> "gerade eben"
            minutes < 60 -> plural(minutes, "Minute", "Minuten")
            hours < 24 -> plural(hours, "Stunde", "Stunden")
            days < DAYS_PER_MONTH -> plural(days, "Tag", "Tagen")
            days < DAYS_PER_YEAR -> plural(days / DAYS_PER_MONTH, "Monat", "Monaten")
            else -> plural(days / DAYS_PER_YEAR, "Jahr", "Jahren")
        }
    }

    private fun plural(n: Long, one: String, many: String) = "vor $n ${if (n == 1L) one else many}"

    private fun absolute(epochSeconds: Long, locale: Locale): String =
        SimpleDateFormat("dd.MM.yyyy", locale).format(Date(TimeUnit.SECONDS.toMillis(epochSeconds)))
}
