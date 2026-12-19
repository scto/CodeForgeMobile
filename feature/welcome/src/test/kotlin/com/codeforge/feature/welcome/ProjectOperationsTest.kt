// Modul: :feature:welcome
package com.codeforge.feature.welcome

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectOperationsTest {
    private val root: File = Files.createTempDirectory("cfroot").toFile()

    private fun project(name: String): File = File(root, name).apply {
        File(this, "app/src/Main.kt").apply { parentFile.mkdirs() }.writeText("fun main() {}")
        File(this, "build/out.bin").apply { parentFile.mkdirs() }.writeText("x")
        File(this, ".git/HEAD").apply { parentFile.mkdirs() }.writeText("ref: refs/heads/main")
    }

    @Test
    fun validatesNames() {
        assertTrue(ProjectOperations.isValidName("MyApp 2"))
        assertFalse(ProjectOperations.isValidName(""))
        assertFalse(ProjectOperations.isValidName(".hidden"))
        assertFalse(ProjectOperations.isValidName("a/b"))
        assertFalse(ProjectOperations.isValidName("x".repeat(81)))
    }

    @Test
    fun renamesInsideRoot() {
        val p = project("Alpha")
        val renamed = ProjectOperations.rename(root, p, "Beta")
        assertEquals(File(root, "Beta"), renamed)
        assertTrue(File(root, "Beta/app/src/Main.kt").isFile)
        assertFalse(p.exists())
    }

    @Test
    fun renameRefusesTakenName() {
        val p = project("Alpha")
        project("Beta")
        assertNull(ProjectOperations.rename(root, p, "Beta"))
        assertTrue(p.exists())
    }

    @Test
    fun duplicateSkipsBuild() {
        val p = project("Alpha")
        val copy = ProjectOperations.duplicate(root, p, ProjectOperations.copyName(root, "Alpha"))!!
        assertEquals("Alpha-kopie", copy.name)
        assertTrue(File(copy, "app/src/Main.kt").isFile)
        assertTrue(File(copy, ".git/HEAD").isFile)
        assertFalse(File(copy, "build").exists())
        assertEquals("Alpha-kopie-2", ProjectOperations.copyName(root, "Alpha"))
    }

    @Test
    fun refusesOutsideRoot() {
        val outside = Files.createTempDirectory("cfout").toFile()
        assertNull(ProjectOperations.rename(root, outside, "X"))
        assertNull(ProjectOperations.duplicate(root, outside, "X"))
    }
}
