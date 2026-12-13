package com.codeforge.core.data.github

import com.codeforge.core.domain.github.GitHubException
import com.codeforge.core.domain.github.GitHubTokenKind
import com.codeforge.core.domain.model.GitCredential
import com.codeforge.core.domain.model.GitCredentialInfo
import com.codeforge.core.domain.model.GitIdentity
import com.codeforge.core.domain.repository.GitSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubRepositoryImplTest {

    private val userJson = """{"login":"scto","name":"Thomas Schmid","bio":"Android","avatar_url":"https://a/u",""" +
        """"html_url":"https://github.com/scto","public_repos":1177,"total_private_repos":1,"followers":34,"following":126}"""
    private val reposJson = """
        [{"name":"CodeForgeMobile","full_name":"scto/CodeForgeMobile","description":"IDE","language":"Kotlin",
        "stargazers_count":5,"forks_count":1,"open_issues_count":1,"private":false,"fork":false,"pushed_at":"2026-12-08T10:00:00Z",
        "html_url":"https://github.com/scto/CodeForgeMobile"}]
    """.trimIndent()
    private val rateJson = """{"resources":{"core":{"limit":5000,"remaining":4999,"used":1,"reset":1765630000}}}"""

    private class FakeSettings : GitSettingsRepository {
        val creds = MutableStateFlow<Map<String, GitCredential>>(emptyMap())
        override val identity = MutableStateFlow(GitIdentity())
        override val credentials = MutableStateFlow<List<GitCredentialInfo>>(emptyList())
        override suspend fun currentIdentity() = GitIdentity()
        override suspend fun setIdentity(identity: GitIdentity) = Unit
        override suspend fun saveCredential(host: String, username: String, token: String) {
            creds.value = creds.value + (host to GitCredential(host, username, token))
            credentials.value = creds.value.values.map { GitCredentialInfo(it.host, it.username) }
        }
        override suspend fun removeCredential(host: String) {
            creds.value = creds.value - host
            credentials.value = creds.value.values.map { GitCredentialInfo(it.host, it.username) }
        }
        override suspend fun credentialFor(remoteUrl: String) = creds.value["github.com"]?.takeIf { remoteUrl.contains("github.com") }
    }

    private fun repo(settings: FakeSettings, status: Int = 200) = GitHubRepositoryImpl(
        settings,
        { url, _ ->
            when {
                status != 200 -> HttpReply(status, emptyMap(), """{"message":"Bad credentials"}""")
                url.endsWith("/user") -> HttpReply(200, mapOf("x-oauth-scopes" to "repo, read:user, gist"), userJson)
                url.contains("/user/repos") -> HttpReply(200, emptyMap(), reposJson)
                else -> HttpReply(200, emptyMap(), rateJson)
            }
        },
        { null },
    )

    @Test
    fun signInStoresCredential() = runTest {
        val settings = FakeSettings()
        val github = repo(settings)
        assertNull(github.session())
        val session = github.signIn("", "ghp_abc").getOrThrow()
        assertEquals("scto", session.user.login)
        assertEquals(1178, session.user.totalRepos)
        assertEquals(listOf("repo", "read:user", "gist"), session.scopes)
        assertEquals(GitHubTokenKind.CLASSIC, session.tokenKind)
        assertEquals("scto", settings.creds.value["github.com"]?.username)
        assertTrue(github.connected.first())
    }

    @Test
    fun rejectedTokenIsNotStored() = runTest {
        val settings = FakeSettings()
        val e = repo(settings, status = 401).signIn("me", "bad").exceptionOrNull() as GitHubException
        assertTrue(e.unauthorized)
        assertEquals("Bad credentials", e.message)
        assertFalse(repo(settings).connected.first())
    }

    @Test
    fun loadsReposAndRateLimit() = runTest {
        val settings = FakeSettings()
        val github = repo(settings)
        github.signIn("scto", "github_pat_x")
        val repos = github.recentRepositories(5).getOrThrow()
        assertEquals("CodeForgeMobile", repos.single().name)
        assertEquals("Kotlin", repos.single().language)
        assertTrue(repos.single().updatedAtMillis!! > 0)
        val rate = github.rateLimit().getOrThrow()
        assertEquals(4999, rate.remaining)
        github.signOut()
        assertFalse(github.connected.first())
    }
}
