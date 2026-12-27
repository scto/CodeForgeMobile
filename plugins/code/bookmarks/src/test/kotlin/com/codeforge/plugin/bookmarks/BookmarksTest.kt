package com.codeforge.plugin.bookmarks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarksTest {
    private val a = Bookmark("a.kt", 3, "fun a()")
    private val b = Bookmark("b.kt", 1, "val b = 1")

    @Test
    fun encodeDecodeRoundTrip() {
        val list = listOf(b, a, Bookmark("c.kt", 0, "x\ty"))
        val decoded = Bookmarks.decode(Bookmarks.encode(list))
        assertEquals(listOf(a, b, Bookmark("c.kt", 0, "x y")), decoded)
        assertEquals(listOf(a), Bookmarks.decode("a.kt\t3\tfun a()\nkaputt\n\t1\tx\nb.kt\t-1\ty"))
    }

    @Test
    fun toggleAddsAndRemoves() {
        val added = Bookmarks.toggle(listOf(b), "a.kt", 3, "fun a()")
        assertEquals(listOf(a, b), added)
        assertEquals(listOf(b), Bookmarks.toggle(added, "a.kt", 3, "egal"))
    }

    @Test
    fun neighbourWrapsAcrossFiles() {
        val list = listOf(a, b, Bookmark("a.kt", 10, "z"))
        assertEquals(Bookmark("a.kt", 10, "z"), Bookmarks.neighbour(list, "a.kt", 3, forward = true))
        assertEquals(b, Bookmarks.neighbour(list, "a.kt", 10, forward = true))
        assertEquals(a, Bookmarks.neighbour(list, "b.kt", 1, forward = true))
        assertEquals(b, Bookmarks.neighbour(list, "a.kt", 3, forward = false))
        assertNull(Bookmarks.neighbour(emptyList(), null, 0, forward = true))
    }

    @Test
    fun relocateFollowsMovedLines() {
        val lines = listOf("package x", "", "import y", "", "    fun a()", "}")
        val moved = Bookmarks.relocate(listOf(a.copy(text = "    fun a()"), b), "a.kt", lines)
        assertEquals(4, moved.first { it.relativePath == "a.kt" }.line)
        assertEquals(b, moved.first { it.relativePath == "b.kt" })
        val clamped = Bookmarks.relocate(listOf(Bookmark("a.kt", 99, "weg")), "a.kt", lines)
        assertEquals(5, clamped.single().line)
        assertTrue(Bookmarks.relocate(listOf(a), "a.kt", emptyList()) == listOf(a))
    }
}
