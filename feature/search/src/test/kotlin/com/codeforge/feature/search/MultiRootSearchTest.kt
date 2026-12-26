package com.codeforge.feature.search

import com.codeforge.libs.code_tools.search.FileMatches
import com.codeforge.libs.code_tools.search.ProjectReplaceResult
import com.codeforge.libs.code_tools.search.ProjectSearchResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiRootSearchTest {
    @Test
    fun mergesRoots() {
        val a = ProjectSearchResult(listOf(FileMatches("/a/x.kt", "x.kt", emptyList())), 2, 10, false)
        val b = ProjectSearchResult(listOf(FileMatches("/b/y.kt", "src/y.kt", emptyList())), 3, 5, true)
        val r = MultiRootSearch.merge(a, listOf("lib" to b))
        assertEquals(listOf("x.kt", "lib/src/y.kt"), r.files.map { it.relativePath })
        assertEquals(5, r.totalMatches)
        assertEquals(15, r.filesScanned)
        assertTrue(r.truncated)
        val rep = MultiRootSearch.merge(listOf(ProjectReplaceResult(listOf("a"), 1, emptyList()), ProjectReplaceResult(listOf("b"), 2, listOf("c"))))
        assertEquals(3, rep.replacements)
        assertEquals(listOf("a", "b"), rep.changedFiles)
    }
}
