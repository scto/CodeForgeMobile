package com.codeforge.libs.terminal_engine

import com.codeforge.core.domain.model.AptSource
import com.codeforge.core.domain.model.AptSources
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TermuxAptSourceRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun repo(dir: File) = TermuxAptSourceRepository { dir }

    @Test
    fun `list add rename delete`() = runBlocking {
        val dir = tmp.newFolder("apt")
        File(dir, "sources.list").writeText("deb ${AptSources.MAIN_URL} stable main\n")
        File(dir, "sources.list.d").mkdirs()
        File(dir, "sources.list.d/foreign.list").writeText("deb https://e.org/x stable main contrib\n")
        File(dir, "sources.list.d/ignored.txt").writeText("deb https://e.org/y ./\n")
        val r = repo(dir)

        assertEquals(listOf("main", "foreign"), r.list().getOrThrow().map { it.id })

        val extras = AptSources.presets.first()
        r.save(extras).getOrThrow()
        assertTrue(File(dir, "sources.list.d/codeforge-extras.list").readText().contains("apt-extras ./"))
        assertEquals(extras, r.list().getOrThrow().single { it.id == extras.id })

        r.save(extras.copy(id = "renamed", name = "Umbenannt", enabled = false), previousId = extras.id).getOrThrow()
        assertFalse(File(dir, "sources.list.d/codeforge-extras.list").exists())
        val renamed = r.list().getOrThrow().single { it.id == "renamed" }
        assertFalse(renamed.enabled)
        assertEquals("Umbenannt", renamed.name)

        r.delete("renamed").getOrThrow()
        assertEquals(listOf("main", "foreign"), r.list().getOrThrow().map { it.id })
        assertTrue(r.delete(AptSources.MAIN_ID).isFailure)
        assertTrue(r.delete("../sources").isFailure)
    }

    @Test
    fun `main can be edited`() = runBlocking {
        val dir = tmp.newFolder("apt")
        val r = repo(dir)
        assertFalse(r.list().getOrThrow().single().enabled) // keine sources.list: Haupt-Repo als ausgeschaltet
        r.save(AptSources.main.copy(components = listOf("main", "extras"))).getOrThrow()
        assertTrue(File(dir, "sources.list").readText().contains("stable main extras"))
        r.save(AptSources.main.copy(enabled = false)).getOrThrow()
        assertTrue(File(dir, "sources.list").readText().contains("# deb "))
        assertTrue(r.save(AptSource("x y", "X", "https://e.org")).isFailure)
    }
}
