package com.codeforge.plugin.bettercomments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentTagsTest {
    private val tags = CommentTags.parseTags(CommentTags.DEFAULT_TAGS)

    @Test
    fun lineCommentsWithTags() {
        val text = "val a = 1 // ! wichtig\n// normal\n// ? frage\n//// alt\nval s = \"// ! kein Kommentar\""
        val d = CommentTags.decorations(text, "kotlin", tags, 0x40)
        assertEquals(3, d.size)
        assertEquals(text.indexOf("// ! wichtig"), d[0].start)
        assertEquals(text.indexOf("\n// normal"), d[0].end)
        assertEquals(0x40, d[0].background ushr 24)
    }

    @Test
    fun blockCommentLinesAndHash() {
        val text = "/**\n * TODO: aufräumen\n * text\n * ! achtung\n */\n"
        assertEquals(2, CommentTags.decorations(text, "java", tags, 0x40).size)
        val py = "x = 1  # * wichtig\n# nix\n"
        val d = CommentTags.decorations(py, "python", tags, 0x40)
        assertEquals(1, d.size)
        assertTrue(py.substring(d[0].start, d[0].end).startsWith("# * wichtig"))
    }
}
