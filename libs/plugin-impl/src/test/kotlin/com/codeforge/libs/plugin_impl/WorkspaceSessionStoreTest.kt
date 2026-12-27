package com.codeforge.libs.plugin_impl

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkspaceSessionStoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun folderReadsExtraFolders() {
        val root = tmp.newFolder("app")
        val lib = tmp.newFolder("lib")
        File(root, ".codeforge").mkdirs()
        File(root, ".codeforge/workspace.json").writeText("""{ "folders": ["../lib"] }""")
        val store = WorkspaceSessionStore(tmp.newFolder("home"))
        val s = store.sessionFor(root.path)!!
        assertNull(s.file)
        assertEquals(listOf(root.canonicalPath, lib.canonicalPath), s.folders.map { File(it.path).canonicalPath })
        assertEquals(File(root, ".cfm"), store.stateDir(s))
    }

    @Test
    fun createAddRemoveAndReopen() = runBlocking {
        val home = tmp.newFolder("home")
        val a = tmp.newFolder("a")
        val b = tmp.newFolder("b")
        val store = WorkspaceSessionStore(home)
        val file = File(store.defaultDirectory, "team").path
        val s = store.createWorkspace(file, listOf(a.path)).getOrThrow()
        assertTrue(s.file!!.endsWith("team.cfm-workspace"))
        assertEquals(a.absolutePath, s.primary)

        store.addFolder(b.path).getOrThrow()
        assertTrue(store.removeFolder(a.path).isFailure) // Hauptordner bleibt
        val fresh = WorkspaceSessionStore(home)
        val reopened = fresh.openWorkspace(s.file!!).getOrThrow()
        assertEquals(listOf(a.absolutePath, b.absolutePath), reopened.folders.map { it.path })
        // Gleicher Hauptordner → derselbe Workspace; anderer Ordner → Ordner-Workspace.
        assertEquals(reopened.file, fresh.sessionFor(a.path)!!.file)
        assertNull(fresh.sessionFor(b.path)!!.file)
        assertTrue(fresh.stateDir(reopened).path.contains("workspaceStorage"))
    }

    @Test
    fun saveAsKeepsFolders() = runBlocking {
        val home = tmp.newFolder("home")
        val root = tmp.newFolder("p")
        val store = WorkspaceSessionStore(home)
        store.openFolder(root.path)
        val s = store.saveAs(File(home, "x/mein").path).getOrThrow()
        assertEquals(root.absolutePath, s.primary)
        assertTrue(File(s.file!!).isFile)
    }

    @Test
    fun deletedFileFallsBackToFolder() = runBlocking {
        val a = tmp.newFolder("solo")
        val store = WorkspaceSessionStore(tmp.newFolder("home2"))
        val s = store.createWorkspace(File(store.defaultDirectory, "gone").path, listOf(a.path)).getOrThrow()
        File(s.file!!).delete()
        val after = store.sessionFor(a.path)!!
        assertNull(after.file)
        assertEquals(a.absolutePath, after.primary)
    }
}
