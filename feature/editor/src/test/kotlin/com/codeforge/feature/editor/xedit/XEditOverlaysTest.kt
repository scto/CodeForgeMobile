// Modul: :feature:editor
package com.codeforge.feature.editor.xedit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XEditOverlaysTest {
    private val code = """
        class A {
            fun b() {
                if (x) {
                    call("(")
                }
            }
        }
    """.trimIndent().lines()

    @Test
    fun bracketsGetDepth() {
        val (marks, end) = RainbowBrackets.scan("""f(a[1], { "(" }) // )""", 0)
        assertEquals(listOf(0, 1, 1, 1, 1, 0), marks.map { it.depth })
        assertEquals(listOf(1, 3, 5, 8, 14, 15), marks.map { it.column })
        assertEquals(0, end)
    }

    @Test
    fun depthCacheFollowsLines() {
        val cache = BracketDepthCache()
        assertEquals(3, cache.depthAt(3) { code[it - 1] })
        assertEquals(3, cache.depthAt(4) { code[it - 1] })
        assertEquals(2, cache.depthAt(5) { code[it - 1] })
        cache.invalidateFrom(1)
        assertEquals(2, cache.depthAt(2) { code[it - 1] })
        assertNull(BracketDepthCache(maxCatchUp = 1).depthAt(5) { code[it - 1] })
    }

    @Test
    fun stickyHeadersByIndent() {
        assertEquals(listOf(1, 2, 3), StickyScopes.headers(4, 3, 4, emptyList()) { code[it - 1] })
        assertEquals(listOf(2, 3), StickyScopes.headers(4, 2, 4, emptyList()) { code[it - 1] })
        assertEquals(emptyList<Int>(), StickyScopes.headers(1, 3, 4, emptyList()) { code[it - 1] })
    }

    @Test
    fun stickyHeadersFromServerRanges() {
        val ranges = listOf(1..7, 2..6, 3..5)
        assertEquals(listOf(1, 2), StickyScopes.headers(3, 3, 4, ranges) { code[it - 1] })
    }

    @Test
    fun foldingLargestPerLine() {
        val folds = XEditFolding.byStart(listOf(2..6, 2..4, 1..7))
        assertEquals(listOf(1 to 7, 2 to 6), folds.map { it.startLine to it.endLine })
    }
}
