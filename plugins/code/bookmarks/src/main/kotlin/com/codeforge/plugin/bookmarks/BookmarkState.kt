// Plugin: Lesezeichen – Zustand, Ablage je Projekt und Sprünge.
package com.codeforge.plugin.bookmarks

import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lesezeichen des geöffneten Projekts. */
data class BookmarkUi(val root: String? = null, val items: List<Bookmark> = emptyList())

class BookmarkState(private val scope: CoroutineScope, private val ide: IdeApi, private val homeDir: String) {
    private val _ui = MutableStateFlow(BookmarkUi())
    val ui: StateFlow<BookmarkUi> = _ui.asStateFlow()

    /** Lädt die Lesezeichen des aktuellen Projekts (beim Öffnen oder Wechsel). */
    fun load(root: String? = ide.files.projectRoot()) {
        if (root == null) {
            _ui.value = BookmarkUi()
            return
        }
        scope.launch {
            val items = withContext(Dispatchers.IO) { runCatching { Bookmarks.decode(fileOf(root).readText()) }.getOrDefault(emptyList()) }
            _ui.value = BookmarkUi(root, items)
        }
    }

    /** Setzt/entfernt das Lesezeichen in der Cursorzeile der aktiven Datei. */
    fun toggleAtCaret() {
        val snap = ide.editor.snapshot()
        val path = snap.path ?: return
        val rel = relative(path) ?: return
        val line = snap.text.take(snap.caret.coerceIn(0, snap.text.length)).count { it == '\n' }
        val text = snap.text.lineSequence().drop(line).firstOrNull().orEmpty()
        update { Bookmarks.toggle(it, rel, line, text) }
    }

    /** Springt zum nächsten bzw. vorherigen Lesezeichen. */
    fun jump(forward: Boolean) {
        val snap = ide.editor.snapshot()
        val line = snap.text.take(snap.caret.coerceIn(0, snap.text.length)).count { it == '\n' }
        Bookmarks.neighbour(_ui.value.items, snap.path?.let(::relative), line, forward)?.let(::open)
    }

    /** Öffnet [bookmark] im Editor. */
    fun open(bookmark: Bookmark) {
        val root = _ui.value.root ?: return
        scope.launch { ide.editor.open(File(root, bookmark.relativePath).absolutePath, bookmark.line, 0) }
    }

    fun remove(bookmark: Bookmark) = update { it - bookmark }

    /** Entfernt alle Lesezeichen der aktiven Datei (oder mit [all] des Projekts). */
    fun clear(all: Boolean) {
        val rel = ide.editor.snapshot().path?.let(::relative)
        update { list -> if (all) emptyList() else list.filterNot { it.relativePath == rel } }
    }

    /** Lesezeichen von [path] nach dem Text [text] nachführen (beim Speichern und für die Zeilenhinweise). */
    fun relocate(path: String, text: String) {
        val rel = relative(path) ?: return
        if (_ui.value.items.none { it.relativePath == rel }) return
        val moved = Bookmarks.relocate(_ui.value.items, rel, text.lines())
        if (moved != _ui.value.items) update { moved }
    }

    /** Zeilen (ab 0) der Lesezeichen in [path]. */
    fun linesOf(path: String): List<Bookmark> {
        val rel = relative(path) ?: return emptyList()
        return _ui.value.items.filter { it.relativePath == rel }
    }

    private fun update(change: (List<Bookmark>) -> List<Bookmark>) {
        val root = _ui.value.root ?: ide.files.projectRoot() ?: return
        val next = Bookmarks.sorted(change(_ui.value.items))
        _ui.value = BookmarkUi(root, next)
        scope.launch(Dispatchers.IO) {
            runCatching { fileOf(root).apply { parentFile?.mkdirs() }.writeText(Bookmarks.encode(next)) }
        }
    }

    private fun relative(path: String): String? {
        val root = (_ui.value.root ?: ide.files.projectRoot())?.trimEnd('/') ?: return null
        val abs = File(path).absolutePath
        return abs.takeIf { it.startsWith("$root/") }?.removePrefix("$root/")
    }

    private fun fileOf(root: String): File {
        val name = File(root).name.replace(Regex("[^A-Za-z0-9._-]"), "_").ifEmpty { "projekt" }
        return File(homeDir, "$STORE_DIR/$name-${Integer.toHexString(root.trimEnd('/').hashCode())}.tsv")
    }

    private companion object {
        const val STORE_DIR = ".local/share/codeforge/bookmarks"
    }
}
