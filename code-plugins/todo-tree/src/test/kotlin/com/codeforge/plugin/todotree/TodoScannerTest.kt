package com.codeforge.plugin.todotree

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TodoScannerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val regex = TodoScanner.pattern(TodoSettings.DEFAULT_TAGS)

    @Test
    fun findsTagsInCommentStyles() {
        val text = """
            // TODO: erste Aufgabe
            val todo = "TODO im String ohne Kommentar"
            # FIXME(thomas) kaputt
            /* HACK: Umweg */
             * NOTE Fortsetzung
            <!-- XXX: html -->
            -- BUG: sql
        """.trimIndent()
        val items = TodoScanner.scanText("/p/a.kt", text, regex)
        assertEquals(listOf("TODO", "FIXME", "HACK", "NOTE", "XXX", "BUG"), items.map { it.tag })
        assertEquals("erste Aufgabe", items[0].text)
        assertEquals("kaputt", items[1].text)
        assertEquals("Umweg", items[2].text)
        assertEquals("html", items[4].text)
        assertEquals(listOf(0, 2, 3, 4, 5, 6), items.map { it.line })
    }

    @Test
    fun scanSkipsExcludedAndLargeFiles() {
        val root = tmp.newFolder("p")
        File(root, "src/A.kt").apply { parentFile.mkdirs(); writeText("// TODO a\n") }
        File(root, "build/B.kt").apply { parentFile.mkdirs(); writeText("// TODO b\n") }
        File(root, "big.kt").writeText("// TODO c\n" + "x".repeat(2_000))
        File(root, "image.png").writeText("// TODO d")
        val items = TodoScanner.scan(root, TodoSettings(maxFileBytes = 1_000))
        assertEquals(listOf("a"), items.map { it.text })
    }

    @Test
    fun groupsAndFilters() {
        val items = listOf(
            TodoItem("/p/b/B.kt", 5, "TODO", "zwei"),
            TodoItem("/p/a/A.kt", 9, "FIXME", "eins"),
            TodoItem("/p/a/A.kt", 1, "TODO", "null"),
        )
        val all = TodoGrouping.group(items, "/p", null, "")
        assertEquals(listOf("a/A.kt", "b/B.kt"), all.map { it.first })
        assertEquals(listOf(1, 9), all[0].second.map { it.line })
        assertEquals(1, TodoGrouping.group(items, "/p", "FIXME", "").single().second.size)
        assertEquals("b/B.kt", TodoGrouping.group(items, "/p", null, "zwei").single().first)
    }
}
