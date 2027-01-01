package com.codeforge.core.domain.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookmarkFileTest {

    @Test
    fun roundTripSortsAndDropsEmpty() {
        val text = BookmarkFile.render(mapOf("b.kt" to listOf(9, 2, 2), "a.kt" to listOf(0), "c.kt" to emptyList()))
        assertEquals(mapOf("a.kt" to listOf(0), "b.kt" to listOf(2, 9)), BookmarkFile.parse(text))
    }

    @Test
    fun brokenContentGivesEmptyMap() {
        assertTrue(BookmarkFile.parse("{kaputt").isEmpty())
        assertTrue(BookmarkFile.parse("""{"files":{"a.kt":["x",-1]}}""").isEmpty())
    }

    @Test
    fun relativePathOnlyInsideProject() {
        assertEquals("app/Main.kt", BookmarkFile.relativePath("/p/", "/p/app/Main.kt"))
        assertNull(BookmarkFile.relativePath("/p", "/other/Main.kt"))
        assertNull(BookmarkFile.relativePath("/p", "/pp/Main.kt"))
    }
}
