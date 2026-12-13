// Modul: :core:domain
package com.codeforge.core.domain.github

import kotlinx.coroutines.flow.Flow

/**
 * Zugang zur GitHub-REST-API mit dem Token aus den Git-Einstellungen (Host `github.com`, verschlüsselt gespeichert).
 * Fehler kommen als [GitHubException] in [Result].
 */
interface GitHubRepository {
    /** Ob für `github.com` ein Zugang gespeichert ist. */
    val connected: Flow<Boolean>

    /** Prüft [token] gegen `GET /user` und speichert den Zugang erst bei Erfolg. */
    suspend fun signIn(username: String, token: String): Result<GitHubSession>

    /** Aktuelle Anmeldung; `null`, wenn kein Zugang gespeichert ist. */
    suspend fun session(): Result<GitHubSession>?

    /** Zuletzt geänderte eigene Repositories. */
    suspend fun recentRepositories(limit: Int): Result<List<GitHubRepo>>

    /** REST-Kontingent. */
    suspend fun rateLimit(): Result<GitHubRateLimit>

    /** Profilbild als Bytes (PNG/JPEG); `null` bei Fehler. */
    suspend fun avatar(url: String, sizePx: Int): ByteArray?

    /** Entfernt den gespeicherten Zugang. */
    suspend fun signOut()
}
