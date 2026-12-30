package com.codeforge.core.data

import com.codeforge.core.data.repository.GitRepositoryImpl
import com.codeforge.core.domain.model.GitBisectMark
import com.codeforge.core.domain.model.GitCloneOptions
import com.codeforge.core.domain.model.GitCloneProgress
import com.codeforge.core.domain.model.GitCredential
import com.codeforge.core.domain.model.GitCredentialInfo
import com.codeforge.core.domain.model.GitIdentity
import com.codeforge.core.domain.model.GitSubmoduleState
import com.codeforge.core.domain.repository.GitSettingsRepository
import com.codeforge.core.testing.TestRes
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.eclipse.jgit.api.Git
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Submodule, Bisect, flacher Klon und LFS gegen echte JGit-Repos. */
class GitRepoToolsTest {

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
    private fun tempDir(): File = File.createTempFile("cfgitt", "").apply { delete(); mkdirs() }
    private fun initRepo(): File = tempDir().also { d -> run { repo.init(d.path, null).getOrThrow() } }
    private fun commit(d: File, file: String, text: String, msg: String): String = run {
        File(d, file).apply { parentFile?.mkdirs() }.writeText(text)
        repo.stageAll(d.path).getOrThrow()
        repo.commit(d.path, msg).getOrThrow()
    }

    @Test
    fun bisectFindsFirstBadCommit() {
        val d = initRepo()
        val hashes = (0..9).map { i -> commit(d, "v.txt", if (i >= 6) "bug$i" else "ok$i", "c$i") }
        var state = run { repo.bisectStart(d.path, "HEAD", hashes[0]).getOrThrow() }
        var steps = 0
        while (state.culprit == null) {
            val bad = File(d, "v.txt").readText().startsWith("bug")
            state = run { repo.bisectMark(d.path, if (bad) GitBisectMark.BAD else GitBisectMark.GOOD).getOrThrow() }
            steps++
            assertTrue("zu viele Schritte", steps <= 5)
        }
        assertEquals(hashes[6], state.culprit?.hash)
        assertTrue(run { repo.bisectState(d.path).getOrThrow() }.running)
        run { repo.bisectReset(d.path).getOrThrow() }
        assertFalse(run { repo.bisectState(d.path).getOrThrow() }.running)
        assertEquals(hashes[9], run { repo.log(d.path, 1).getOrThrow() }.first().hash)
        assertTrue(Git.open(d).use { it.repository.fullBranch.startsWith("refs/heads/") })
    }

    @Test
    fun bisectSkipAndInvalidRange() {
        val d = initRepo()
        val a = commit(d, "v.txt", "ok", "a")
        val b = commit(d, "v.txt", "bug", "b")
        assertTrue(run { repo.bisectStart(d.path, a, b) }.isFailure)
        val state = run { repo.bisectStart(d.path, b, a).getOrThrow() }
        assertEquals(b, state.culprit?.hash)
        run { repo.bisectReset(d.path).getOrThrow() }
    }

    @Test
    fun submoduleStatusUpdateAndSync() {
        val sub = initRepo().also { commit(it, "lib.txt", "1", "lib") }
        val main = initRepo().also { commit(it, "a.txt", "1", "main") }
        Git.open(main).use { git ->
            git.submoduleAdd().setPath("libs/sub").setURI(sub.toURI().toString()).call().close()
            git.commit().setMessage("add sub").setAuthor("T", "t@x").setCommitter("T", "t@x").setSign(false).call()
        }
        val clone = tempDir()
        Git.cloneRepository().setURI(main.toURI().toString()).setDirectory(clone).call().close()
        val before = run { repo.submodules(clone.path).getOrThrow() }
        assertEquals(listOf("libs/sub"), before.map { it.path })
        assertEquals(GitSubmoduleState.UNINITIALIZED, before.single().state)
        assertEquals(listOf("libs/sub"), run { repo.updateSubmodules(clone.path).getOrThrow() })
        assertTrue(File(clone, "libs/sub/lib.txt").isFile)
        assertEquals(GitSubmoduleState.UP_TO_DATE, run { repo.submodules(clone.path).getOrThrow() }.single().state)
        run { repo.syncSubmodules(clone.path).getOrThrow() }
    }

    @Test
    fun shallowCloneLatestOnly() {
        val src = initRepo()
        repeat(3) { commit(src, "a.txt", "$it", "c$it") }
        val target = tempDir().apply { delete() }
        val result = run { repo.clone(src.toURI().toString(), target.path, GitCloneOptions(depth = 1)).last() }
        assertTrue(result.toString(), result is GitCloneProgress.Completed)
        assertEquals(listOf("c2"), run { repo.log(target.path, 10).getOrThrow() }.map { it.message })
    }

    @Test
    fun lfsCleanFilterStoresPointer() {
        val d = initRepo()
        File(d, ".gitattributes").writeText("*.bin filter=lfs diff=lfs merge=lfs -text\n")
        commit(d, ".gitattributes", "*.bin filter=lfs diff=lfs merge=lfs -text\n", "lfs")
        commit(d, "big.bin", "BINARYDATA".repeat(100), "bin")
        val blob = Git.open(d).use { git ->
            val r = git.repository
            val tree = r.parseCommit(r.resolve("HEAD")).tree
            org.eclipse.jgit.treewalk.TreeWalk.forPath(r, "big.bin", tree).use { tw -> String(r.open(tw.getObjectId(0)).bytes) }
        }
        assertTrue(blob, blob.startsWith("version https://git-lfs.github.com/spec/v1"))
        assertNotNull(File(d, ".git/lfs/objects").walkTopDown().firstOrNull { it.isFile })
        assertEquals("BINARYDATA".repeat(100), File(d, "big.bin").readText())
    }
}
