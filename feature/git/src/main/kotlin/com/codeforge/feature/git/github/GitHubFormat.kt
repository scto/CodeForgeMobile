// Modul: :feature:git
package com.codeforge.feature.git.github

import androidx.compose.ui.graphics.Color

/** Reine Hilfsfunktionen der Übersicht (Alter, Countdown, Sprachfarben, Links). */
object GitHubFormat {

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR
    private const val MONTH = 30 * DAY
    private const val YEAR = 365 * DAY
    /** Link für ein neues Classic-Token mit den Scopes, die der Manager nutzt. */
    const val NEW_TOKEN_URL =
        "https://github.com/settings/tokens/new?description=CodeForgeMobile&scopes=repo,read:user,read:org,notifications,gist,workflow"
    /** Neues Repository auf github.com. */
    const val NEW_REPO_URL = "https://github.com/new"
    /** Suche auf github.com. */
    const val SEARCH_URL = "https://github.com/search"
    /** Benachrichtigungen auf github.com. */
    const val NOTIFICATIONS_URL = "https://github.com/notifications"
    private const val NEUTRAL = 0xFF8B949E.toInt()

    private val LANGUAGE_COLORS = mapOf(
        "Kotlin" to 0xFFA97BFFL, "Java" to 0xFFB07219L, "C" to 0xFF555555L, "C++" to 0xFFF34B7DL,
        "Rust" to 0xFFDEA584L, "Python" to 0xFF3572A5L, "JavaScript" to 0xFFF1E05AL, "TypeScript" to 0xFF3178C6L,
        "Go" to 0xFF00ADD8L, "Dart" to 0xFF00B4ABL, "Swift" to 0xFFF05138L, "Shell" to 0xFF89E051L,
        "HTML" to 0xFFE34C26L, "CSS" to 0xFF563D7CL, "Lua" to 0xFF000080L, "C#" to 0xFF178600L,
        "Makefile" to 0xFF427819L, "CMake" to 0xFFDA3434L, "Groovy" to 0xFF4298B8L, "Smali" to 0xFFE34C26L,
    ).mapValues { it.value.toInt() }

    /** Einheit eines Alters. */
    enum class AgeUnit { NOW, MINUTES, HOURS, DAYS, MONTHS, YEARS }

    /** Alter von [millis] relativ zu [now] als Einheit und Anzahl. */
    fun age(millis: Long, now: Long): Pair<AgeUnit, Long> {
        val d = (now - millis).coerceAtLeast(0L)
        return when {
            d < MINUTE -> AgeUnit.NOW to 0L
            d < HOUR -> AgeUnit.MINUTES to d / MINUTE
            d < DAY -> AgeUnit.HOURS to d / HOUR
            d < MONTH -> AgeUnit.DAYS to d / DAY
            d < YEAR -> AgeUnit.MONTHS to d / MONTH
            else -> AgeUnit.YEARS to d / YEAR
        }
    }

    /** Minuten bis zum Zurücksetzen des Kontingents (mindestens 0). */
    fun minutesUntil(resetEpochSeconds: Long, nowMillis: Long): Long =
        ((resetEpochSeconds * 1000L - nowMillis).coerceAtLeast(0L) + MINUTE - 1) / MINUTE

    /** Anteil des genutzten Kontingents (0–1). */
    fun usedFraction(used: Int, limit: Int): Float = if (limit <= 0) 0f else (used.toFloat() / limit).coerceIn(0f, 1f)

    /** GitHub-Farbe einer Sprache (Auswahl), sonst neutral. */
    fun languageColor(language: String?): Color = Color(LANGUAGE_COLORS[language] ?: NEUTRAL)

    /** Alle Repositories eines Nutzers. */
    fun reposUrl(login: String) = "https://github.com/$login?tab=repositories"

}
