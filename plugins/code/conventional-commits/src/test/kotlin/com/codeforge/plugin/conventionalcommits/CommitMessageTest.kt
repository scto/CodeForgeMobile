package com.codeforge.plugin.conventionalcommits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommitMessageTest {
    @Test
    fun buildsFullMessage() {
        val f = CommitForm("feat", "editor", true, "zeilenhinweise", "Text.\n", "API 7 nötig", "Closes #12\n\nRefs: #3")
        assertEquals(
            "feat(editor)!: zeilenhinweise\n\nText.\n\nBREAKING CHANGE: API 7 nötig\nCloses #12\nRefs: #3\n",
            CommitMessage.build(f),
        )
        assertEquals("fix: x\n", CommitMessage.build(CommitForm("fix", summary = " x ")))
    }

    @Test
    fun reportsProblems() {
        assertTrue("Zusammenfassung fehlt" in CommitMessage.problems(CommitForm()))
        val long = CommitForm(summary = "a".repeat(80))
        assertTrue(CommitMessage.blocking(long).any { it.startsWith("Kopfzeile") })
        val hint = CommitForm(summary = "Großschreibung")
        assertTrue(CommitMessage.blocking(hint).isEmpty() && CommitMessage.problems(hint).size == 1)
        assertTrue(CommitMessage.blocking(CommitForm(scope = "a b", summary = "x.")).size == 2)
    }
}
