/**
 * Modul: :feature:editor
 *
 * Semantic Tokens im Sora-Editor: Die Farbbereiche der Analyse (Tree-sitter oder TextMate) werden beim Lesen je Zeile
 * mit den Tokens des Sprachservers überlagert. Die Analyse bleibt unverändert; ohne Tokens sieht alles aus wie bisher.
 */
package com.codeforge.feature.editor.semantic

import com.codeforge.core.domain.model.LspSemanticToken
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.analysis.StyleReceiver
import io.github.rosemoe.sora.lang.analysis.StyleUpdateRange
import io.github.rosemoe.sora.lang.styling.Span
import io.github.rosemoe.sora.lang.styling.Spans
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.lang.styling.TextStyle
import io.github.rosemoe.sora.text.CharPosition
import io.github.rosemoe.sora.widget.CodeEditor

/** Tokens eines Editors; [update] übernimmt eine neue Antwort und zeichnet neu. */
class SoraSemanticTokens {
    @Volatile
    internal var lines = SemanticTokenLines()
        private set

    @Volatile
    private var editor: CodeEditor? = null

    @Volatile
    private var last: List<LspSemanticToken> = emptyList()

    /** Editor, der bei neuen Tokens neu gezeichnet wird. */
    fun attach(editor: CodeEditor) {
        this.editor = editor
    }

    /** Neue Tokens (leere Liste = keine Überlagerung). */
    fun update(tokens: List<LspSemanticToken>) {
        if (tokens == last) return
        last = tokens
        lines = SemanticTokenLines(tokens)
        editor?.invalidate()
    }

    internal fun merge(base: Long, token: LspSemanticToken): Long? {
        val group = SemanticTokenColors.groupFor(token) ?: return null
        return TextStyle.makeStyle(
            group.colorId,
            TextStyle.getBackgroundColorId(base),
            TextStyle.isBold(base),
            TextStyle.isItalics(base) || group.italic,
            TextStyle.isStrikeThrough(base) || "deprecated" in token.modifiers,
            TextStyle.isNoCompletion(base),
        )
    }
}

/** Analyse-Verwaltung, die Bearbeitungen an die Tokens weitergibt und die Styles der Analyse umhüllt. */
internal class SemanticAnalyzeManager(
    private val base: AnalyzeManager,
    private val tokens: SoraSemanticTokens,
) : AnalyzeManager by base {
    override fun setReceiver(receiver: StyleReceiver?) = base.setReceiver(receiver?.let { SemanticStyleReceiver(it, tokens) })

    override fun insert(start: CharPosition, end: CharPosition, insertedContent: CharSequence) {
        tokens.lines.adjustInsert(start.line, start.column, end.line, end.column)
        base.insert(start, end, insertedContent)
    }

    override fun delete(start: CharPosition, end: CharPosition, deletedContent: CharSequence) {
        tokens.lines.adjustDelete(start.line, start.column, end.line, end.column)
        base.delete(start, end, deletedContent)
    }
}

private class SemanticStyleReceiver(private val base: StyleReceiver, private val tokens: SoraSemanticTokens) : StyleReceiver by base {
    override fun setStyles(sourceManager: AnalyzeManager, styles: Styles?) = base.setStyles(sourceManager, wrap(styles))

    override fun setStyles(sourceManager: AnalyzeManager, styles: Styles?, action: Runnable?) =
        base.setStyles(sourceManager, wrap(styles), action)

    override fun updateStyles(sourceManager: AnalyzeManager, styles: Styles, range: StyleUpdateRange) =
        base.updateStyles(sourceManager, wrap(styles)!!, range)

    private fun wrap(styles: Styles?): Styles? {
        val spans = styles?.spans
        if (spans != null && spans !is SemanticSpans) styles.spans = SemanticSpans(spans, tokens)
        return styles
    }
}

/** Spans der Analyse; [read] überlagert jede Zeile mit den Tokens. */
private class SemanticSpans(private val base: Spans, private val tokens: SoraSemanticTokens) : Spans by base {
    override fun read(): Spans.Reader = SemanticReader(base.read(), tokens)
}

private class SemanticReader(private val base: Spans.Reader, private val tokens: SoraSemanticTokens) : Spans.Reader {
    private var current: List<Span> = emptyList()
    private var line = -1

    override fun moveToLine(line: Int) {
        base.moveToLine(line)
        this.line = line
        current = if (line < 0) emptyList() else overlay(line, (0 until base.spanCount).map { base.getSpanAt(it) })
    }

    override fun getSpanCount(): Int = if (line < 0) base.spanCount else current.size

    override fun getSpanAt(index: Int): Span = if (line < 0) base.getSpanAt(index) else current[index]

    override fun getSpansOnLine(line: Int): List<Span> = overlay(line, base.getSpansOnLine(line))

    private fun overlay(line: Int, spans: List<Span>): List<Span> {
        val lineTokens = tokens.lines.line(line)
        if (lineTokens.isEmpty() || spans.isEmpty()) return spans
        val runs = SemanticOverlay.apply(spans.map { StyleRun(it.column, it.style) }, lineTokens, tokens::merge)
        // Unterstreichungen u. Ä. des ursprünglichen Bereichs bleiben erhalten: Kopie des Bereichs an der Stelle.
        return runs.map { run ->
            val origin = spans.lastOrNull { it.column <= run.column } ?: spans.first()
            origin.copy().apply {
                column = run.column
                style = run.style
            }
        }
    }
}
