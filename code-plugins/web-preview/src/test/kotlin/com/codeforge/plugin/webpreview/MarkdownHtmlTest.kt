package com.codeforge.plugin.webpreview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownHtmlTest {
    private fun md(s: String) = MarkdownHtml.render(s.trimIndent())

    @Test
    fun headingsAndParagraphs() {
        assertEquals("<h1 id=\"titel\">Titel</h1><p>Text <strong>fett</strong> und <em>kursiv</em></p>", md("# Titel\n\nText **fett** und *kursiv*"))
        assertEquals("<h2 id=\"unter\">Unter</h2>", md("Unter\n-----"))
        assertEquals("<p>a<br>\nb</p>", md("a  \nb"))
    }

    @Test
    fun imagesAndLinks() {
        val html = md("![Logo](img/logo.png \"Bild\") und [Doku](https://x.org) und <https://a.b>")
        assertTrue(html, html.contains("<img src=\"img/logo.png\" alt=\"Logo\" title=\"Bild\">"))
        assertTrue(html.contains("<a href=\"https://x.org\">Doku</a>"))
        assertTrue(html.contains("<a href=\"https://a.b\">https://a.b</a>"))
        assertTrue(md("[x][r]\n\n[r]: https://r.de").contains("<a href=\"https://r.de\">x</a>"))
    }

    @Test
    fun nestedListsAndTasks() {
        val html = md(
            """
            - eins
              - innen
                - tiefer
            - [x] erledigt
            1. a
            2. b
            """
        )
        assertTrue(html, html.startsWith("<ul><li>eins<ul><li>innen<ul><li>tiefer</li></ul></li></ul></li>"))
        assertTrue(html, html.contains("<li class=\"task\"><input type=\"checkbox\" disabled checked> erledigt</li>"))
        assertTrue(html, html.contains("<ol><li>a</li><li>b</li></ol>"))
    }

    @Test
    fun codeTablesQuotes() {
        assertEquals("<pre><code class=\"language-kotlin\">val a = 1 &lt; 2\n</code></pre>", md("```kotlin\nval a = 1 < 2\n```"))
        val table = md("| A | B |\n|:--|--:|\n| 1 | `x|y` |")
        assertTrue(table, table.contains("<th style=\"text-align:left\">A</th><th style=\"text-align:right\">B</th>"))
        assertTrue(table, table.contains("<td style=\"text-align:right\"><code>x|y</code></td>"))
        assertEquals("<blockquote><p>zitat</p><blockquote><p>tief</p></blockquote></blockquote>", md("> zitat\n>\n> > tief"))
    }

    @Test
    fun htmlPassesAndTextIsEscaped() {
        assertTrue(md("<details><summary>Mehr</summary>\nx\n</details>").startsWith("<details><summary>Mehr</summary>"))
        assertEquals("<p>a <kbd>Strg</kbd> &lt; b</p>", md("a <kbd>Strg</kbd> < b"))
        assertFalse(md("snake_case_name").contains("<em>"))
        assertEquals("<p><del>weg</del></p>", md("~~weg~~"))
    }

    @Test
    fun footnotes() {
        val html = md("Satz[^1].\n\n[^1]: Quelle")
        assertTrue(html, html.contains("<sup id=\"fnref-1\"><a href=\"#fn-1\">1</a></sup>"))
        assertTrue(html, html.contains("<li id=\"fn-1\">Quelle"))
    }
}
