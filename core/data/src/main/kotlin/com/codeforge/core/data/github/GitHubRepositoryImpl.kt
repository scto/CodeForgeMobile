// Modul: :core:data
package com.codeforge.core.data.github

import com.codeforge.core.domain.github.GitHubException
import com.codeforge.core.domain.github.GitHubRateLimit
import com.codeforge.core.domain.github.GitHubRepo
import com.codeforge.core.domain.github.GitHubRepository
import com.codeforge.core.domain.github.GitHubSession
import com.codeforge.core.domain.github.GitHubTokenKind
import com.codeforge.core.domain.repository.GitSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import javax.inject.Inject

/** Eine HTTP-Antwort (Status, Kopfzeilen in Kleinbuchstaben, Text). */
internal class HttpReply(val status: Int, val headers: Map<String, String>, val body: String)

/** Austauschbarer HTTP-Zugriff (Tests). */
internal fun interface GitHubHttp {
    fun get(url: String, token: String): HttpReply
}

/** [GitHubRepository] über die REST-API (`api.github.com`). */
class GitHubRepositoryImpl internal constructor(
    private val settings: GitSettingsRepository,
    private val http: GitHubHttp,
    private val bytes: (String) -> ByteArray?,
) : GitHubRepository {

    override val connected: Flow<Boolean> = settings.credentials.map { list -> list.any { it.host == HOST } }

    @Inject
    constructor(settings: GitSettingsRepository) : this(settings, UrlConnectionHttp, ::download)

    override suspend fun signIn(username: String, token: String): Result<GitHubSession> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        runCatching { fetchSession(clean) }.onSuccess { session ->
            settings.saveCredential(HOST, username.trim().ifEmpty { session.user.login }, clean)
        }
    }

    override suspend fun session(): Result<GitHubSession>? = withContext(Dispatchers.IO) {
        token()?.let { t -> runCatching { fetchSession(t) } }
    }

    override suspend fun recentRepositories(limit: Int): Result<List<GitHubRepo>> = withContext(Dispatchers.IO) {
        runCatching {
            val t = token() ?: throw GitHubException(0, NOT_CONNECTED)
            GitHubJson.repos(call("$API/user/repos?sort=pushed&per_page=$limit&affiliation=owner", t).body)
        }
    }

    override suspend fun rateLimit(): Result<GitHubRateLimit> = withContext(Dispatchers.IO) {
        runCatching {
            val t = token() ?: throw GitHubException(0, NOT_CONNECTED)
            GitHubJson.rateLimit(call("$API/rate_limit", t).body)
        }
    }

    override suspend fun avatar(url: String, sizePx: Int): ByteArray? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        val sep = if (url.contains('?')) "&" else "?"
        runCatching { bytes("$url${sep}s=$sizePx") }.getOrNull()
    }

    override suspend fun signOut() = settings.removeCredential(HOST)

    private suspend fun token(): String? = settings.credentialFor("https://$HOST/")?.token?.takeIf { it.isNotBlank() }

    private fun fetchSession(token: String): GitHubSession {
        val reply = call("$API/user", token)
        return GitHubSession(
            user = GitHubJson.user(reply.body),
            scopes = GitHubJson.scopes(reply.headers["x-oauth-scopes"]),
            tokenKind = GitHubTokenKind.fromToken(token),
        )
    }

    private fun call(url: String, token: String): HttpReply {
        val reply = try {
            http.get(url, token)
        } catch (e: IOException) {
            throw GitHubException(0, e.message ?: e.javaClass.simpleName).apply { initCause(e) }
        }
        if (reply.status !in OK_RANGE) {
            throw GitHubException(reply.status, GitHubJson.message(reply.body) ?: "HTTP ${reply.status}")
        }
        return reply
    }

    private object UrlConnectionHttp : GitHubHttp {
        override fun get(url: String, token: String): HttpReply {
            val conn = URI.create(url).toURL().openConnection() as HttpURLConnection
            return try {
                conn.connectTimeout = TIMEOUT_MS
                conn.readTimeout = TIMEOUT_MS
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                conn.setRequestProperty("User-Agent", "CodeForgeMobile")
                conn.setRequestProperty("Authorization", "Bearer $token")
                val status = conn.responseCode
                val stream = if (status in OK_RANGE) conn.inputStream else conn.errorStream
                val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val headers = conn.headerFields.orEmpty()
                    .filterKeys { it != null }
                    .map { (k, v) -> k.lowercase() to v.joinToString(",") }
                    .toMap()
                HttpReply(status, headers, body)
            } finally {
                conn.disconnect()
            }
        }
    }

    private companion object {
        const val HOST = "github.com"
        const val API = "https://api.github.com"
        const val NOT_CONNECTED = "not connected"
        const val TIMEOUT_MS = 20_000
        val OK_RANGE = 200..299

        fun download(url: String): ByteArray? {
            val conn = URI.create(url).toURL().openConnection() as HttpURLConnection
            return try {
                conn.connectTimeout = TIMEOUT_MS
                conn.readTimeout = TIMEOUT_MS
                if (conn.responseCode in OK_RANGE) conn.inputStream.use { it.readBytes() } else null
            } finally {
                conn.disconnect()
            }
        }
    }
}
