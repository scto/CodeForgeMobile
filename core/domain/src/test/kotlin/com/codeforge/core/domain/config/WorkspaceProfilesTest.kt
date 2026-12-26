package com.codeforge.core.domain.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WorkspaceProfilesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun captureMakesPathsRelative() {
        val wb = WorkbenchLayoutConfig(layout = "compact", rail = listOf("files", "git"), hidden = setOf("agent"))
        val p = WorkspaceProfiles.capture("/p", listOf("/p/a.kt", "/other/x.kt", "/p/b/c.kt"), "/p/b/c.kt", wb, "t", "git")
        assertEquals(listOf("a.kt", "b/c.kt"), p.openFiles)
        assertEquals("b/c.kt", p.activeFile)
        assertEquals(listOf("agent"), p.hidden)
        assertEquals("git", p.activeView)
        assertEquals(listOf("/p/a.kt", "/p/b/c.kt"), WorkspaceProfiles.filesToOpen("/p/", p))
        assertEquals(wb, WorkspaceProfiles.workbenchOf(p))
    }

    @Test
    fun renderParseRoundTrip() {
        val file = WorkspaceProfileFile(active = "ui", profiles = mapOf("ui" to WorkspaceProfile(openFiles = listOf("a.kt"))))
        assertEquals(file, WorkspaceProfiles.parse(WorkspaceProfiles.render(file)))
        assertEquals(WorkspaceProfileFile(), WorkspaceProfiles.parse("kaputt"))
        assertTrue(WorkspaceProfiles.summary(file).startsWith("▶ ui"))
    }

    @Test
    fun cleanNameRejectsPaths() {
        assertEquals("Debug", WorkspaceProfiles.cleanName("  Debug "))
        assertNull(WorkspaceProfiles.cleanName("a/b"))
        assertNull(WorkspaceProfiles.cleanName(" "))
    }

    @Test
    fun foldersResolveAndNest() {
        val root = tmp.newFolder("proj")
        val lib = File(root, "lib/sub").apply { mkdirs() }
        val outside = tmp.newFolder("shared")
        val resolved = WorkspaceFolders.resolve(root.path, listOf("lib", outside.path, "missing", ".", "lib/"))
        assertEquals(listOf(File(root, "lib").canonicalFile, outside.canonicalFile), resolved.map { it.canonicalFile })

        File(root, "lib/.codeforge").mkdirs()
        File(root, "lib/.codeforge/workspace.json").writeText("{}")
        File(lib, ".codeforge").mkdirs()
        File(lib, ".codeforge/workspace.json").writeText("{}")
        val files = WorkspaceFolders.folderFiles(root.path, File(lib, "A.kt").path)
        assertEquals(listOf("lib", "sub"), files.map { it.parentFile.parentFile.name })
        assertTrue(WorkspaceFolders.folderFiles(root.path, outside.path).isEmpty())
    }

    @Test
    fun foldersParsedAndMerged() {
        val cfg = IdeConfigParser.parseSettings("""{ "folders": ["lib", { "path": "../shared" }] }""", "ws")
        assertEquals(listOf("lib", "../shared"), cfg.folders)
    }
}
