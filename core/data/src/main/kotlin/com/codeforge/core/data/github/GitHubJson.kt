// Modul: :core:data
package com.codeforge.core.data.github

import com.codeforge.core.domain.github.GitHubRateLimit
import com.codeforge.core.domain.github.GitHubRepo
import com.codeforge.core.domain.github.GitHubUser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.time.Instant

/** Liest die Antworten der GitHub-REST-API (nur die benötigten Felder). Reine Logik. */
internal object GitHubJson {

    private val json = Json { ignoreUnknownKeys = true }

    fun user(body: String): GitHubUser {
        val o = json.parseToJsonElement(body).jsonObject
        return GitHubUser(
            login = o.str("login").orEmpty(),
            name = o.str("name")?.takeIf { it.isNotBlank() },
            bio = o.str("bio")?.takeIf { it.isNotBlank() },
            avatarUrl = o.str("avatar_url").orEmpty(),
            htmlUrl = o.str("html_url") ?: "https://github.com/${o.str("login").orEmpty()}",
            publicRepos = o.int("public_repos"),
            privateRepos = o.int("total_private_repos").takeIf { it > 0 } ?: o.int("owned_private_repos"),
            followers = o.int("followers"),
            following = o.int("following"),
        )
    }

    fun repos(body: String): List<GitHubRepo> = json.parseToJsonElement(body).jsonArray.map { e ->
        val o = e.jsonObject
        GitHubRepo(
            name = o.str("name").orEmpty(),
            fullName = o.str("full_name").orEmpty(),
            description = o.str("description")?.takeIf { it.isNotBlank() },
            language = o.str("language"),
            stars = o.int("stargazers_count"),
            forks = o.int("forks_count"),
            openIssues = o.int("open_issues_count"),
            isPrivate = o.bool("private"),
            isFork = o.bool("fork"),
            updatedAtMillis = (o.str("pushed_at") ?: o.str("updated_at"))?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() },
            htmlUrl = o.str("html_url").orEmpty(),
        )
    }

    fun rateLimit(body: String): GitHubRateLimit {
        val core = json.parseToJsonElement(body).jsonObject["resources"]?.jsonObject?.get("core")?.jsonObject
            ?: json.parseToJsonElement(body).jsonObject["rate"]?.jsonObject
            ?: JsonObject(emptyMap())
        return GitHubRateLimit(
            limit = core.int("limit"),
            remaining = core.int("remaining"),
            used = core.int("used"),
            resetEpochSeconds = (core["reset"] as? JsonPrimitive)?.longOrNull ?: 0L,
        )
    }

    /** Fehlermeldung aus `{"message": …}`; sonst `null`. */
    fun message(body: String): String? = runCatching { json.parseToJsonElement(body).jsonObject.str("message") }.getOrNull()

    /** Scopes aus dem Header `X-OAuth-Scopes` (`"repo, read:user"`). */
    fun scopes(header: String?): List<String> =
        header.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

    private fun JsonObject.prim(key: String): JsonPrimitive? = this[key] as? JsonPrimitive
    private fun JsonObject.str(key: String): String? = prim(key)?.takeIf { it.isString }?.contentOrNull
    private fun JsonObject.int(key: String): Int = prim(key)?.intOrNull ?: 0
    private fun JsonObject.bool(key: String): Boolean = prim(key)?.booleanOrNull ?: false
}
