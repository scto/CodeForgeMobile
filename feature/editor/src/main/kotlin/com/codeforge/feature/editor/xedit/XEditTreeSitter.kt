/**
 * Modul: :feature:editor
 *
 * Tree-sitter-Färbung für xedit. Statt eines zweiten Tree-sitter-Wegs nutzt xedit dieselbe Analyse wie Sora
 * (Queries, Prädikate, Farbgruppen): Eine Sora-[Content]-Kopie des Texts folgt jeder Änderung, die Analyse der
 * Tree-sitter-Sprache läuft darauf im Hintergrund, und xedit liest beim Zeichnen die Farbbereiche je Zeile.
 */
package com.codeforge.feature.editor.xedit

import io.github.rosemoe.sora.lang.Language
import io.github.rosemoe.sora.lang.analysis.AnalyzeManager
import io.github.rosemoe.sora.lang.analysis.StyleReceiver
import io.github.rosemoe.sora.lang.brackets.BracketsProvider
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticsContainer
import io.github.rosemoe.sora.lang.styling.Span
import io.github.rosemoe.sora.lang.styling.Styles
import io.github.rosemoe.sora.lang.styling.inlayHint.InlayHintsContainer
import io.github.rosemoe.sora.text.Content
import io.github.rosemoe.sora.text.ContentReference
import x.github.module.editor.model.EditorDocument

/**
 * Tree-sitter-Analyse für einen xedit-Text. [onStyles] meldet neue Farbbereiche (beliebiger Thread). Alle anderen
 * Aufrufe auf dem Hauptthread.
 */
internal class XEditTreeSitter(private val language: Language, text: String, private val onStyles: () -> Unit) {
    private val content = Content(text)
    private val manager: AnalyzeManager = language.analyzeManager

    @Volatile
    private var styles: Styles? = null

    init {
        manager.setReceiver(Receiver())
        manager.reset(ContentReference(content), android.os.Bundle())
    }

    /** Farbbereiche der 0-basierten Zeile [line] (leer, solange die Analyse läuft). */
    fun spansOn(line: Int): List<Span> {
        val spans = styles?.spans ?: return emptyList()
        return runCatching { spans.read().getSpansOnLine(line) }.getOrDefault(emptyList())
    }

    /** Ganzen Text ersetzen (Datei neu geladen). */
    fun replaceAll(text: String) {
        content.delete(0, content.length)
        content.insert(0, 0, text)
        manager.reset(ContentReference(content), android.os.Bundle())
    }

    /** Eine Änderung von xedit nachziehen (Bereich vor der Änderung, 1-basiert; danach eingefügter Text). */
    fun apply(change: EditorDocument.AppliedChange) {
        val r = change.range
        val startLine = r.startLine - 1
        val startCol = r.startColumn - 1
        if (r.endLine != r.startLine || r.endColumn != r.startColumn) {
            val start = content.indexer.getCharPosition(startLine, startCol)
            val end = content.indexer.getCharPosition(r.endLine - 1, r.endColumn - 1)
            val removed = content.subContent(start.line, start.column, end.line, end.column).toString()
            content.delete(start.line, start.column, end.line, end.column)
            manager.delete(start, end, removed)
        }
        val inserted = change.insertedText()
        if (inserted.isNotEmpty()) {
            val start = content.indexer.getCharPosition(startLine, startCol)
            content.insert(startLine, startCol, inserted)
            val end = content.indexer.getCharPosition(start.index + inserted.length)
            manager.insert(start, end, inserted)
        }
    }

    /** Analyse beenden. */
    fun destroy() {
        manager.setReceiver(null)
        runCatching { language.destroy() }
    }

    private inner class Receiver : StyleReceiver {
        override fun setStyles(sourceManager: AnalyzeManager, styles: Styles?) = publish(styles)

        override fun setStyles(sourceManager: AnalyzeManager, styles: Styles?, action: Runnable?) {
            publish(styles)
            action?.run()
        }

        override fun updateStyles(
            sourceManager: AnalyzeManager,
            styles: Styles,
            range: io.github.rosemoe.sora.lang.analysis.StyleUpdateRange,
        ) = publish(styles)

        override fun setDiagnostics(sourceManager: AnalyzeManager, diagnostics: DiagnosticsContainer?) = Unit

        override fun setInlayHints(sourceManager: AnalyzeManager, inlayHints: InlayHintsContainer?) = Unit

        override fun updateBracketProvider(sourceManager: AnalyzeManager, provider: BracketsProvider?) = Unit

        private fun publish(next: Styles?) {
            styles = next
            onStyles()
        }
    }
}
