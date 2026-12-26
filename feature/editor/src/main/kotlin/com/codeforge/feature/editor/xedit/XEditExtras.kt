/**
 * Modul: :feature:editor
 *
 * Zusatzanzeigen für xedit, die Sora über eigene Fenster und Randspalten zeigt (rein, testbar): antippbare Hinweise am
 * Zeilenende (Code-Lens, Tests, Compose-Vorschau, Updates, Plugin-Zeilenhinweise) sowie hinterlegte und unterstrichene
 * Bereiche (Vorkommen des Symbols, Plugin-Färbungen, Merge-Konflikte, Dokument-Links).
 */
package com.codeforge.feature.editor.xedit

import com.codeforge.core.domain.model.LspCodeLens
import com.codeforge.core.domain.model.LspDocumentHighlight
import com.codeforge.core.domain.model.LspDocumentLink
import com.codeforge.feature.editor.overlay.ConflictBlock
import com.codeforge.feature.editor.overlay.PreviewGutterTarget
import com.codeforge.feature.editor.overlay.TestTarget
import com.codeforge.libs.dependency_updater_api.FileUpdateAnnotation
import com.codeforge.libs.plugin_api.LineAnnotation
import com.codeforge.libs.plugin_api.TextDecoration
import x.github.module.editor.layout.Inlay

/** Was ein Tipp auf einen Hinweis am Zeilenende auslöst. */
internal sealed interface XEditLineAction {
    /** Code-Lens des Sprachservers. */
    data class Lens(val lens: LspCodeLens) : XEditLineAction

    /** Test starten. */
    data class Test(val target: TestTarget) : XEditLineAction

    /** Compose-Vorschau der Funktion. */
    data class Preview(val functionName: String) : XEditLineAction

    /** Abhängigkeit aktualisieren. */
    data class Update(val annotation: FileUpdateAnnotation) : XEditLineAction

    /** Hinweis eines Plugins (nur Anzeige). */
    data class Note(val annotation: LineAnnotation) : XEditLineAction
}

/** Hinterlegter Bereich einer Zeile: Spalten 0-basiert, Ende exklusiv. */
internal data class LineBackground(val startColumn: Int, val endColumn: Int, val color: Int)

/** Eingaben der Zusatzanzeigen (alle Zeilen 0-basiert, wie in den Modellen). */
internal data class XEditExtrasInput(
    val lenses: List<LspCodeLens> = emptyList(),
    val tests: List<TestTarget> = emptyList(),
    val previews: List<PreviewGutterTarget> = emptyList(),
    val updates: List<FileUpdateAnnotation> = emptyList(),
    val notes: List<LineAnnotation> = emptyList(),
)

/** Farben der hinterlegten Bereiche. */
internal data class XEditExtraColors(
    val highlightRead: Int,
    val highlightWrite: Int,
    val conflictOurs: Int,
    val conflictTheirs: Int,
    val conflictMarker: Int,
)

internal object XEditExtras {
    private const val TEST_PREFIX = "▶ "
    private const val PREVIEW_LABEL = "◉ Preview"
    private const val UPDATE_PREFIX = "↑ "

    /**
     * Hinweise am Zeilenende je 1-basierter Zeile (wie xedit-Inlays). [lineLength] = Länge einer 0-basierten Zeile;
     * der Hinweis steht hinter dem letzten Zeichen.
     */
    fun lineEndInlays(input: XEditExtrasInput, lineLength: (Int) -> Int): Map<Int, List<Inlay>> {
        val items = buildList {
            input.tests.forEach { add(it.line to (TEST_PREFIX + it.label to XEditLineAction.Test(it))) }
            input.previews.forEach { add(it.line to (PREVIEW_LABEL to XEditLineAction.Preview(it.functionName))) }
            input.lenses.filter { it.title.isNotBlank() }
                .forEach { add(it.range.start.line to (it.title to XEditLineAction.Lens(it))) }
            input.updates.forEach { add(it.line to (UPDATE_PREFIX + it.update.newVersion to XEditLineAction.Update(it))) }
            input.notes.forEach { add(it.line to (it.text to XEditLineAction.Note(it))) }
        }
        return items.groupBy({ it.first + 1 }) { (line, entry) ->
            Inlay(lineLength(line) + 1, entry.first, Inlay.KIND_VALUE, null, entry.second)
        }
    }

    /** Hinterlegte Bereiche je 0-basierter Zeile. [text] ist der aktuelle Text (für Offsets der Plugin-Färbungen). */
    fun backgrounds(
        text: String,
        highlights: List<LspDocumentHighlight>,
        decorations: List<TextDecoration>,
        conflicts: List<ConflictBlock>,
        colors: XEditExtraColors,
    ): Map<Int, List<LineBackground>> {
        val sink = BackgroundSink(text.split('\n').map { it.length })
        conflicts.forEach { c -> conflictLines(c, colors).forEach { (line, color) -> sink.add(line, 0, Int.MAX_VALUE, color) } }
        decorations.filter { it.start >= 0 && it.end <= text.length && it.start < it.end }.forEach { d ->
            val (sl, sc) = position(text, d.start)
            val (el, ec) = position(text, d.end)
            sink.span(sl, sc, el, ec, d.background)
        }
        highlights.forEach { h ->
            val r = h.range
            sink.span(r.start.line, r.start.character, r.end.line, r.end.character, if (h.write) colors.highlightWrite else colors.highlightRead)
        }
        return sink.out
    }

    // Sammelt Bereiche, auf die Zeilenlänge begrenzt; mehrzeilige Bereiche werden auf ihre Zeilen verteilt.
    private class BackgroundSink(private val lengths: List<Int>) {
        val out = HashMap<Int, MutableList<LineBackground>>()

        fun add(line: Int, from: Int, to: Int, color: Int) {
            val length = lengths.getOrNull(line) ?: return
            val a = from.coerceIn(0, length)
            val b = to.coerceIn(a, length)
            if (b > a) out.getOrPut(line) { mutableListOf() } += LineBackground(a, b, color)
        }

        fun span(startLine: Int, startCol: Int, endLine: Int, endCol: Int, color: Int) {
            for (line in startLine..endLine) {
                add(line, if (line == startLine) startCol else 0, if (line == endLine) endCol else Int.MAX_VALUE, color)
            }
        }
    }

    /** Unterstrichene Link-Bereiche je 0-basierter Zeile (nur einzeilige Links). */
    fun links(links: List<LspDocumentLink>): Map<Int, List<IntRange>> = links
        .filter { it.range.start.line == it.range.end.line && it.range.end.character > it.range.start.character }
        .groupBy({ it.range.start.line }) { it.range.start.character until it.range.end.character }

    private fun conflictLines(c: ConflictBlock, colors: XEditExtraColors): List<Pair<Int, Int>> = buildList {
        add(c.startLine to colors.conflictMarker)
        val oursEnd = (c.baseLine ?: c.separatorLine) - 1
        for (line in c.startLine + 1..oursEnd) add(line to colors.conflictOurs)
        c.baseLine?.let { for (line in it until c.separatorLine) add(line to colors.conflictMarker) }
        add(c.separatorLine to colors.conflictMarker)
        for (line in c.separatorLine + 1 until c.endLine) add(line to colors.conflictTheirs)
        add(c.endLine to colors.conflictMarker)
    }

    // Offset → (0-basierte Zeile, Spalte).
    private fun position(text: String, offset: Int): Pair<Int, Int> {
        var line = 0
        var lineStart = 0
        for (i in 0 until offset) {
            if (text[i] == '\n') {
                line++
                lineStart = i + 1
            }
        }
        return line to offset - lineStart
    }
}
