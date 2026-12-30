package com.codeforge.core.data

import com.codeforge.core.data.repository.GitRepositoryImpl
import com.codeforge.core.domain.model.GitCredential
import com.codeforge.core.domain.model.GitCredentialInfo
import com.codeforge.core.domain.model.GitIdentity
import com.codeforge.core.domain.model.GitLogQuery
import com.codeforge.core.domain.model.GitMergeStatus
import com.codeforge.core.domain.model.GitRebaseAction
import com.codeforge.core.domain.model.GitRebaseStep
import com.codeforge.core.domain.model.GitResetMode
import com.codeforge.core.domain.repository.GitSettingsRepository
import com.codeforge.core.testing.TestRes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Reflog, Commit-Suche, Branch-Vergleich, interaktiver Rebase und Patches gegen echte JGit-Repos. */
class GitHistoryTest {

    init { TestRes.install() }

    private class FakeSettings : GitSettingsRepository {
        val id = GitIdentity("Tester", "t@example.org")
        override val identity: Flow<GitIdentity> = MutableStateFlow(id)
        override val credentials: Flow<List<GitCredentialInfo>> = MutableStateFlow(emptyList())
        override suspend fun currentIdentity() = id
        override suspend fun setIdentity(identity: GitIdentity) {}
        override suspend fun saveCredential(host: String, username: String, token: String) {}
        override suspend fun removeCredential(host: String) {}
        override suspend fun credentialFor(remoteUrl: String): GitCredential? = null
    }

    private val repo = GitRepositoryImpl(FakeSettings(), FakeGitSafeDirectoryRepository())

    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }
    private fun initRepo(): File = File.createTempFile("cfgith", "").apply { delete(); mkdirs() }.also { d ->
        run { repo.init(d.path, null).getOrThrow() }
    }
    private fun commit(d: File, file: String, text: String, msg: String): String = run {
        File(d, file).apply { parentFile?.mkdirs() }.writeText(text)
        repo.stageAll(d.path).getOrThrow()
        repo.commit(d.path, msg).getOrThrow()
    }
    private fun messages(d: File) = run { repo.log(d.path, 50).getOrThrow() }.map { it.message }

    @Test
    fun reflogTracksReset() {
        val d = initRepo()
        commit(d, "a.txt", "1", "eins")
        val second = commit(d, "a.txt", "2", "zwei")
        run { repo.reset(d.path, "HEAD~1", GitResetMode.HARD).getOrThrow() }
        val log = run { repo.reflog(d.path).getOrThrow() }
        assertTrue(log.first().message, log.first().message.contains("HEAD~1"))
        assertTrue(log.any { it.hash == second })
        run { repo.reset(d.path, second, GitResetMode.HARD).getOrThrow() }
        assertEquals("2", File(d, "a.txt").readText())
    }

    @Test
    fun searchByTextAuthorAndPath() {
        val d = initRepo()
        commit(d, "src/a.kt", "1", "Feature Login")
        commit(d, "docs/b.md", "1", "Doku")
        commit(d, "src/a.kt", "2", "Fix login bug")
        assertEquals(listOf("Fix login bug", "Feature Login"), run { repo.searchLog(d.path, GitLogQuery(text = "LOGIN")).getOrThrow() }.map { it.message })
        assertEquals(listOf("Doku"), run { repo.searchLog(d.path, GitLogQuery(path = "docs")).getOrThrow() }.map { it.message })
        assertEquals(3, run { repo.searchLog(d.path, GitLogQuery(author = "tester")).getOrThrow() }.size)
        assertTrue(run { repo.searchLog(d.path, GitLogQuery(author = "niemand")).getOrThrow() }.isEmpty())
    }

    @Test
    fun compareLikePullRequest() {
        val d = initRepo()
        commit(d, "a.txt", "1", "basis")
        run { repo.createBranch(d.path, "feature", checkout = true).getOrThrow() }
        commit(d, "f.txt", "neu", "feature-arbeit")
        run { repo.checkout(d.path, "main").getOrThrow() }
        commit(d, "a.txt", "2", "main-arbeit")
        val cmp = run { repo.compare(d.path, "main", "feature").getOrThrow() }
        assertEquals(listOf("feature-arbeit"), cmp.ahead.map { it.message })
        assertEquals(listOf("main-arbeit"), cmp.behind.map { it.message })
        assertEquals(listOf("f.txt"), cmp.files.map { it.path })
        assertTrue(run { repo.compareDiff(d.path, "main", "feature").getOrThrow() }.contains("+neu"))
    }

    @Test
    fun interactiveRebaseAllActions() {
        val d = initRepo()
        val base = commit(d, "a.txt", "0\n", "basis")
        commit(d, "b.txt", "b\n", "b hinzu")
        commit(d, "c.txt", "c\n", "c hinzu")
        commit(d, "b.txt", "b2\n", "b korrigiert")
        commit(d, "x.txt", "x\n", "wegwerfen")
        val plan = run { repo.rebasePlan(d.path, base).getOrThrow() }
        assertEquals(listOf("b hinzu", "c hinzu", "b korrigiert", "wegwerfen"), plan.map { it.message })
        val steps = listOf(
            GitRebaseStep(plan[0].hash, GitRebaseAction.REWORD, "B anlegen"),
            GitRebaseStep(plan[2].hash, GitRebaseAction.FIXUP),
            GitRebaseStep(plan[1].hash, GitRebaseAction.PICK),
            GitRebaseStep(plan[3].hash, GitRebaseAction.DROP),
        )
        val result = run { repo.interactiveRebase(d.path, base, steps).getOrThrow() }
        assertTrue(result.status.name, result.status == GitMergeStatus.MERGED || result.status == GitMergeStatus.FAST_FORWARD)
        assertEquals(listOf("c hinzu", "B anlegen", "basis"), messages(d))
        assertEquals("b2\n", File(d, "b.txt").readText())
        assertTrue(!File(d, "x.txt").exists())
    }

    @Test
    fun formatPatchAndApplyRoundTrip() {
        val d = initRepo()
        commit(d, "a.txt", "eins\n", "basis")
        run { repo.createBranch(d.path, "feature", checkout = true).getOrThrow() }
        val c1 = commit(d, "a.txt", "eins\nzwei\n", "zweite Zeile")
        val c2 = commit(d, "n.txt", "neu\n", "neue Datei")
        val patch = run { repo.formatPatch(d.path, listOf(c1, c2)).getOrThrow() }
        assertTrue(patch.contains("Subject: [PATCH 1/2] zweite Zeile"))
        assertTrue(patch.contains("From: Tester <t@example.org>"))
        run { repo.checkout(d.path, "main").getOrThrow() }
        run { repo.applyPatch(d.path, patch).getOrThrow() }
        assertEquals("eins\nzwei\n", File(d, "a.txt").readText())
        assertEquals("neu\n", File(d, "n.txt").readText())
        assertTrue(run { repo.applyPatch(d.path, "kein patch") }.isFailure)
    }
}
