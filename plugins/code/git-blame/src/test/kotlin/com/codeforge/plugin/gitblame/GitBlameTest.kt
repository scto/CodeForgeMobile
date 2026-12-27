package com.codeforge.plugin.gitblame

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitBlameTest {

    private val porcelain = """
        0123456789abcdef0123456789abcdef01234567 12 12 1
        author Thomas Schmid
        author-mail <t@example.org>
        author-time 1700000000
        author-tz +0100
        committer Thomas Schmid
        summary feat: Vorschau-Daemon anbinden
        filename app/Main.kt
        	val x = 1
    """.trimIndent()

    @Test
    fun parsesPorcelain() {
        val info = GitBlame.parsePorcelain(porcelain)!!
        assertEquals("Thomas Schmid", info.author)
        assertEquals(1_700_000_000L, info.authorTime)
        assertEquals("feat: Vorschau-Daemon anbinden", info.summary)
        assertNull(GitBlame.parsePorcelain("fatal: not a git repository"))
    }

    @Test
    fun formatsVariants() {
        val info = GitBlame.parsePorcelain(porcelain)!!
        val now = 1_700_000_000L + 3 * 86_400
        assertEquals("Thomas Schmid, vor 3 Tagen · feat: Vorschau-Daemon anbinden", GitBlame.format(info, BlameSettings(), now))
        assertEquals("0123456 · Thomas Schmid, vor 3 Tagen", GitBlame.format(info, BlameSettings(format = "hash"), now))
        assertEquals("Thomas Schmid, 14.11.2023", GitBlame.format(info, BlameSettings(format = "author", relativeDate = false), now))
    }

    @Test
    fun uncommittedLines() {
        val info = BlameInfo("0".repeat(40), "Not Committed Yet", 0, "")
        assertTrue(info.uncommitted)
        assertEquals("Du · noch nicht committet", GitBlame.format(info, BlameSettings(), 0))
        assertNull(GitBlame.format(info, BlameSettings(showUncommitted = false), 0))
    }

    @Test
    fun relativeTimes() {
        assertEquals("gerade eben", GitBlame.relative(5))
        assertEquals("vor 1 Minute", GitBlame.relative(60))
        assertEquals("vor 2 Stunden", GitBlame.relative(7_200))
        assertEquals("vor 1 Jahr", GitBlame.relative(400L * 86_400))
    }
}
