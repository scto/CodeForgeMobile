/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 *
 * Imperativer Zugriff auf das lebende Editor-Widget für Aktionen, die nicht über den MVI-UiState modelliert werden
 * (Cursor-/Selektions-/Clipboard-Operationen sind View-lokaler, transienter UI-Zustand). Seit Phase 3c arbeitet der
 * Controller über [EditorSurface], damit Sora und xedit dieselben Toolbar-Aktionen bedienen.
 */
package com.codeforge.feature.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.codeforge.core.domain.model.LspPosition
import com.codeforge.core.domain.model.LspRange
import com.codeforge.feature.editor.ui.HoverPalette
import com.codeforge.libs.code_tools.edit.TextEdit
import com.codeforge.libs.code_tools.imports.KotlinImportOrganizer
import io.github.rosemoe.sora.widget.CodeEditor
import java.lang.ref.WeakReference

/** Steuert das Editor-Widget von außen (Rückgängig, Zwischenablage, Sprünge, Auswahl). */
class EditorController {

    private var surfaceRef: WeakReference<EditorSurface>? = null

    /** Compose-beobachtbar, damit die Toolbar-Buttons nach jeder Änderung neu bewertet werden. */
    var canUndoState by mutableStateOf(false)
        private set
    /** Zustand für „Wiederholen“ (Compose-beobachtbar). */
    var canRedoState by mutableStateOf(false)
        private set

    private val surface: EditorSurface? get() = surfaceRef?.get()

    /** Verbindet den Controller mit dem Sora-Editor. */
    internal fun attach(editor: CodeEditor) = attach(SoraEditorSurface(editor))

    /** Verbindet den Controller mit einem beliebigen Editor-Widget. */
    internal fun attach(surface: EditorSurface) {
        surfaceRef = WeakReference(surface)
        refreshUndoRedo()
    }

    /** Nach Text-/Undo-/Redo-Änderungen aufrufen. */
    internal fun refreshUndoRedo() {
        canUndoState = surface?.canUndo() ?: false
        canRedoState = surface?.canRedo() ?: false
    }

    /** Löst die Verbindung. */
    internal fun detach() {
        surfaceRef?.clear()
        surfaceRef = null
    }

    private inline fun withEditor(block: (EditorSurface) -> Unit) {
        surface?.let(block)
    }

    /** Macht die letzte Änderung rückgängig. */
    fun undo() { withEditor { it.undo() }; refreshUndoRedo() }
    /** Stellt die letzte rückgängig gemachte Änderung wieder her. */
    fun redo() { withEditor { it.redo() }; refreshUndoRedo() }
    /** Ob Rückgängig möglich ist. */
    fun canUndo(): Boolean = surface?.canUndo() ?: false
    /** Ob Wiederholen möglich ist. */
    fun canRedo(): Boolean = surface?.canRedo() ?: false

    /** Wählt den gesamten Text. */
    fun selectAll() = withEditor { it.selectAll() }
    /** Schneidet die Auswahl aus. */
    fun cut() = withEditor { it.cut() }
    /** Kopiert die Auswahl. */
    fun copy() = withEditor { it.copy() }
    /** Fügt die Zwischenablage ein. */
    fun paste() = withEditor { it.paste() }

    /** Fügt [text] an der aktuellen Cursor-Position ein (bzw. ersetzt die aktive Auswahl). */
    fun insertText(text: String) = insertText(text, text.length)

    /** Wie [insertText], setzt den Cursor danach [cursorOffset] Zeichen hinter den Einfügebeginn. */
    fun insertText(text: String, cursorOffset: Int) = withEditor { editor ->
        val (s, e) = editor.selection
        editor.replace(s, e, text)
        val newPos = s + cursorOffset.coerceIn(0, text.length)
        selectRange(newPos, newPos)
    }

    /** Hebt alle Treffer der Suche im Editor hervor; leere Suche oder ungültiger Regex entfernt die Hervorhebung. */
    fun highlightMatches(query: String, caseSensitive: Boolean, regex: Boolean, wholeWord: Boolean) =
        withEditor { it.highlightMatches(query, caseSensitive, regex, wholeWord) }

    /** Entfernt die Hervorhebung der Suchtreffer. */
    fun clearMatchHighlights() = withEditor { it.clearMatchHighlights() }

    /** Bewegt den Cursor um [delta] Zeichen (hebt eine Auswahl auf). */
    fun moveCursor(delta: Int) = withEditor { editor ->
        val (s, e) = editor.selection
        val pos = (if (delta < 0) s else e) + delta
        selectRange(pos, pos)
    }

    /** Springt zur Zeile. */
    fun jumpToLine(line: Int) = jumpToPosition(line, 0)

    /** Springt zu Zeile und Spalte. */
    fun jumpToPosition(line: Int, column: Int) = withEditor { editor ->
        val offset = editor.offsetOf(line, column)
        editor.select(offset, offset)
    }

    /** Liefert 0-basierte (Zeile, Spalte) der aktuellen Cursorposition. */
    fun getCursorLineAndColumn(): Pair<Int, Int>? = surface?.let { it.positionOf(it.selection.first) }

    /** Liefert das Wort unter dem Cursor (für Rename/Definition/References). */
    fun getWordAtCursor(): String? = surface?.let { editor ->
        val text = editor.text
        val cursor = editor.selection.first
        if (cursor !in 0..text.length) return null
        var start = cursor
        while (start > 0 && (text[start - 1].isLetterOrDigit() || text[start - 1] == '_')) {
            start--
        }
        var end = cursor
        while (end < text.length && (text[end].isLetterOrDigit() || text[end] == '_')) {
            end++
        }
        if (start < end) text.substring(start, end) else null
    }

    /** Springt zu 0-basierter [line]/[column] und markiert [length] Zeichen (Projektsuche-Treffer). */
    fun jumpToMatch(line: Int, column: Int, length: Int) = withEditor { editor ->
        val start = editor.offsetOf(line, column)
        val end = editor.offsetOf(line, column + length)
        editor.select(start, end)
    }

    /** Aktueller Text oder `null`. */
    fun currentText(): String? = surface?.text

    /** `(start, end)` der Auswahl als Offsets; bei reinem Cursor `start == end`. */
    fun selection(): Pair<Int, Int>? = surface?.selection

    /** Ob Text ausgewählt ist. */
    fun hasSelection(): Boolean = surface?.selection?.let { it.first != it.second } ?: false

    /** Liefert die aktive Auswahl als [LspRange] (0-basiert) oder null, wenn keine Auswahl vorliegt. */
    fun getSelectionLspRange(): LspRange? = surface?.let { editor ->
        val (a, b) = editor.selection
        if (a == b) return null
        val (sl, sc) = editor.positionOf(minOf(a, b))
        val (el, ec) = editor.positionOf(maxOf(a, b))
        LspRange(start = LspPosition(sl, sc), end = LspPosition(el, ec))
    }

    /** Wählt den Bereich [start, end). */
    fun selectRange(start: Int, end: Int) = withEditor { editor ->
        val len = editor.text.length
        val s = start.coerceIn(0, len)
        editor.select(s, end.coerceIn(s, len))
    }

    /** Wendet einen [TextEdit] aus :libs:code-tools an (Undo-fähig) und setzt danach die Auswahl. */
    fun applyEdit(edit: TextEdit) = withEditor { editor ->
        editor.replace(edit.replaceStart, edit.replaceEnd, edit.replacement)
        selectRange(edit.selStart, edit.selEnd)
    }

    /**
     * Ersetzt den gesamten Text durch [newText], tastet aber nur den geänderten Mittelteil an
     * (gemeinsames Präfix/Suffix bleibt) — Cursor, Scrollposition und Undo-Stack bleiben sinnvoll erhalten.
     */
    fun applyTextChange(newText: String) = withEditor { editor ->
        val old = editor.text
        if (old == newText) return@withEditor
        val (cursorStart, cursorEnd) = editor.selection
        var prefix = 0
        val maxPrefix = minOf(old.length, newText.length)
        while (prefix < maxPrefix && old[prefix] == newText[prefix]) prefix++
        var suffix = 0
        val maxSuffix = minOf(old.length, newText.length) - prefix
        while (suffix < maxSuffix && old[old.length - 1 - suffix] == newText[newText.length - 1 - suffix]) suffix++
        editor.replace(prefix, old.length - suffix, newText.substring(prefix, newText.length - suffix))
        val newCursorStart = mapCursorOffset(cursorStart, old.length, prefix, suffix, newText.length)
        val newCursorEnd = mapCursorOffset(cursorEnd, old.length, prefix, suffix, newText.length)
        selectRange(newCursorStart, newCursorEnd)
    }

    /**
     * Sortiert/dedupliziert (und entfernt optional unbenutzte) Kotlin-Imports sofort im Editor.
     * @return `true`, wenn sich der Text geändert hat.
     */
    fun organizeImports(removeUnused: Boolean): Boolean {
        val text = currentText() ?: return false
        val organized = KotlinImportOrganizer.organize(text, removeUnused) ?: return false
        applyTextChange(organized)
        return true
    }

    /** Farben des aktiven Editor-Themes für Hover-Anzeigen. */
    fun hoverPalette(): HoverPalette? = surface?.hoverPalette()

    /** Führt einen reinen Zeilenbefehl (Kommentar, Einrücken, Duplizieren …) auf der aktuellen Auswahl aus. */
    fun runLineCommand(command: (text: String, selStart: Int, selEnd: Int) -> TextEdit?) {
        val text = currentText() ?: return
        val (s, e) = selection() ?: return
        command(text, s, e)?.let(::applyEdit)
    }

    /** Schaltet den Zeilenumbruch um. */
    fun toggleWordWrap() = withEditor { it.toggleWordWrap() }

    /** Faltbereich an der Cursorzeile (oder den sie umschließenden) ein- bzw. ausklappen. */
    fun toggleFoldAtCursor() = withEditor { it.toggleFoldAtCursor() }

    /** Alle Faltbereiche einklappen. */
    fun foldAll() = withEditor { it.foldAll() }

    /** Alle Faltbereiche ausklappen. */
    fun unfoldAll() = withEditor { it.unfoldAll() }

    /** Lesezeichen an der Cursorzeile umschalten. */
    fun toggleBookmarkAtCursor() = withEditor { it.toggleBookmarkAtCursor() }

    /** Zum nächsten Lesezeichen springen. */
    fun nextBookmark() = withEditor { it.nextBookmark() }

    /** Zum vorherigen Lesezeichen springen. */
    fun previousBookmark() = withEditor { it.previousBookmark() }

    /** Alle Lesezeichen der Datei entfernen. */
    fun clearBookmarks() = withEditor { it.clearBookmarks() }

    /** Textgröße in sp — Persistenz erfolgt separat über EditorConfig (:feature:settings). */
    fun setTextSizeSp(sizeSp: Float) = withEditor { it.setTextSizeSp(sizeSp.coerceIn(6f, 48f)) }

    /** Aktuelle Schriftgröße in sp. */
    fun currentTextSizeSp(): Float = surface?.textSizeSp ?: 14f
}

/**
 * Berechnet die neue Cursorposition nach einer Differenz-Anwendung ([prefix], [suffix]).
 * - Cursor vor der Änderung: Position bleibt identisch.
 * - Cursor nach der Änderung: Position verschiebt sich um die Textlängen-Differenz.
 * - Cursor innerhalb der Änderung: Lineare Interpolation im geänderten Mittelbereich.
 */
internal fun mapCursorOffset(
    oldCursor: Int,
    oldLen: Int,
    prefix: Int,
    suffix: Int,
    newLen: Int
): Int {
    if (oldCursor <= prefix) return oldCursor
    val oldMiddleEnd = oldLen - suffix
    if (oldCursor >= oldMiddleEnd) {
        val delta = newLen - oldLen
        return (oldCursor + delta).coerceIn(0, newLen)
    }
    val oldMiddleLen = oldMiddleEnd - prefix
    val newMiddleLen = (newLen - suffix) - prefix
    if (oldMiddleLen <= 0) return (prefix + newMiddleLen).coerceIn(0, newLen)
    val ratio = (oldCursor - prefix).toDouble() / oldMiddleLen
    val mapped = prefix + (ratio * newMiddleLen).toInt()
    return mapped.coerceIn(0, newLen)
}
