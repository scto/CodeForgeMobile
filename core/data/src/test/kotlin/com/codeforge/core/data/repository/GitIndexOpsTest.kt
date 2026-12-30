package com.codeforge.core.data.repository

import com.codeforge.core.testing.TestRes
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.FileMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GitIndexOpsTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var dir: File
    private lateinit var git: Git

    @Before
    fun setUp() {
        TestRes.install()
        dir = tmp.newFolder("repo")
        git = Git.init().setDirectory(dir).call()
        File(dir, "src/a.txt").apply { parentFile.mkdirs(); writeText("a") }
        File(dir, "src/b.sh").apply { writeText("#!/bin/sh"); setExecutable(true) }
        File(dir, "keep.txt").writeText("k")
        git.add().addFilepattern(".").call()
        git.commit().setMessage("init").setAuthor("T", "t@t").setCommitter("T", "t@t").setSign(false).call()
    }

    private fun entry(path: String) = git.repository.readDirCache().getEntry(path)

    @Test
    fun removeCachedKeepsFile() {
        GitIndexOps.remove(git, listOf("keep.txt"), cached = true)
        assertNull(entry("keep.txt"))
        assertTrue(File(dir, "keep.txt").exists())
        assertTrue("keep.txt" in git.status().call().untracked)
        assertTrue("keep.txt" in git.status().call().removed)
    }

    @Test
    fun removeDeletesFile() {
        GitIndexOps.remove(git, listOf("src"), cached = false)
        assertNull(entry("src/a.txt"))
        assertFalse(File(dir, "src/a.txt").exists())
    }

    @Test
    fun moveDirectoryKeepsModes() {
        assertEquals(2, GitIndexOps.move(git, "src", "lib/src"))
        assertTrue(File(dir, "lib/src/a.txt").isFile)
        assertNull(entry("src/a.txt"))
        assertEquals(FileMode.EXECUTABLE_FILE, entry("lib/src/b.sh").fileMode)
        val status = git.status().call()
        assertTrue(status.isClean || status.untracked.isEmpty() && status.modified.isEmpty())
    }

    @Test
    fun moveAfterExternalRenameOnlyUpdatesIndex() {
        File(dir, "keep.txt").renameTo(File(dir, "kept.txt"))
        assertEquals(1, GitIndexOps.move(git, "keep.txt", "kept.txt"))
        val status = git.status().call()
        assertTrue(status.missing.isEmpty())
        assertTrue(status.untracked.isEmpty())
        assertTrue("kept.txt" in status.added)
    }

    @Test
    fun moveUntrackedOnlyMovesFile() {
        File(dir, "new.txt").writeText("n")
        assertEquals(0, GitIndexOps.move(git, "new.txt", "other.txt"))
        assertTrue(File(dir, "other.txt").exists())
    }

    @Test(expected = IllegalStateException::class)
    fun moveRefusesExistingTarget() {
        GitIndexOps.move(git, "keep.txt", "src/a.txt")
    }

    @Test
    fun cleanOnlyDeletesChosenPreviewEntries() {
        File(dir, "junk.tmp").writeText("x")
        File(dir, "out/gen.txt").apply { parentFile.mkdirs(); writeText("g") }
        val preview = GitIndexOps.cleanPreview(git, directories = true, ignored = false)
        assertTrue("junk.tmp" in preview)
        assertTrue(preview.any { it.startsWith("out") })
        val deleted = GitIndexOps.clean(git, listOf("junk.tmp", "keep.txt"), directories = true, ignored = false)
        assertEquals(listOf("junk.tmp"), deleted)
        assertFalse(File(dir, "junk.tmp").exists())
        assertTrue(File(dir, "out/gen.txt").exists())
        assertTrue(File(dir, "keep.txt").exists())
    }

    @Test
    fun cleanDirectoryFromPreview() {
        File(dir, "out/gen.txt").apply { parentFile.mkdirs(); writeText("g") }
        val dirEntry = GitIndexOps.cleanPreview(git, directories = true, ignored = false).first { it.startsWith("out") }
        GitIndexOps.clean(git, listOf(dirEntry), directories = true, ignored = false)
        assertFalse(File(dir, "out").exists())
    }
}
