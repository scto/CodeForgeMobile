package com.codeforge.plugin.gitfilehistory

import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryTest {
    @Test
    fun parsesLogWithRenames() {
        val out = "\u001Eabc123\u001Fabc\u001FAnn\u001F1700000000\u001FRename\n\napp/New.kt\n" +
            "\u001Edef456\u001Fdef\u001FBob\u001F1690000000\u001FInit\n\napp/Old.kt\n"
        val c = History.parseLog(out)
        assertEquals(listOf("app/New.kt", "app/Old.kt"), c.map { it.path })
        assertEquals("Ann", c[0].author)
        assertEquals("git show abc123:'/app/New.kt' > '/p/app/New.kt'", History.restoreCommand(c[0], "/p/app/New.kt"))
    }

    @Test
    fun diffKindsAndTime() {
        val d = History.parseDiff("diff --git a/x b/x\n--- a/x\n+++ b/x\n@@ -1 +1 @@\n-old\n+new\n same\n")
        assertEquals(
            listOf(DiffLine.Kind.META, DiffLine.Kind.META, DiffLine.Kind.META, DiffLine.Kind.HUNK, DiffLine.Kind.REMOVED, DiffLine.Kind.ADDED, DiffLine.Kind.CONTEXT),
            d.map { it.kind },
        )
        assertEquals("vor 2 Std.", History.relative(0, 7_300))
    }
}
