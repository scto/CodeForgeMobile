package com.codeforge.feature.agent

import org.junit.Assert.assertEquals
import org.junit.Test

class AgentMarkdownTest {
    @Test
    fun blocks() {
        val md = """
            |Der Build scheitert:
            |
            |### Ursache
            |In Zeile 274:
            |```kotlin
            |private val OVERLAP = 36.d
            |```
            |---
            |- erstens
            |  - zweitens
            |1. Schritt
            |> Hinweis
            |```kotlin
            |val offen =
        """.trimMargin()
        val b = AgentMarkdown.parse(md)
        assertEquals(MdBlock.Paragraph("Der Build scheitert:"), b[0])
        assertEquals(MdBlock.Heading(3, "Ursache"), b[1])
        assertEquals(MdBlock.Code("kotlin", "private val OVERLAP = 36.d", closed = true), b[3])
        assertEquals(MdBlock.Rule, b[4])
        assertEquals(MdBlock.ListItem("•", "zweitens", 1), b[6])
        assertEquals(MdBlock.ListItem("1.", "Schritt", 0), b[7])
        assertEquals(MdBlock.Quote("Hinweis"), b[8])
        assertEquals(MdBlock.Code("kotlin", "val offen =", closed = false), b[9])
    }

    @Test
    fun inlineSpans() {
        val s = AgentMarkdown.spans("Ändere `36.d` in **36.dp** und *prüfe* [Doku](https://x.y) snake_case_name")
        assertEquals(
            listOf(
                MdSpan("Ändere "), MdSpan("36.d", code = true), MdSpan(" in "), MdSpan("36.dp", bold = true),
                MdSpan(" und "), MdSpan("prüfe", italic = true), MdSpan(" "), MdSpan("Doku", link = "https://x.y"),
                MdSpan(" snake_case_name"),
            ),
            s,
        )
    }
}
