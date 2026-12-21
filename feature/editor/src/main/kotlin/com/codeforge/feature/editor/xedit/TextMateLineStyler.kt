/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import java.time.Duration
import org.eclipse.tm4e.core.grammar.IGrammar
import org.eclipse.tm4e.core.grammar.IStateStack
import org.eclipse.tm4e.core.internal.grammar.tokenattrs.EncodedTokenAttributes
import org.eclipse.tm4e.core.internal.theme.FontStyle
import org.eclipse.tm4e.core.internal.theme.Theme
import x.github.module.editor.highlight.SyntaxHighlighter
import x.github.module.editor.model.EditorBuffer
import x.github.module.editor.model.EditorDocument
import x.github.module.editor.render.SquiggleSpan

/** Unterstreichung einer Diagnose in einer Zeile: Spalten 0-basiert, Ende exklusiv. */
internal data class Squiggle(val startColumn: Int, val endColumn: Int, val color: Int, val straight: Boolean = false)

/**
 * TextMate-Färbung für den xedit-Editor mit denselben Grammatiken und Themes wie Sora. Der Zustand nach jeder Zeile
 * wird gemerkt; eine Änderung verwirft ihn ab der geänderten Zeile. Fehlende Zustände werden beim Zeichnen
 * nachgeholt, höchstens [MAX_CATCH_UP] Zeilen auf einmal (große Dateien färben sich beim Scrollen nach).
 */
internal class TextMateLineStyler(private val grammar: IGrammar?, private val theme: Theme?) : SyntaxHighlighter {
    private var host: SyntaxHighlighter.Host? = null

    /** Unterstreichungen (Diagnosen) je 0-basierter Zeile; Setzen färbt neu. */
    var squiggles: Map<Int, List<Squiggle>> = emptyMap()
        set(value) {
            field = value
            host?.invalidateStyles()
        }
    private val states = ArrayList<IStateStack>()
    private val colors = HashMap<Int, Int>()

    override fun onAttached(host: SyntaxHighlighter.Host) {
        this.host = host
        states.clear()
    }

    override fun onDetached() {
        host = null
    }

    override fun onTextReplaced(buffer: EditorBuffer) {
        states.clear()
    }

    override fun onTextChanged(change: EditorDocument.AppliedChange) {
        val firstLine = (change.range.startLine - 1).coerceAtLeast(0)
        if (firstLine < states.size) states.subList(firstLine, states.size).clear()
    }

    override fun onEditFinished() {
        host?.invalidateStyles()
    }

    override fun styleLine(text: String, bufferLine: Int, lineStartOffset: Int, start: Int, end: Int): Spanned? {
        val index = bufferLine - 1
        val g = grammar
        val result = if (g != null && catchUp(index)) {
            runCatching { g.tokenizeLine2(text, states.getOrNull(index - 1), TIME_LIMIT) }.getOrNull()
        } else {
            null
        }
        result?.let { if (index == states.size) states.add(it.ruleStack) else if (index < states.size) states[index] = it.ruleStack }
        val marks = squiggles[index].orEmpty()
        val out = result?.let { spans(text, it.tokens) } ?: if (marks.isEmpty()) null else SpannableString(text)
        marks.forEach { mark ->
            val from = mark.startColumn.coerceIn(0, text.length)
            val to = mark.endColumn.coerceIn(from, text.length).let { if (it == from) (from + 1).coerceAtMost(text.length) else it }
            if (to > from && out != null) {
                out.setSpan(SquiggleSpan(mark.color, mark.straight), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return out
    }

    // Zustände bis vor [index] berechnen; false, wenn zu weit entfernt.
    private fun catchUp(index: Int): Boolean {
        val buffer = host?.buffer ?: return false
        val grammar = grammar ?: return false
        if (index - states.size > MAX_CATCH_UP) return false
        while (states.size < index) {
            val line = buffer.getLineContent(states.size + 1)
            val next = runCatching { grammar.tokenizeLine2(line, states.lastOrNull(), TIME_LIMIT).ruleStack }.getOrNull()
                ?: return false
            states.add(next)
        }
        return true
    }

    private fun spans(text: String, tokens: IntArray): SpannableString {
        val out = SpannableString(text)
        var i = 0
        while (i + 1 < tokens.size) {
            val from = tokens[i].coerceIn(0, text.length)
            val to = (if (i + 2 < tokens.size) tokens[i + 2] else text.length).coerceIn(from, text.length)
            val meta = tokens[i + 1]
            if (to > from) style(out, from, to, meta)
            i += 2
        }
        return out
    }

    private fun style(out: SpannableString, from: Int, to: Int, meta: Int) {
        val color = colorOf(EncodedTokenAttributes.getForeground(meta))
        if (color != null) out.setSpan(ForegroundColorSpan(color), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val font = EncodedTokenAttributes.getFontStyle(meta)
        if (font > 0) {
            val bold = font and FontStyle.Bold != 0
            val italic = font and FontStyle.Italic != 0
            val typeface = when {
                bold && italic -> Typeface.BOLD_ITALIC
                bold -> Typeface.BOLD
                italic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            if (typeface != Typeface.NORMAL) out.setSpan(StyleSpan(typeface), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (font and FontStyle.Underline != 0) out.setSpan(UnderlineSpan(), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun colorOf(id: Int): Int? = colors.getOrPut(id) {
        runCatching { android.graphics.Color.parseColor(theme?.getColor(id)) }.getOrDefault(NO_COLOR)
    }.takeIf { it != NO_COLOR }

    private companion object {
        const val MAX_CATCH_UP = 4000
        const val NO_COLOR = 0x00FFFFFF
        val TIME_LIMIT: Duration = Duration.ofMillis(50)
    }
}
