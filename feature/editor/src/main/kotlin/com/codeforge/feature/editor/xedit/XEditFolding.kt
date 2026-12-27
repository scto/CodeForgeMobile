/**
 * Modul: :feature:editor
 *
 * Code-Folding für xedit: Bereiche des Sprachservers (`textDocument/foldingRange`), ohne sie nach Einrückung.
 */
package com.codeforge.feature.editor.xedit

import x.github.module.editor.model.EditorBuffer
import x.github.module.editor.structure.FoldingRange
import x.github.module.editor.structure.FoldingRangeProvider
import x.github.module.editor.structure.IndentationFoldingProvider

internal object XEditFolding {
    /** Anbieter für [ranges] (1-basiert); leer = nach Einrückung mit [tabSize]. */
    fun provider(ranges: List<IntRange>, tabSize: Int): FoldingRangeProvider =
        if (ranges.isEmpty()) IndentationFoldingProvider(tabSize) else LspFolding(ranges)

    /** Höchstens ein Bereich je Startzeile (der größte), wie xedit es erwartet. */
    fun byStart(ranges: List<IntRange>): List<FoldingRange> =
        ranges.groupBy { it.first }.map { (start, list) -> FoldingRange(start, list.maxOf { it.last }) }.sortedBy { it.startLine }

    private class LspFolding(ranges: List<IntRange>) : FoldingRangeProvider {
        private val sorted = byStart(ranges)

        override fun getFoldingRanges(buffer: EditorBuffer, firstLine: Int, lastLine: Int): List<FoldingRange> {
            val count = buffer.getLineCount()
            return sorted.filter { it.startLine in firstLine..lastLine && it.endLine <= count }
        }
    }
}
