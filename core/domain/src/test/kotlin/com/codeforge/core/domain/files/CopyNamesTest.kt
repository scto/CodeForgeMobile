package com.codeforge.core.domain.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopyNamesTest {
    @Test
    fun freeNameStays() = assertEquals("a.txt", CopyNames.unique("a.txt") { false })

    @Test
    fun counterBeforeExtension() {
        val taken = setOf("a.txt", "a (1).txt")
        assertEquals("a (2).txt", CopyNames.unique("a.txt") { it in taken })
    }

    @Test
    fun hiddenFileAndFolder() {
        assertEquals(".gitignore (1)", CopyNames.unique(".gitignore") { it == ".gitignore" })
        assertEquals("src (1)", CopyNames.unique("src") { it == "src" })
    }

    @Test
    fun insideCheck() {
        assertTrue(CopyNames.isInside("/p/src/sub", "/p/src"))
        assertTrue(CopyNames.isInside("/p/src", "/p/src/"))
        assertFalse(CopyNames.isInside("/p/src2", "/p/src"))
    }
}
