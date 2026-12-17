package com.codeforge.plugin.regextester

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegexEvalTest {
    @Test
    fun `finds hits with named groups`() {
        val e = RegexEval.evaluate("""(?<key>\w+)=(\d+)""", emptySet(), "a=1, bb=22", "$2:\${key}")
        assertEquals(2, e.hits.size)
        assertEquals(Group(1, "key", "bb", 5, 7), e.hits[1].groups[1])
        assertEquals("1:a, 22:bb", e.replaced)
    }

    @Test
    fun `reports invalid pattern`() {
        assertNotNull(RegexEval.evaluate("(a", emptySet(), "a").error)
    }

    @Test
    fun `honours flags`() {
        assertEquals(2, RegexEval.evaluate("^x", setOf(Flag.MULTILINE, Flag.IGNORE_CASE), "x\nX").hits.size)
        assertEquals(1, RegexEval.evaluate("^x", emptySet(), "x\nX").hits.size)
    }

    @Test
    fun `stops catastrophic backtracking`() {
        val e = RegexEval.evaluate("(a|b)+c", emptySet(), "ab".repeat(5_000), timeoutMs = -1)
        assertTrue(e.error.orEmpty().startsWith("Abgebrochen"))
    }

    @Test
    fun `group numbering skips non capturing`() {
        assertEquals(mapOf(2 to "y"), RegexEval.groupNames("""(?:a)(b)[(](?<y>c)\("""))
    }

    @Test
    fun `code snippets`() {
        assertEquals("val regex = Regex(\"\"\"\\d+\"\"\", RegexOption.IGNORE_CASE)", CodeSnippets.code("\\d+", setOf(Flag.IGNORE_CASE), Lang.KOTLIN))
        assertEquals("Pattern pattern = Pattern.compile(\"\\\\d+\");", CodeSnippets.code("\\d+", emptySet(), Lang.JAVA))
        assertEquals("const regex = /a\\/b/gm;", CodeSnippets.code("a/b", setOf(Flag.MULTILINE), Lang.JS))
        assertEquals("final regex = RegExp(r'\\d', dotAll: true);", CodeSnippets.code("\\d", setOf(Flag.DOT_ALL), Lang.DART))
    }
}
