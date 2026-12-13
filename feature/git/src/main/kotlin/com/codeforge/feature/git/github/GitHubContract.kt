// Modul: :feature:git
package com.codeforge.feature.git.github

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.codeforge.core.domain.github.GitHubRateLimit
import com.codeforge.core.domain.github.GitHubRepo
import com.codeforge.core.domain.github.GitHubSession

/** Phase des GitHub-Managers. */
enum class GitHubPhase { LOADING, SIGNED_OUT, SIGNED_IN }

/** Anmeldeformular (Nutzername und Token). */
@Immutable
data class GitHubLoginForm(
    val username: String = "",
    val token: String = "",
    val tokenVisible: Boolean = false,
    val signingIn: Boolean = false,
    val error: String? = null,
) {
    /** Ob „Anmelden“ möglich ist. */
    val canSubmit: Boolean get() = token.isNotBlank() && !signingIn
}

/** Zustand des GitHub-Managers. */
@Immutable
data class GitHubUiState(
    val phase: GitHubPhase = GitHubPhase.LOADING,
    val login: GitHubLoginForm = GitHubLoginForm(),
    val session: GitHubSession? = null,
    val avatar: ImageBitmap? = null,
    val repos: List<GitHubRepo> = emptyList(),
    val rateLimit: GitHubRateLimit? = null,
    val refreshing: Boolean = false,
    val error: String? = null,
    /** Zeitpunkt der letzten Aktualisierung (für „vor …“ und den Rücksetz-Countdown). */
    val loadedAtMillis: Long = 0L,
)

/** Aktionen. */
sealed interface GitHubEvent {
    /** Nutzername geändert. */
    data class UsernameChanged(val value: String) : GitHubEvent

    /** Token geändert. */
    data class TokenChanged(val value: String) : GitHubEvent

    /** Token zeigen/verbergen. */
    data object ToggleTokenVisible : GitHubEvent

    /** Anmelden (Token prüfen und speichern). */
    data object SignIn : GitHubEvent

    /** Daten neu laden. */
    data object Refresh : GitHubEvent

    /** Zugang entfernen. */
    data object SignOut : GitHubEvent
}

/** Einmalige Effekte. */
sealed interface GitHubEffect {
    /** Meldung anzeigen. */
    data class Message(val text: String) : GitHubEffect
}

/** Bereiche der Seitenleiste; die Übersicht ist fertig, die übrigen folgen („Bald“). */
enum class GitHubSection { OVERVIEW, NOTIFICATIONS, ORGANIZATIONS, COLLABORATORS, PROJECTS, DISCUSSIONS, PACKAGES, PAGES, SECURITY, WEBHOOKS, ACCESS_KEYS, SEARCH, ANALYTICS, SETTINGS }
