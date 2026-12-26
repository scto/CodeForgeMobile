package com.codeforge.feature.welcome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class WelcomeWorkspacesTest {
    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun scanRenameDuplicate() {
        val dir = tmp.newFolder("ws")
        val a = tmp.newFolder("a")
        val file = File(dir, "team.cfm-workspace").apply { writeText("""{ "folders": ["${a.path}", "../b"] }""") }
        File(dir, "notes.txt").writeText("x")
        val list = WelcomeWorkspaces.scan(dir)
        assertEquals(listOf("team"), list.map { it.name })
        assertEquals(2, list.single().moduleCount)
        assertTrue(WelcomeWorkspaces.isWorkspace(list.single()))

        assertEquals("team-kopie", WelcomeWorkspaces.copyName(file))
        val copy = WelcomeWorkspaces.duplicate(file, "team-kopie")!!
        assertTrue(copy.isFile)
        assertNull(WelcomeWorkspaces.rename(file, "team-kopie")) // vergeben
        assertNull(WelcomeWorkspaces.fileFor(dir, "../x"))
        val renamed = WelcomeWorkspaces.rename(file, "neu.cfm-workspace")!!
        assertEquals("neu.cfm-workspace", renamed.name)
    }
}
