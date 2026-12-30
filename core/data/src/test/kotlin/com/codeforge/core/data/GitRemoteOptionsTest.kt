package com.codeforge.core.data

import com.codeforge.core.data.repository.GitRepositoryImpl
import com.codeforge.core.domain.model.GitCredential
import com.codeforge.core.domain.model.GitCredentialInfo
import com.codeforge.core.domain.model.GitIdentity
import com.codeforge.core.domain.model.GitPushOptions
import com.codeforge.core.domain.repository.GitSettingsRepository
import com.codeforge.core.testing.TestRes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.eclipse.jgit.api.Git
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Push-Optionen (force-with-lease, Remote, Upstream) und Fetch aller Remotes gegen lokale Bare-Repos. */
class GitRemoteOptionsTest {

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

    private fun tmp(): File = File.createTempFile("cfgitr", "").apply { delete(); mkdirs() }
    private fun <T> run(block: suspend () -> T): T = runBlocking { block() }

    private fun commit(d: File, file: String, text: String, msg: String) = run {
        File(d, file).writeText(text)
        repo.stageAll(d.path).getOrThrow()
        repo.commit(d.path, msg).getOrThrow()
    }

    private fun bareWithClones(): Triple<File, File, File> {
        val bare = tmp().also { Git.init().setBare(true).setInitialBranch("main").setDirectory(it).call().close() }
        val a = tmp().also { run { repo.init(it.path, null).getOrThrow() } }
        run { repo.setRemote(a.path, "origin", bare.toURI().toString()).getOrThrow() }
        commit(a, "f.txt", "1\n", "eins")
        run { repo.push(a.path).getOrThrow() }
        val b = tmp().also { Git.cloneRepository().setURI(bare.toURI().toString()).setDirectory(it).call().close() }
        return Triple(bare, a, b)
    }

    @Test
    fun leaseRejectsUnseenChanges() {
        val (_, a, b) = bareWithClones()
        commit(b, "f.txt", "b\n", "von b")
        run { repo.push(b.path).getOrThrow() }
        // A schreibt Verlauf um, ohne B gesehen zu haben → Lease schlägt fehl
        run { repo.commit(a.path, "eins neu", amend = true).getOrThrow() }
        val blind = run { repo.push(a.path, GitPushOptions(forceWithLease = true)) }
        assertTrue(blind.isFailure)
        // Nach dem Fetch kennt A den Remote-Stand → Lease passt, Überschreiben erlaubt
        run { repo.fetch(a.path).getOrThrow() }
        run { repo.push(a.path, GitPushOptions(forceWithLease = true)).getOrThrow() }
        run { repo.fetch(b.path).getOrThrow() }
        val remoteHead = Git.open(b).use { it.repository.resolve("refs/remotes/origin/main").name }
        val localHead = Git.open(a).use { it.repository.resolve("HEAD").name }
        assertEquals(localHead, remoteHead)
    }

    @Test
    fun pushToOtherRemoteSetsUpstream() {
        val (_, a, _) = bareWithClones()
        val second = tmp().also { Git.init().setBare(true).setDirectory(it).call().close() }
        run { repo.setRemote(a.path, "backup", second.toURI().toString()).getOrThrow() }
        run { repo.push(a.path, GitPushOptions(remote = "backup", includeTags = true, setUpstream = true)).getOrThrow() }
        Git.open(second).use { assertTrue(it.repository.resolve("refs/heads/main") != null) }
        assertEquals("backup/main", run { repo.status(a.path).getOrThrow() }.upstream)
    }

    @Test
    fun fetchAllFetchesEveryRemote() {
        val (bare, a, b) = bareWithClones()
        run { repo.setRemote(a.path, "zweit", bare.toURI().toString()).getOrThrow() }
        commit(b, "g.txt", "x\n", "neu")
        run { repo.push(b.path).getOrThrow() }
        run { repo.fetchAll(a.path).getOrThrow() }
        Git.open(a).use { git ->
            assertTrue(git.repository.resolve("refs/remotes/origin/main") != null)
            assertTrue(git.repository.resolve("refs/remotes/zweit/main") != null)
        }
    }
}
