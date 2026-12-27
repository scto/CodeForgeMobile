package com.codeforge.plugin.mermaid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MermaidTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun findsFencedBlocks() {
        val md = "# Titel\n\n```mermaid\ngraph TD\n  A-->B\n```\ntext\n~~~mermaid\nsequenceDiagram\n  A->>B: hi\n~~~\n```kotlin\nval x = 1\n```\n"
        val blocks = Mermaid.blocks("README.md", md)
        assertEquals(listOf(2, 7), blocks.map { it.line })
        assertEquals("graph TD\n  A-->B", blocks[0].source)
        assertTrue(blocks[1].source.startsWith("sequenceDiagram"))
    }

    @Test
    fun wholeFileForMmd() {
        assertEquals(listOf(MermaidBlock(0, "graph LR; a-->b")), Mermaid.blocks("x.mmd", "\ngraph LR; a-->b\n"))
        assertTrue(Mermaid.blocks("x.mmd", "  ").isEmpty())
    }

    @Test
    fun unclosedFenceRunsToEnd() {
        assertEquals("pie\n  \"a\": 1", Mermaid.blocks("a.md", "```mermaid\npie\n  \"a\": 1").single().source)
    }

    @Test
    fun pageEscapesAndUsesTheme() {
        val html = Mermaid.page(listOf(MermaidBlock(0, "A-->B<br>")), dark = true, background = "#000000", text = "#FFFFFF", muted = "#999999")
        assertTrue(html.contains("A--&gt;B&lt;br&gt;"))
        assertTrue(html.contains("theme: \"dark\""))
        assertTrue(html.contains("src=\"${Mermaid.FILE_NAME}\""))
    }

    @Test
    fun sha256OfFile() {
        val f = tmp.newFile("a.txt").apply { writeText("abc") }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Mermaid.sha256(f))
        assertEquals(64, Mermaid.SHA256.length)
        File(tmp.root, "x").mkdirs()
    }
}
