package com.codeforge.core.domain.workspace

import com.codeforge.core.domain.config.IdeConfigParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class CfmWorkspaceFileTest {
    private val file = File("/ws/team/app.cfm-workspace")

    @Test
    fun foldersResolveRelativeToFile() {
        val text = """
            // Kommentar
            { "folders": [ { "path": "." }, "../shared", { "path": "/abs/lib", "name": "Bibliothek" } ], }
        """.trimIndent()
        val folders = CfmWorkspaceFile.folders(text, file)
        assertEquals(listOf("/ws/team", "/ws/shared", "/abs/lib"), folders.map { it.path })
        assertEquals("Bibliothek", folders[2].label)
        assertEquals("shared", folders[1].label)
    }

    @Test
    fun renderRoundTrip() {
        val refs = listOf(WorkspaceFolderRef("/ws/team/app"), WorkspaceFolderRef("/other/lib", "Lib"))
        val text = CfmWorkspaceFile.render(refs, file)
        assertEquals(refs, CfmWorkspaceFile.folders(text, file))
        // Gleiche Abschnitte wie workspace.json: der Parser liest die Datei als Workspace-Einstellungen.
        assertEquals(listOf("app", "/other/lib"), IdeConfigParser.parseSettings(text, "ws").folders)
    }

    @Test
    fun sessionBasics() {
        val s = WorkspaceSession(file.path, listOf(WorkspaceFolderRef("/ws/team/app"), WorkspaceFolderRef("/ws/team/app/sub")))
        assertEquals("app", s.name)
        assertEquals("/ws/team/app/sub", s.rootOf("/ws/team/app/sub/A.kt")?.path)
        assertEquals("/ws/team/app", s.rootOf("/ws/team/app/B.kt")?.path)
        assertNull(s.rootOf("/elsewhere/C.kt"))
        assertEquals(".", CfmWorkspaceFile.relativize("/ws/team", File("/ws/team")))
        assertEquals("/x/y", CfmWorkspaceFile.relativize("/x/y", File("/ws/team")))
    }
}
