/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor

import com.codeforge.feature.editor.ui.HoverPalette

/**
 * Was [EditorController] von einem Editor-Widget braucht (Plugin-Basis-Plan, Phase 3c): Sora und xedit setzen es
 * je auf ihr Widget um. Positionen sind Zeichen-Offsets bzw. 0-basierte Zeile/Spalte.
 */
@Suppress("TooManyFunctions", "ComplexInterface")
interface EditorSurface {
    /** Ganzer Text. */
    val text: String

    /** Anzahl der Zeilen. */
    val lineCount: Int

    /** Auswahl als `(start, end)`; bei reinem Cursor gleich. */
    val selection: Pair<Int, Int>

    /** Schriftgröße in sp. */
    val textSizeSp: Float

    /** Ob Rückgängig möglich ist. */
    fun canUndo(): Boolean

    /** Ob Wiederholen möglich ist. */
    fun canRedo(): Boolean

    /** Rückgängig. */
    fun undo()

    /** Wiederholen. */
    fun redo()

    /** Alles auswählen. */
    fun selectAll()

    /** Auswahl kopieren. */
    fun copy()

    /** Auswahl ausschneiden. */
    fun cut()

    /** Zwischenablage einfügen. */
    fun paste()

    /** Ersetzt `[start, end)` durch [replacement] als ein Rückgängig-Schritt. */
    fun replace(start: Int, end: Int, replacement: String)

    /** Wählt `[start, end)` und zeigt den Anfang. */
    fun select(start: Int, end: Int)

    /** Offset → (Zeile, Spalte). */
    fun positionOf(offset: Int): Pair<Int, Int>

    /** (Zeile, Spalte) → Offset, auf gültige Werte begrenzt. */
    fun offsetOf(line: Int, column: Int): Int

    /** Länge der Zeile [line] ohne Zeilenende. */
    fun lineLength(line: Int): Int

    /** Schriftgröße in sp setzen. */
    fun setTextSizeSp(sizeSp: Float)

    /** Zeilenumbruch umschalten. */
    fun toggleWordWrap()

    /** Faltbereich an der Cursorzeile umschalten. */
    fun toggleFoldAtCursor() = Unit

    /** Alles einklappen. */
    fun foldAll() = Unit

    /** Alles ausklappen. */
    fun unfoldAll() = Unit

    /** Lesezeichen an der Cursorzeile setzen oder entfernen. */
    fun toggleBookmarkAtCursor() = Unit

    /** Zum nächsten Lesezeichen springen (nach dem letzten wieder zum ersten). */
    fun nextBookmark() = Unit

    /** Zum vorherigen Lesezeichen springen (vor dem ersten wieder zum letzten). */
    fun previousBookmark() = Unit

    /** Alle Lesezeichen der Datei entfernen. */
    fun clearBookmarks() = Unit

    /** Suchtreffer hervorheben; leere Suche entfernt sie. */
    fun highlightMatches(query: String, caseSensitive: Boolean, regex: Boolean, wholeWord: Boolean) = Unit

    /** Hervorhebung der Suchtreffer entfernen. */
    fun clearMatchHighlights() = Unit

    /** Farben des Editor-Themes für Hover-Anzeigen; `null` = Standard. */
    fun hoverPalette(): HoverPalette? = null
}
