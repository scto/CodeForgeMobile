/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 *
 * Verknüpftes Bearbeiten (`textDocument/linkedEditingRange`): Der Sprachserver nennt zusammengehörige Bereiche, etwa
 * den Namen im Start- und im End-Tag. Ändert man einen davon, übernimmt diese Klasse den neuen Text in die anderen.
 * Reine Logik auf Zeichen-Offsets, testbar ohne Editor.
 */
package com.codeforge.feature.editor.overlay

/** Ersetzung `[start, end)` durch [text] (Offsets im aktuellen Text). */
data class MirrorEdit(val start: Int, val end: Int, val text: String)

/**
 * Hält die verknüpften Bereiche als Offsets `[start, end)` und berechnet nach jeder Änderung die Spiegel-Ersetzungen.
 * Eine Änderung außerhalb aller Bereiche verschiebt sie nur; eine, die einen Bereich anschneidet, beendet die Sitzung.
 */
class LinkedEditMirror(ranges: List<IntRange>) {

    private var spans: MutableList<IntArray> = ranges.map { intArrayOf(it.first, it.last + 1) }.toMutableList()

    /** `false`, sobald die Bereiche nicht mehr gelten (dann nichts mehr spiegeln). */
    var active: Boolean = spans.size >= 2
        private set

    /** Aktuelle Bereiche als `[start, end)` (nach allen bisherigen Änderungen). */
    val ranges: List<IntRange> get() = spans.map { it[0] until it[1] }

    /**
     * Meldet eine Änderung: an [start] wurden [removed] Zeichen gelöscht und [inserted] eingefügt. [textOf] liest den
     * Text NACH der Änderung. Liefert die Ersetzungen für die übrigen Bereiche, von hinten nach vorn sortiert (so
     * bleiben die Offsets beim Anwenden gültig). Die Bereiche gelten danach schon für den Text NACH diesen Ersetzungen.
     */
    fun onChange(start: Int, removed: Int, inserted: Int, textOf: (Int, Int) -> String): List<MirrorEdit> {
        val end = start + removed
        val delta = inserted - removed
        val hit = if (active) spans.indexOfFirst { it[0] <= start && end <= it[1] } else -1
        if (hit < 0) {
            if (active) moveOutside(start, end, delta)
            return emptyList()
        }
        return mirror(hit, end, delta, textOf)
    }

    // Änderung außerhalb aller Bereiche: dahinterliegende verschieben; schneidet sie einen an, Sitzung beenden.
    private fun moveOutside(start: Int, end: Int, delta: Int) {
        if (spans.any { start < it[1] && end > it[0] }) {
            active = false
        } else {
            spans.forEach { if (it[0] >= end) shift(it, delta) }
        }
    }

    // Änderung im Bereich [hit]: dessen neuen Text in die anderen Bereiche übernehmen.
    private fun mirror(hit: Int, end: Int, delta: Int, textOf: (Int, Int) -> String): List<MirrorEdit> {
        spans.forEachIndexed { i, s -> if (i != hit && s[0] >= end) shift(s, delta) }
        spans[hit][1] += delta
        val word = textOf(spans[hit][0], spans[hit][1])
        val edits = spans.withIndex()
            .filter { (i, s) -> i != hit && textOf(s[0], s[1]) != word }
            .sortedByDescending { it.value[0] }
            .map { (_, s) -> MirrorEdit(s[0], s[1], word) }
        realign(edits, word.length)
        return edits
    }

    // Bereiche für den Text nach den Ersetzungen nachführen (von vorn, mit laufender Verschiebung).
    private fun realign(edits: List<MirrorEdit>, length: Int) {
        var offset = 0
        spans.sortedBy { it[0] }.forEach { s ->
            val old = s[1] - s[0]
            s[0] += offset
            val edited = edits.any { it.start == s[0] - offset }
            s[1] = s[0] + if (edited) length else old
            if (edited) offset += length - old
        }
    }

    private fun shift(span: IntArray, delta: Int) {
        span[0] += delta
        span[1] += delta
    }
}
