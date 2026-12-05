package com.codeforge.libs.indexing_impl

import com.codeforge.libs.indexing_api.FileNameMatcher
import com.codeforge.libs.indexing_api.moduleFor
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IncrementalIndexUpdateTest {

    private fun write(root: File, rel: String, text: String = "") =
        File(root, rel).apply { parentFile?.mkdirs(); writeText(text) }

    private fun project(): File {
        val root = kotlin.io.path.createTempDirectory("inc").toFile()
        write(root, "settings.gradle.kts", SETTINGS_APP)
        write(root, "app/build.gradle.kts")
        write(root, "app/src/main/kotlin/A.kt", "class A")
        return root
    }

    @Test fun addsModifiesAndRemovesFiles() {
        val root = project()
        try {
            val index = ProjectIndexBuilder.build(root.path)
            val b = write(root, "app/src/main/kotlin/B.kt", "class B")
            val a = File(root, "app/src/main/kotlin/A.kt").apply { writeText("class A { val x = 1 }") }
            val r1 = IncrementalIndexUpdate.apply(index, listOf(b.path, a.path))
            assertEquals(listOf(b.path), r1.change.added)
            assertEquals(listOf(a.path), r1.change.modified)
            assertFalse(r1.change.structureChanged)

            a.delete()
            val r2 = IncrementalIndexUpdate.apply(r1.index, listOf(a.path))
            assertEquals(listOf(a.path), r2.change.removed)
            assertTrue(r2.index.files.none { it.path == a.path })
        } finally { root.deleteRecursively() }
    }

    @Test fun newModuleIsStructural() {
        val root = project()
        try {
            val index = ProjectIndexBuilder.build(root.path)
            write(root, "lib/build.gradle.kts")
            write(root, "lib/src/main/kotlin/L.kt")
            File(root, "settings.gradle.kts").writeText(SETTINGS_APP_LIB)
            val r = IncrementalIndexUpdate.apply(index, listOf(File(root, "lib").path, File(root, "settings.gradle.kts").path))
            assertTrue(r.change.structureChanged)
            assertEquals(listOf(":", ":app", ":lib"), r.index.modules.map { it.gradlePath })
            assertEquals(":lib", r.index.moduleFor(File(root, "lib/src/main/kotlin/L.kt").path)?.gradlePath)
        } finally { root.deleteRecursively() }
    }

    @Test fun ignoredDirectoriesAreSkipped() {
        val root = project()
        try {
            val index = ProjectIndexBuilder.build(root.path)
            val out = write(root, "app/build/tmp/X.kt")
            val r = IncrementalIndexUpdate.apply(index, listOf(out.path))
            assertTrue(r.change.isEmpty)
        } finally { root.deleteRecursively() }
    }

    @Test fun indexerAppliesUpdates() = runBlocking {
        val root = project()
        try {
            val indexer = ProjectIndexerImpl(Dispatchers.IO, null, null, CoroutineScope(SupervisorJob() + Dispatchers.IO))
            indexer.index(root.path).getOrThrow()
            val c = write(root, "app/src/main/kotlin/C.kt")
            val updated = indexer.update(root.path, listOf(c.path))
            assertNotNull(updated)
            assertTrue(indexer.cached(root.path)!!.files.any { it.path == c.path })
            // Cache bleibt ohne Beobachtung gültig – kein neuer Vollscan.
            assertEquals(updated, indexer.index(root.path).getOrThrow())
        } finally { root.deleteRecursively() }
    }

    @Test fun watcherEventsReachIndex() = runBlocking {
        val root = project()
        try {
            var emit: ((String) -> Unit)? = null
            val factory = ProjectWatcherFactory { _, onChange -> emit = onChange; java.io.Closeable { } }
            val indexer = ProjectIndexerImpl(Dispatchers.IO, factory, null, CoroutineScope(SupervisorJob() + Dispatchers.IO), batchDelayMillis = 10)
            indexer.index(root.path).getOrThrow()
            val d = write(root, "app/src/main/kotlin/D.kt")
            val change = async { withTimeout(5_000) { indexer.changes(root.path).first() } }
            delay(50)
            emit!!(d.path)
            assertEquals(listOf(d.path), change.await().added)
        } finally { root.deleteRecursively() }
    }

    @Test fun fuzzyFileSearch() {
        val root = project()
        try {
            write(root, "app/src/main/kotlin/MainActivity.kt")
            write(root, "app/src/main/kotlin/ui/MainScreen.kt")
            write(root, "app/src/main/res/layout/activity_main.xml")
            val index = ProjectIndexBuilder.build(root.path)
            val hits = FileNameMatcher.search(index.files, "mainact")
            assertEquals("MainActivity.kt", hits.first().file.name)
            assertEquals("MainScreen.kt", FileNameMatcher.search(index.files, "MaSc").first().file.name)
            assertTrue(FileNameMatcher.search(index.files, "zzz").isEmpty())
        } finally { root.deleteRecursively() }
    }

    private companion object {
        val SETTINGS_APP = """
            rootProject.name = "P"
            include(":app")
        """.trimIndent()
        val SETTINGS_APP_LIB = """
            rootProject.name = "P"
            include(":app", ":lib")
        """.trimIndent()
    }
}
