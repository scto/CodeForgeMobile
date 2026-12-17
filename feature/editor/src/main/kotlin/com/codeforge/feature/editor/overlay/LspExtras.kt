/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 *
 * Zusätzliche Sprachserver-Funktionen im Editor: Vorkommen hervorheben, Code-Lens, Dokument-Links und verknüpftes
 * Bearbeiten. Zustand je Datei und reine Hilfsfunktionen (testbar ohne Editor).
 */
package com.codeforge.feature.editor.overlay

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.model.LspCodeLens
import com.codeforge.core.domain.model.LspDocumentHighlight
import com.codeforge.core.domain.model.LspDocumentLink
import com.codeforge.core.domain.model.LspLinkedEditing
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange

/** Ergebnisse der Zusatzfunktionen für die Datei [path]. */
@Immutable
data class LspExtrasState(
    val path: String? = null,
    val highlights: List<LspDocumentHighlight> = emptyList(),
    val lenses: List<LspCodeLens> = emptyList(),
    val links: List<LspDocumentLink> = emptyList(),
    val linked: LspLinkedEditing? = null,
)

/** Reine Hilfen für Positionen, Links und Code-Lens. */
object LspExtrasRules {
    /** Pause nach einer Cursor-Bewegung, bevor Hervorhebung und verknüpfte Bereiche angefragt werden. */
    const val CARET_DEBOUNCE_MS = 250L

    /** Pause nach einer Textänderung, bevor Code-Lens und Links neu angefragt werden. */
    const val DOCUMENT_DEBOUNCE_MS = 800L

    /** Zeichen-Offset [offset] in [text] → LSP-Position (Zeile, Spalte in UTF-16, wie Kotlin-Strings). */
    fun positionOf(text: String, offset: Int): LspPosition {
        val o = offset.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', o - 1) + 1
        return LspPosition(text.substring(0, lineStart).count { it == '\n' }, o - lineStart)
    }

    /** LSP-Position → Zeichen-Offset in [text] (auf Zeilen- und Textlänge begrenzt). */
    fun offsetOf(text: String, position: LspPosition): Int {
        var line = 0
        var index = 0
        while (line < position.line) {
            val next = text.indexOf('\n', index)
            if (next < 0) return text.length
            index = next + 1
            line++
        }
        val lineEnd = text.indexOf('\n', index).let { if (it < 0) text.length else it }
        return (index + position.character).coerceAtMost(lineEnd)
    }

    /** `true`, wenn [position] in [range] liegt (Ende eingeschlossen, damit ein Cursor hinter dem Wort zählt). */
    fun contains(range: LspRange, position: LspPosition): Boolean {
        fun le(a: LspPosition, b: LspPosition) = a.line < b.line || (a.line == b.line && a.character <= b.character)
        return le(range.start, position) && le(position, range.end)
    }

    /** Link an [position] oder `null`. */
    fun linkAt(links: List<LspDocumentLink>, position: LspPosition): LspDocumentLink? =
        links.firstOrNull { it.target != null && contains(it.range, position) }

    /** Code-Lens-Befehle, die „Verwendungen anzeigen“ meinen: der Editor zeigt dann seine eigene Liste. */
    fun isReferencesCommand(command: String?): Boolean {
        val c = command?.lowercase() ?: return false
        return "references" in c || "showreferences" in c || "show.references" in c
    }
}
