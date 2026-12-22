package com.codeforge.feature.welcome

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectTrashTest {

    @Test
    fun movesOutOfListAndDeletes(): Unit = runBlocking {
        val root = Files.createTempDirectory("cfm-root").toFile()
        val project = File(root, "demo").apply { mkdirs() }
        repeat(20) { i -> File(project, "src/m$i").apply { mkdirs() }.resolve("A.kt").writeText("x") }

        assertTrue(ProjectTrash.delete(root, project))
        assertFalse(project.exists())
        assertTrue(ProjectDiscovery.scan(root).none { it.name == "demo" })

        val done = withTimeout(10_000) { ProjectTrash.deletions.first { list -> list.any { it.name == "demo" && it.done } } }
        val job = done.first { it.name == "demo" }
        assertFalse(job.failed)
        assertTrue(job.deleted >= 40)
        assertTrue(File(root, ".cfm/trash").listFiles().orEmpty().isEmpty())
        root.deleteRecursively()
    }

    @Test
    fun refusesOutsideRoot() {
        val root = Files.createTempDirectory("cfm-root").toFile()
        val other = Files.createTempDirectory("cfm-other").toFile()
        assertFalse(ProjectTrash.delete(root, other))
        assertTrue(other.exists())
        root.deleteRecursively()
        other.deleteRecursively()
    }
}
