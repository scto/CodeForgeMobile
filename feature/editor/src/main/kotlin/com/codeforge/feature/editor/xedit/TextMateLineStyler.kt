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
internal class TextMateLineStyler(
    private val grammar: IGrammar?,
    private val theme: Theme?,
    /** Farbe zu einer Farbkennung von Sora/Tree-sitter (Farbschema mit [com.codeforge.feature.editor.treesitter.TreeSitterColors]). */
    private val colorOfId: (Int) -> Int = { 0 },
) : SyntaxHighlighter {
    private var host: SyntaxHighlighter.Host? = null

    /** Tree-sitter-Analyse; hat Vorrang vor TextMate, sobald sie Farbbereiche liefert. */
    var treeSitter: XEditTreeSitter? = null

    /** Semantic Tokens des Sprachservers über der Grundfärbung; Setzen färbt neu. */
    var semantic: com.codeforge.feature.editor.semantic.SemanticTokenLines = com.codeforge.feature.editor.semantic.SemanticTokenLines()
        set(value) {
            field = value
            host?.invalidateStyles()
        }

    /** Unterstreichungen (Diagnosen) je 0-basierter Zeile; Setzen färbt neu. */
    var squiggles: Map<Int, List<Squiggle>> = emptyMap()
        set(value) {
            field = value
            host?.invalidateStyles()
        }
    /** Hinterlegte Bereiche (Vorkommen, Plugin-Färbungen, Konflikte) je 0-basierter Zeile; Setzen färbt neu. */
    var backgrounds: Map<Int, List<LineBackground>> = emptyMap()
        set(value) {
            if (value == field) return
            field = value
            host?.invalidateStyles()
        }

    /** Unterstrichene Links je 0-basierter Zeile; Setzen färbt neu. */
    var links: Map<Int, List<IntRange>> = emptyMap()
        set(value) {
            if (value == field) return
            field = value
            host?.invalidateStyles()
        }
    /** Farben der Regenbogen-Klammern je Tiefe; leer = aus. Setzen färbt neu. */
    var rainbow: List<Int> = emptyList()
        set(value) {
            if (value == field) return
            field = value
            host?.invalidateStyles()
        }

    private val bracketDepths = BracketDepthCache()
    private val states = ArrayList<IStateStack>()
    private val colors = HashMap<Int, Int>()

    override fun onAttached(host: SyntaxHighlighter.Host) {
        this.host = host
        states.clear()
    }

    override fun onDetached() {
        host = null
    }

    /** Neue Farbbereiche der Tree-sitter-Analyse (beliebiger Thread). */
    fun onTreeSitterStyles() {
        host?.invalidateStyles()
    }

    override fun onTextReplaced(buffer: EditorBuffer) {
        states.clear()
        bracketDepths.invalidateFrom(0)
        treeSitter?.replaceAll(buffer.getText())
        semantic = com.codeforge.feature.editor.semantic.SemanticTokenLines()
    }

    override fun onTextChanged(change: EditorDocument.AppliedChange) {
        val firstLine = (change.range.startLine - 1).coerceAtLeast(0)
        if (firstLine < states.size) states.subList(firstLine, states.size).clear()
        bracketDepths.invalidateFrom(firstLine + 1)
        treeSitter?.apply(change)
        val r = change.range
        semantic.adjustDelete(r.startLine - 1, r.startColumn - 1, r.endLine - 1, r.endColumn - 1)
        if (change.insertedTextLength > 0) {
            semantic.adjustInsert(r.startLine - 1, r.startColumn - 1, change.finalLineNumber - 1, change.finalColumn - 1)
        }
    }

    override fun onEditFinished() {
        host?.invalidateStyles()
    }

    override fun styleLine(text: String, bufferLine: Int, lineStartOffset: Int, start: Int, end: Int): Spanned? {
        val index = bufferLine - 1
        val tsSpans = treeSitter?.spansOn(index).orEmpty()
        val base = if (tsSpans.isNotEmpty()) treeSitterSpans(text, tsSpans) else textMateLine(text, index)
        val tokens = semantic.line(index)
        val marks = squiggles[index].orEmpty()
        val fills = backgrounds[index].orEmpty()
        val underlined = links[index].orEmpty()
        val brackets = bracketsOn(text, index)
        val nothingExtra = listOf(tokens, marks, fills, underlined, brackets).all { it.isEmpty() }
        if (base == null && nothingExtra) return null
        val out = base ?: SpannableString(text)
        tokens.forEach { token -> overlayToken(out, text, token) }
        val palette = rainbow
        brackets.forEach { b ->
            out.setSpan(ForegroundColorSpan(palette[b.depth % palette.size]), b.column, b.column + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        fills.forEach { f ->
            val from = f.startColumn.coerceIn(0, text.length)
            val to = f.endColumn.coerceIn(from, text.length)
            if (to > from) out.setSpan(android.text.style.BackgroundColorSpan(f.color), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        underlined.forEach { r ->
            val from = r.first.coerceIn(0, text.length)
            val to = (r.last + 1).coerceIn(from, text.length)
            if (to > from) out.setSpan(UnderlineSpan(), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        marks.forEach { mark ->
            val from = mark.startColumn.coerceIn(0, text.length)
            val to = mark.endColumn.coerceIn(from, text.length).let { if (it == from) (from + 1).coerceAtMost(text.length) else it }
            if (to > from) out.setSpan(SquiggleSpan(mark.color, mark.straight), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return out
    }

    // Klammern der Zeile mit ihrer Tiefe; leer ohne Regenbogen-Farben oder wenn die Tiefe zu weit entfernt ist.
    private fun bracketsOn(text: String, index: Int): List<BracketMark> {
        if (rainbow.isEmpty() || text.none { it in BRACKETS }) return emptyList()
        val buffer = host?.buffer ?: return emptyList()
        val depth = bracketDepths.depthAt(index) { buffer.getLineContent(it) } ?: return emptyList()
        return RainbowBrackets.scan(text, depth).first
    }

    // Farbbereiche der Tree-sitter-Analyse (Spalte + Sora-Stil) als Spannable.
    private fun treeSitterSpans(text: String, spans: List<io.github.rosemoe.sora.lang.styling.Span>): SpannableString {
        val out = SpannableString(text)
        spans.forEachIndexed { i, span ->
            val from = span.column.coerceIn(0, text.length)
            val to = (spans.getOrNull(i + 1)?.column ?: text.length).coerceIn(from, text.length)
            if (to <= from) return@forEachIndexed
            val style = span.style
            val fg = io.github.rosemoe.sora.lang.styling.TextStyle.getForegroundColorId(style)
            if (fg != 0) out.setSpan(ForegroundColorSpan(colorOfId(fg)), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val bold = io.github.rosemoe.sora.lang.styling.TextStyle.isBold(style)
            val italic = io.github.rosemoe.sora.lang.styling.TextStyle.isItalics(style)
            val face = typefaceOf(bold, italic)
            if (face != Typeface.NORMAL) out.setSpan(StyleSpan(face), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (io.github.rosemoe.sora.lang.styling.TextStyle.isStrikeThrough(style)) {
                out.setSpan(android.text.style.StrikethroughSpan(), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return out
    }

    // Ein Semantic Token: Farbe seiner Gruppe (später gesetzte Spans gewinnen), veraltet = durchgestrichen.
    private fun overlayToken(out: SpannableString, text: String, token: com.codeforge.core.domain.model.LspSemanticToken) {
        val from = token.start.coerceIn(0, text.length)
        val to = (token.start + token.length).coerceIn(from, text.length)
        val group = com.codeforge.feature.editor.semantic.SemanticTokenColors.groupFor(token) ?: return
        if (to <= from) return
        out.setSpan(ForegroundColorSpan(colorOfId(group.colorId)), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if ("deprecated" in token.modifiers) out.setSpan(android.text.style.StrikethroughSpan(), from, to, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun typefaceOf(bold: Boolean, italic: Boolean): Int = when {
        bold && italic -> Typeface.BOLD_ITALIC
        bold -> Typeface.BOLD
        italic -> Typeface.ITALIC
        else -> Typeface.NORMAL
    }

    // TextMate-Färbung einer Zeile; null ohne Grammatik oder solange der Zustand fehlt.
    private fun textMateLine(text: String, index: Int): SpannableString? {
        val g = grammar
        val result = if (g != null && catchUp(index)) {
            runCatching { g.tokenizeLine2(text, states.getOrNull(index - 1), TIME_LIMIT) }.getOrNull()
        } else {
            null
        }
        result?.let { if (index == states.size) states.add(it.ruleStack) else if (index < states.size) states[index] = it.ruleStack }
        return result?.let { spans(text, it.tokens) }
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
        const val BRACKETS = "()[]{}"
        val TIME_LIMIT: Duration = Duration.ofMillis(50)
    }
}
