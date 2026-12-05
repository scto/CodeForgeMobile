package com.codeforge.libs.indexing_impl

import com.codeforge.libs.indexing_api.BufferSource
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectVfsTest {

    private fun project(): File = kotlin.io.path.createTempDirectory("vfs").toFile().also { root ->
        File(root, "src").mkdirs()
        File(root, "src/A.kt").writeText("class A")
        File(root, "bin.dat").writeBytes(byteArrayOf(1, 0, 2))
    }

    @Test fun readsCachesAndInvalidates() = runBlocking {
        val root = project()
        try {
            val vfs = ProjectVfsImpl(ProjectIndexerImpl(), maxCachedChars = 1_000)
            assertEquals(2, vfs.files(root.path).size)
            val a = File(root, "src/A.kt")
            assertEquals("class A", vfs.readText(a.path))
            assertTrue(vfs.cachedCharCount() > 0)
            a.writeText("class A2")
            a.setLastModified(a.lastModified() + 2_000)
            assertEquals("class A2", vfs.readText(a.path))
            assertNull(vfs.readText(File(root, "bin.dat").path))
        } finally { root.deleteRecursively() }
    }

    @Test fun unsavedBufferWins() = runBlocking {
        val root = project()
        try {
            val vfs = ProjectVfsImpl(ProjectIndexerImpl(), maxCachedChars = 1_000)
            val a = File(root, "src/A.kt").absoluteFile.normalize().path
            val handle = vfs.registerBufferSource(BufferSource { if (it == a) "class Dirty" else null })
            assertEquals("class Dirty", vfs.readText(a))
            assertTrue(vfs.hasUnsavedBuffer(a))
            handle.close()
            assertEquals("class A", vfs.readText(a))
        } finally { root.deleteRecursively() }
    }

    @Test fun cacheStaysWithinBudget() {
        val root = project()
        try {
            val vfs = ProjectVfsImpl(ProjectIndexerImpl(), maxCachedChars = 40)
            repeat(10) { i -> File(root, "f$i.txt").writeText("x".repeat(15)) }
            repeat(10) { i -> vfs.readText(File(root, "f$i.txt").path) }
            assertTrue(vfs.cachedCharCount() <= 40)
        } finally { root.deleteRecursively() }
    }
}
