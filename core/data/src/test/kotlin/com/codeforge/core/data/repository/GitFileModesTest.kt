package com.codeforge.core.data.repository

import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.FileMode
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.util.FS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GitFileModesTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun modeOf(repo: Repository, path: String): FileMode = repo.readDirCache().getEntry(path).fileMode

    @Test
    fun noExecFsKeepsModeOnAdd() {
        val dir = tmp.newFolder("repo")
        Git.init().setDirectory(dir).call().use { git ->
            File(dir, "gradlew").apply { writeText("#!/bin/sh\necho 1\n"); setExecutable(true) }
            git.add().addFilepattern("gradlew").call()
            assertEquals(FileMode.EXECUTABLE_FILE, modeOf(git.repository, "gradlew"))
        }
        // Wie im gemeinsamen Speicher: Dateisystem ohne Ausführrechte, Datei verliert das x-Bit
        File(dir, "gradlew").apply { setExecutable(false); appendText("echo 2\n") }
        val fs = GitFileSystems.NoSymlinkFs()
        Git.open(dir, fs).use { git ->
            assertTrue(GitFileModes.ensureConfig(git.repository, fs))
            assertFalse(GitFileModes.ensureConfig(git.repository, fs))
            git.add().addFilepattern("gradlew").call()
            assertEquals(FileMode.EXECUTABLE_FILE, modeOf(git.repository, "gradlew"))
        }
    }

    @Test
    fun withoutFixModeIsLost() {
        val dir = tmp.newFolder("repo")
        Git.init().setDirectory(dir).call().use { git ->
            File(dir, "run.sh").apply { writeText("#!/bin/sh\n"); setExecutable(true) }
            git.add().addFilepattern("run.sh").call()
        }
        File(dir, "run.sh").setExecutable(false)
        Git.open(dir, FS.DETECTED).use { git ->
            git.add().addFilepattern("run.sh").call()
            assertEquals(FileMode.REGULAR_FILE, modeOf(git.repository, "run.sh"))
        }
    }

    @Test
    fun setExecutableToggles() {
        val dir = tmp.newFolder("repo")
        Git.init().setDirectory(dir).call().use { git ->
            val f = File(dir, "tool").apply { writeText("x") }
            git.add().addFilepattern("tool").call()
            assertEquals(listOf("tool"), GitFileModes.setExecutable(git.repository, FS.DETECTED, listOf("tool", "missing"), true))
            assertEquals(FileMode.EXECUTABLE_FILE, modeOf(git.repository, "tool"))
            assertTrue(f.canExecute())
            assertEquals(setOf("tool"), GitFileModes.executablePaths(git.repository))
            assertEquals(emptyList<String>(), GitFileModes.setExecutable(git.repository, FS.DETECTED, listOf("tool"), true))
            GitFileModes.setExecutable(git.repository, FS.DETECTED, listOf("tool"), false)
            assertEquals(FileMode.REGULAR_FILE, modeOf(git.repository, "tool"))
            assertFalse(f.canExecute())
        }
    }

    @Test
    fun restoreSetsBitsFromIndex() {
        val dir = tmp.newFolder("repo")
        Git.init().setDirectory(dir).call().use { git ->
            val f = File(dir, "build.sh").apply { writeText("#!/bin/sh\n"); setExecutable(true) }
            git.add().addFilepattern("build.sh").call()
            f.setExecutable(false)
            assertEquals(1, GitFileModes.restore(git.repository, FS.DETECTED))
            assertTrue(f.canExecute())
            assertEquals(0, GitFileModes.restore(git.repository, FS.DETECTED))
            assertEquals(0, GitFileModes.restore(git.repository, GitFileSystems.NoSymlinkFs()))
        }
    }

    @Test
    fun newScriptsMarkedWithoutExec() {
        val dir = tmp.newFolder("repo")
        val fs = GitFileSystems.NoSymlinkFs()
        Git.init().setDirectory(dir).setFs(fs).call().use { git ->
            File(dir, "gradlew").writeText("echo")
            File(dir, "tool").writeText("#!/usr/bin/env python3\n")
            File(dir, "README.md").writeText("# Titel\n")
            val newPaths = listOf("gradlew", "tool", "README.md")
            git.add().addFilepattern(".").call()
            assertEquals(listOf("gradlew", "tool"), GitFileModes.markNewScripts(git.repository, fs, newPaths))
            assertEquals(FileMode.REGULAR_FILE, modeOf(git.repository, "README.md"))
            assertEquals(emptyList<String>(), GitFileModes.markNewScripts(git.repository, FS.DETECTED, newPaths))
        }
    }

    @Test
    fun looksExecutableHeuristics() {
        val d = tmp.newFolder()
        assertTrue(GitFileModes.looksExecutable(File(d, "a.sh").apply { writeText("ls") }))
        assertTrue(GitFileModes.looksExecutable(File(d, "mvnw").apply { writeText("") }))
        assertTrue(GitFileModes.looksExecutable(File(d, "x").apply { writeText("#!/bin/bash") }))
        assertFalse(GitFileModes.looksExecutable(File(d, "x.kt").apply { writeText("# no") }))
        assertFalse(GitFileModes.looksExecutable(File(d, "missing")))
    }
}
