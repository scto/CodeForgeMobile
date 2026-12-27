package com.codeforge.plugin.ghactions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GitHubActionsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun parsesRemotes() {
        assertEquals(RepoRef("scto", "CodeForgeMobile"), GitHubActions.parseRemote("https://github.com/scto/CodeForgeMobile.git"))
        assertEquals(RepoRef("scto", "kmp-lsp"), GitHubActions.parseRemote("git@github.com:scto/kmp-lsp.git"))
        assertEquals(RepoRef("a", "b.c"), GitHubActions.parseRemote("ssh://git@github.com/a/b.c"))
        assertNull(GitHubActions.parseRemote("https://gitlab.com/a/b.git"))
        assertEquals(RepoRef("o", "n"), GitHubActions.parseSlug(" o/n "))
        assertNull(GitHubActions.parseSlug("nur-name"))
    }

    @Test
    fun readsOriginFromGitConfig() {
        val root = tmp.newFolder("p")
        File(root, ".git/config").apply {
            parentFile.mkdirs()
            writeText("[core]\n\tbare = false\n[remote \"upstream\"]\n\turl = https://github.com/x/y.git\n[remote \"origin\"]\n\turl = git@github.com:me/repo.git\n")
        }
        assertEquals("git@github.com:me/repo.git", GitHubActions.originUrl(root))
    }

    @Test
    fun parsesRunsAndJobs() {
        val runs = GitHubActions.parseRuns(
            """{"total_count":1,"workflow_runs":[{"id":7,"name":"Build","display_title":"feat: x\nmehr","head_branch":"main",
               "event":"push","status":"completed","conclusion":"failure","run_number":42,"created_at":"2026-12-15T20:00:00Z",
               "html_url":"https://github.com/o/n/actions/runs/7"}]}"""
        )
        assertEquals("feat: x", runs.single().title)
        assertTrue(GitHubActions.failed(runs.single().conclusion))
        val jobs = GitHubActions.parseJobs(
            """{"jobs":[{"id":9,"name":"assemble","status":"in_progress","conclusion":null,
               "steps":[{"number":1,"name":"Checkout","status":"completed","conclusion":"success"}]}]}"""
        )
        assertNull(jobs.single().conclusion)
        assertEquals("läuft", GitHubActions.label(jobs.single().status, null))
        assertEquals("Checkout", jobs.single().steps.single().name)
    }

    @Test
    fun cleansLogs() {
        val raw = "2026-12-15T20:00:01.1234567Z ##[group]Run x\n2026-12-15T20:00:02Z \u001B[31merror\u001B[0m\nplain"
        assertEquals(listOf("##[group]Run x", "error", "plain"), GitHubActions.cleanLog(raw, 10))
        assertEquals(listOf("plain"), GitHubActions.cleanLog(raw, 1))
        assertEquals("Bad credentials", GitHubActions.apiMessage("""{"message":"Bad credentials"}"""))
    }

    @Test
    fun findsRemoteInParentAndWorktree() {
        val repo = java.nio.file.Files.createTempDirectory("gh").toFile()
        java.io.File(repo, ".git").mkdirs()
        java.io.File(repo, ".git/config").writeText("[remote \"origin\"]\n\turl = git@github.com:scto/demo.git\n")
        val sub = java.io.File(repo, "app/src").apply { mkdirs() }
        assertEquals("git@github.com:scto/demo.git", GitHubActions.originUrl(sub))

        val wt = java.nio.file.Files.createTempDirectory("wt").toFile()
        val wtGit = java.io.File(repo, ".git/worktrees/wt").apply { mkdirs() }
        java.io.File(wtGit, "commondir").writeText("../..\n")
        java.io.File(wt, ".git").writeText("gitdir: ${wtGit.absolutePath}\n")
        assertEquals("git@github.com:scto/demo.git", GitHubActions.originUrl(wt))
        repo.deleteRecursively()
        wt.deleteRecursively()
    }
}
