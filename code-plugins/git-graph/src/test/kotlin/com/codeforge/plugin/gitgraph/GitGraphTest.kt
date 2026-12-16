package com.codeforge.plugin.gitgraph

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitGraphTest {
    private fun c(h: String, vararg p: String) = Commit(h.padEnd(8, '0'), p.map { it.padEnd(8, '0') }, "a", 0, emptyList(), h)

    @Test
    fun parsesLog() {
        val s = '\u001f'
        val log = "abcdef1234${s}1111111 2222222${s}Thomas${s}1700000000${s}HEAD -> main, origin/main, tag: v1${s}Merge${s}x\nkaputt"
        val commit = GitGraph.parse(log).single()
        assertEquals(listOf("1111111", "2222222"), commit.parents)
        assertEquals("Merge${s}x", commit.subject)
        assertEquals(
            listOf("main" to RefKind.HEAD, "origin/main" to RefKind.REMOTE, "v1" to RefKind.TAG),
            GitGraph.labels(commit.refs),
        )
    }

    @Test
    fun linearHistoryStaysInOneLane() {
        val rows = GitGraph.layout(listOf(c("c", "b"), c("b", "a"), c("a")))
        assertTrue(rows.all { it.column == 0 })
        assertFalse(rows[0].segments.any { it.top }) // Spitze: keine Linie von oben
        assertTrue(rows[1].segments.contains(Segment(0, 0, top = true)))
        assertTrue(rows[2].segments.none { !it.top }) // Wurzel: keine Linie nach unten
    }

    @Test
    fun mergeAndBranchUseSecondLane() {
        // m = Merge von b (Hauptlinie) und f (Feature); f und b stammen von a.
        val rows = GitGraph.layout(listOf(c("m", "b", "f"), c("f", "a"), c("b", "a"), c("a")))
        assertEquals(listOf(0, 1, 0, 0), rows.map { it.column })
        assertTrue(rows[0].segments.contains(Segment(0, 1, top = false))) // Merge-Linie zur Feature-Spur
        assertTrue(rows[2].segments.contains(Segment(1, 0, top = false))) // Feature-Spur rückt bei b in Spur 0
        assertEquals(2, rows[1].width)
    }

    @Test
    fun refNames() {
        assertTrue(GitRefs.validName("feature/neu-1"))
        listOf("", "-x", "a..b", "a b", "a~1", "a:b", "x.lock", "x/", "a@{1}").forEach { assertFalse(it, GitRefs.validName(it)) }
        assertEquals("'it'\\''s'", Shell.quote("it's"))
    }
}
