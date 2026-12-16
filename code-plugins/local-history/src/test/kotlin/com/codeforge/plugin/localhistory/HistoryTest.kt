package com.codeforge.plugin.localhistory

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryTest {
    private val base = Files.createTempDirectory("lh").toFile()
    private val store = HistoryStore(base)
    private val limits = HistoryLimits(maxEntries = 3, maxAgeDays = 1, maxFileBytes = 100)

    @Test
    fun recordsOnlyChangesAndPrunes() {
        assertNotNull(store.record("src/A.kt", "a", 1_000, limits))
        assertNull(store.record("src/A.kt", "a", 2_000, limits)) // gleicher Inhalt
        store.record("src/A.kt", "b", 3_000, limits)
        store.record("src/A.kt", "c", 4_000, limits)
        store.record("src/A.kt", "d", 5_000, limits)
        val entries = store.entries("src/A.kt")
        assertEquals(listOf(5_000L, 4_000L, 3_000L), entries.map { it.timestamp })
        assertEquals("d", store.read(entries.first()))
    }

    @Test
    fun dropsOldEntriesButKeepsNewest() {
        store.record("x.txt", "1", 0, limits)
        store.record("x.txt", "2", 2 * 86_400_000L, limits)
        assertEquals(1, store.entries("x.txt").size)
    }

    @Test
    fun rejectsEscapesAndLargeFiles() {
        assertNull(store.record("../evil", "x", 1, limits))
        assertNull(store.record("big.txt", "x".repeat(200), 1, limits))
        assertTrue(store.entries("../evil").isEmpty())
    }

    @Test
    fun clearRemovesEntries() {
        store.record("y.txt", "1", 1, limits)
        store.clear("y.txt")
        assertTrue(store.entries("y.txt").isEmpty())
    }

    @Test
    fun diffFindsChangesAndCollapsesContext() {
        val old = (1..20).joinToString("\n") { "z$it" }
        val new = old.replace("z10", "neu").plus("\nende")
        val d = LineDiff.diff(old, new, context = 1)
        assertEquals(2, d.added)
        assertEquals(1, d.removed)
        assertEquals(DiffKind.SKIPPED, d.lines.first().kind)
        assertEquals("8", d.lines.first().text)
        assertTrue(d.lines.any { it.kind == DiffKind.REMOVED && it.text == "z10" && it.oldLine == 10 })
        assertTrue(d.lines.any { it.kind == DiffKind.ADDED && it.text == "ende" && it.newLine == 21 })
        assertTrue(LineDiff.diff("a\nb", "a\nb").unchanged)
    }

    @Test
    fun formatting() {
        assertEquals("gerade eben", HistoryFormat.relative(1_000, 30_000))
        assertEquals("vor 5 Min.", HistoryFormat.relative(0, 5 * 60_000L))
        assertEquals("vor 3 Std.", HistoryFormat.relative(0, 3 * 3_600_000L))
        assertEquals("812 B", HistoryFormat.size(812))
        assertEquals("2,4 KB", HistoryFormat.size(2_458))
        assertTrue(HistoryStore.projectKey("/data/My App").startsWith("My_App-"))
    }
}
