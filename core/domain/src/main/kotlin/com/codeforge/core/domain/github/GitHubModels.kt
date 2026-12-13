// Modul: :core:domain
package com.codeforge.core.domain.github

/** Angemeldeter GitHub-Nutzer (`GET /user`). */
data class GitHubUser(
    val login: String,
    val name: String?,
    val bio: String?,
    val avatarUrl: String,
    val htmlUrl: String,
    val publicRepos: Int,
    val privateRepos: Int,
    val followers: Int,
    val following: Int,
) {
    /** Öffentliche und private Repositories zusammen. */
    val totalRepos: Int get() = publicRepos + privateRepos
}

/** Art des Tokens (an der Vorsilbe erkannt). */
enum class GitHubTokenKind {
    /** `ghp_…` – Classic Personal Access Token mit Scopes. */
    CLASSIC,

    /** `github_pat_…` – Fine-grained Token mit Berechtigungen je Repository. */
    FINE_GRAINED,

    /** Andere Tokens (OAuth, App). */
    OTHER,
    ;

    companion object {
        /** Erkennt die Art an der Vorsilbe. */
        fun fromToken(token: String): GitHubTokenKind = when {
            token.startsWith("ghp_") -> CLASSIC
            token.startsWith("github_pat_") -> FINE_GRAINED
            else -> OTHER
        }
    }
}

/** Anmeldung: Nutzer, Scopes (nur Classic-Tokens melden sie) und Token-Art. */
data class GitHubSession(val user: GitHubUser, val scopes: List<String>, val tokenKind: GitHubTokenKind)

/** Repository für die Übersicht. */
data class GitHubRepo(
    val name: String,
    val fullName: String,
    val description: String?,
    val language: String?,
    val stars: Int,
    val forks: Int,
    val openIssues: Int,
    val isPrivate: Boolean,
    val isFork: Boolean,
    /** Letzte Änderung (Push) als Epoch-Millisekunden; `null`, wenn unbekannt. */
    val updatedAtMillis: Long?,
    val htmlUrl: String,
)

/** REST-Kontingent (`GET /rate_limit`, Ressource `core`). */
data class GitHubRateLimit(val limit: Int, val remaining: Int, val used: Int, val resetEpochSeconds: Long)

/** Fehler der GitHub-API mit HTTP-Status ([status] 0 = keine Verbindung). */
class GitHubException(val status: Int, message: String) : Exception(message) {
    /** Token ungültig oder abgelaufen. */
    val unauthorized: Boolean get() = status == UNAUTHORIZED

    private companion object {
        const val UNAUTHORIZED = 401
    }
}
