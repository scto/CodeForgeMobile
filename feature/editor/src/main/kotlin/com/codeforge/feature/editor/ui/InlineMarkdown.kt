// Modul: :feature:editor
package com.codeforge.feature.editor.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Inline-Markdown der Hover-Karten (Sprachserver und Plugins): `**fett**`, `*kursiv*`/`_kursiv_`, `` `Code` `` und
 * `[Text](Ziel)` werden formatiert statt als Rohtext angezeigt; Steuerzeichen (z. B. ANSI-Folgen in Git-Autoren)
 * werden entfernt. Rein und testbar.
 */
object InlineMarkdown {
    /** Art eines Abschnitts. */
    enum class Kind { TEXT, BOLD, ITALIC, CODE, LINK }

    /** Abschnitt mit [text]; [target] nur bei [Kind.LINK]. */
    data class Segment(val text: String, val kind: Kind, val target: String? = null)

    private val ANSI = Regex("""\u001B\[[0-9;?]*[ -/]*[@-~]|\u001B[@-Z\\-_]""")
    private val CONTROL = Regex("""[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]""")
    private val TOKEN = Regex("""\*\*(.+?)\*\*|`([^`]+)`|\[([^\]]+)]\(([^)\s]+)\)|(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?!\w)|(?<!\w)_(?!\s)(.+?)(?<!\s)_(?!\w)""")

    /** Entfernt ANSI-Folgen und Steuerzeichen (Zeilenumbruch und Tab bleiben). */
    fun clean(text: String): String = CONTROL.replace(ANSI.replace(text, ""), "")

    /** Zerlegt eine Zeile bzw. einen Absatz in formatierte Abschnitte. */
    fun parse(text: String): List<Segment> {
        val source = clean(text)
        val out = ArrayList<Segment>()
        var last = 0
        for (m in TOKEN.findAll(source)) {
            if (m.range.first > last) out += Segment(source.substring(last, m.range.first), Kind.TEXT)
            val g = m.groupValues
            out += when {
                g[1].isNotEmpty() -> Segment(g[1], Kind.BOLD)
                g[2].isNotEmpty() -> Segment(g[2], Kind.CODE)
                g[3].isNotEmpty() -> Segment(g[3], Kind.LINK, g[4])
                g[5].isNotEmpty() -> Segment(g[5], Kind.ITALIC)
                else -> Segment(g[6], Kind.ITALIC)
            }
            last = m.range.last + 1
        }
        if (last < source.length) out += Segment(source.substring(last), Kind.TEXT)
        return out
    }

    /** Formatierter Text für Compose; [code] färbt Inline-Code, [link] Verweise. */
    fun annotate(text: String, code: Color, codeBackground: Color, link: Color): AnnotatedString = buildAnnotatedString {
        for (s in parse(text)) {
            when (s.kind) {
                Kind.TEXT -> append(s.text)
                Kind.BOLD -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(s.text) }
                Kind.ITALIC -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(s.text) }
                Kind.CODE -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = code, background = codeBackground)) {
                    append(s.text)
                }
                Kind.LINK -> withStyle(SpanStyle(color = link)) { append(s.text) }
            }
        }
    }
}
