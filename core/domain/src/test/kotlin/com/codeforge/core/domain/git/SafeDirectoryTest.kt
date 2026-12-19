package com.codeforge.core.domain.git

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeDirectoryTest {

    private val project = "/data/projects/app"
    private val allExist: (String) -> Boolean = { true }

    // `;` = Zeilenumbruch, `|` = Tab, `'` = `"`
    private fun gitConfig(text: String): String = text.replace(';', '\n').replace('|', '\t').replace('\'', '"') + "\n"

    @Test
    fun addsEntryToEmptyConfig() {
        val plan = SafeDirectory.plan(emptyList(), project, allExist)

        assertTrue(plan.add)
        assertEquals(emptyList<String>(), plan.remove)
        assertEquals(
            gitConfig("[safe];|directory = '/data/projects/app'"),
            SafeDirectory.rewrite("", plan, project)
        )
    }

    @Test
    fun keepsCorrectEntry() {
        val plan = SafeDirectory.plan(listOf(project), project, allExist)

        assertFalse(plan.changed)
    }

    @Test
    fun leavesWildcardAlone() {
        val plan = SafeDirectory.plan(listOf("*"), project, allExist)

        assertFalse(plan.changed)
    }

    @Test
    fun correctsTrailingSlash() {
        val text = gitConfig("[safe];|directory = '/data/projects/app/'")
        val plan = SafeDirectory.plan(SafeDirectory.entries(text), project, allExist)

        assertTrue(plan.add)
        assertEquals(listOf("/data/projects/app/"), plan.remove)
        assertEquals(
            gitConfig("[safe];|directory = '/data/projects/app'"),
            SafeDirectory.rewrite(text, plan, project)
        )
    }

    @Test
    fun collapsesDuplicates() {
        val text = gitConfig("[safe];|directory = '/data/projects/app';|directory = '/data/projects/app'")
        val plan = SafeDirectory.plan(SafeDirectory.entries(text), project, allExist)

        assertTrue(plan.add)
        assertEquals(
            gitConfig("[safe];|directory = '/data/projects/app'"),
            SafeDirectory.rewrite(text, plan, project)
        )
    }

    @Test
    fun removesStaleSibling() {
        val entries = listOf("/old/place/app", project)
        val plan = SafeDirectory.plan(entries, project) { it != "/old/place/app" }

        assertFalse(plan.add)
        assertEquals(listOf("/old/place/app"), plan.remove)
    }

    @Test
    fun keepsOtherSections() {
        val text = gitConfig("[user];|name = Thomas;[safe];|directory = '/other/repo'")
        val plan = SafeDirectory.plan(SafeDirectory.entries(text), project, allExist)

        assertEquals(
            gitConfig("[user];|name = Thomas;[safe];|directory = '/other/repo';|directory = '/data/projects/app'"),
            SafeDirectory.rewrite(text, plan, project)
        )
    }

    @Test
    fun readsOnlySafeSection() {
        val text = gitConfig("""[core];|directory = '/nope';[safe];|directory = '/x\\y'""")

        assertEquals(listOf("/x\\y"), SafeDirectory.entries(text))
    }
}
