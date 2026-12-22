package com.codeforge.plugin.gitlens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitLensTest {

    private val porcelain = """
        3f2a9c1d8e7b6a5f4e3d2c1b0a9f8e7d6c5b4a39 12 12 1
        author Anna Muster
        author-mail <anna@example.org>
        author-time 1700000000
        author-tz +0100
        summary Parser robuster machen
        previous 1111111111111111111111111111111111111111 src/Main.kt
        filename src/Main.kt
        	val x = 1
    """.trimIndent()

    @Test
    fun parsesBlame() {
        val b = GitLens.parseBlame(porcelain)!!
        assertEquals("Anna Muster", b.author)
        assertEquals("anna@example.org", b.authorMail)
        assertEquals("3f2a9c1", b.short)
        assertEquals("1111111", b.previous!!.take(7))
    }

    @Test
    fun formatsWithYou() {
        val b = GitLens.parseBlame(porcelain)!!
        val text = GitLens.format(b, GitLensSettings(), nowSeconds = 1_700_000_000L + 3 * 86_400L, me = "Anna Muster")
        assertEquals("Du, vor 3 Tagen • Parser robuster machen", text)
    }

    @Test
    fun uncommittedHidden() {
        val b = LineBlame("0000000000000000000000000000000000000000", "Not Committed Yet", "", 0, "")
        assertNull(GitLens.format(b, GitLensSettings(showUncommitted = false), 0))
        assertEquals("Du • Noch nicht committet", GitLens.format(b, GitLensSettings(), 0))
    }

    @Test
    fun parsesChanges() {
        val diff = """
            @@ -3,0 +4,2 @@
            @@ -10,2 +12,2 @@
            @@ -20,3 +21,0 @@
        """.trimIndent()
        val changes = GitLens.parseChanges(diff)
        assertEquals(
            listOf(
                Change(3, 2, Change.Kind.ADDED),
                Change(11, 2, Change.Kind.MODIFIED),
                Change(21, 0, Change.Kind.DELETED),
            ),
            changes,
        )
    }

    @Test
    fun decoratesChangedLines() {
        val text = "a\nbb\nccc\n"
        val d = GitLens.decorations(text, listOf(Change(1, 2, Change.Kind.ADDED)))
        assertEquals(1, d.size)
        assertEquals(2, d.single().start)
        assertEquals(8, d.single().end)
    }

    @Test
    fun parsesLog() {
        val out = "\u001Eabc123\u001Fabc\u001FAnna\u001F1700000000\u001FErster Commit\n\nsrc/A.kt\n"
        val c = GitLens.parseLog(out).single()
        assertEquals("abc", c.short)
        assertEquals("src/A.kt", c.path)
    }

    @Test
    fun hoverContainsMessageAndHash() {
        val b = GitLens.parseBlame(porcelain)!!
        val hover = GitLens.hoverText(b, "Parser robuster machen\n\nDetails.", 1_700_000_000L + 60)
        assertTrue(hover.contains("**Anna Muster**"))
        assertTrue(hover.contains("Details."))
        assertTrue(hover.contains("`3f2a9c1`"))
    }

    @Test
    fun quotesShell() {
        assertEquals("'it'\\''s.kt'", GitLens.quote("it's.kt"))
    }
}
