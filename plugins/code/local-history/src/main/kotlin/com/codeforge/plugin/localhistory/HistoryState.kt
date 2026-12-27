// Plugin: Lokale Historie – Zustand und Arbeit (Datei-IO und Diffs auf Dispatchers.IO/Default).
package com.codeforge.plugin.localhistory

import com.codeforge.core.domain.extension.ide.IdeTextEdit
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zeile der Liste: Stand und Änderungen gegenüber der aktuellen Datei (nur für die neuesten berechnet). */
data class HistoryRow(val entry: HistoryEntry, val added: Int? = null, val removed: Int? = null)

/** Zustand von Seitenleiste und Bildschirm. */
data class HistoryUi(
    val path: String? = null,
    val relativePath: String? = null,
    val rows: List<HistoryRow> = emptyList(),
    val selected: HistoryEntry? = null,
    val diff: DiffResult? = null,
    val busy: Boolean = false,
    val message: String? = null,
)

/** Einstellungen aus der Plugin-Seite. */
data class HistorySettings(val enabled: Boolean, val limits: HistoryLimits, val exclude: Set<String>) {
    companion object {
        val DEFAULT_EXCLUDE = listOf("build", ".git", ".gradle", "node_modules", ".idea", ".kotlin", ".cxx", "target")
    }
}

class HistoryState(
    private val scope: CoroutineScope,
    private val context: PluginContext,
    private val ide: IdeApi,
    private val settings: () -> HistorySettings,
) {
    private val _ui = MutableStateFlow(HistoryUi())
    val ui: StateFlow<HistoryUi> = _ui.asStateFlow()
    private var refreshJob: Job? = null

    /** Speichert den gespeicherten Stand von [path] (aus dem Editor, sonst von der Platte). */
    fun record(path: String) {
        val s = settings()
        if (!s.enabled) return
        val rel = relative(path) ?: return
        if (rel.split('/').any { it in s.exclude }) return
        val snapshot = ide.editor.snapshot()
        scope.launch {
            val text = if (snapshot.path == path) snapshot.text else runCatching { withContext(Dispatchers.IO) { ide.files.read(path) } }.getOrNull()
            text ?: return@launch
            val stored = withContext(Dispatchers.IO) { store()?.record(rel, text, System.currentTimeMillis(), s.limits) }
            if (stored != null && _ui.value.path == path) refresh(path)
        }
    }

    /** Liest die Stände der Datei [path] (Standard: aktive Datei). */
    fun refresh(path: String? = ide.editor.snapshot().path) {
        refreshJob?.cancel()
        val rel = path?.let(::relative)
        if (path == null || rel == null) {
            _ui.value = HistoryUi()
            return
        }
        _ui.update { if (it.path == path) it.copy(busy = true) else HistoryUi(path, rel, busy = true) }
        refreshJob = scope.launch {
            val current = currentText(path)
            val rows = withContext(Dispatchers.Default) {
                val st = store() ?: return@withContext emptyList()
                st.entries(rel).mapIndexed { i, e ->
                    if (i >= STATS_FOR || current == null) {
                        HistoryRow(e)
                    } else {
                        val d = LineDiff.diff(st.read(e), current, 0)
                        HistoryRow(e, d.added, d.removed)
                    }
                }
            }
            _ui.update { it.copy(rows = rows, busy = false) }
        }
    }

    /** Wählt [entry] und berechnet den Diff Stand → aktuelle Datei. */
    fun select(entry: HistoryEntry) {
        val path = _ui.value.path ?: return
        _ui.update { it.copy(selected = entry, diff = null, busy = true) }
        scope.launch {
            val current = currentText(path).orEmpty()
            val diff = withContext(Dispatchers.Default) { runCatching { store()?.let { LineDiff.diff(it.read(entry), current) } }.getOrNull() }
            _ui.update { it.copy(diff = diff, busy = false, message = if (diff == null) "Stand nicht lesbar" else null) }
        }
    }

    /** Stellt [entry] wieder her; der aktuelle Inhalt wird vorher selbst als Stand gesichert. */
    fun restore(entry: HistoryEntry) {
        val path = _ui.value.path ?: return
        scope.launch {
            val ok = context.feedback().confirm(
                "Stand wiederherstellen?",
                "Die Datei wird auf den Stand vom ${HistoryFormat.absolute(entry.timestamp)} gesetzt. " +
                    "Der jetzige Inhalt bleibt als neuer Stand in der Historie.",
                "Wiederherstellen",
            )
            if (!ok) return@launch
            val text = withContext(Dispatchers.IO) { store()?.read(entry) } ?: return@launch
            val current = currentText(path)
            val rel = relative(path) ?: return@launch
            if (current != null) withContext(Dispatchers.IO) { store()?.record(rel, current, System.currentTimeMillis(), settings().limits) }
            val snapshot = ide.editor.snapshot()
            val done = if (snapshot.path == path) {
                ide.editor.applyEdits(path, listOf(IdeTextEdit(0, snapshot.text.length, text))) && ide.editor.save(path)
            } else {
                runCatching { ide.files.write(path, text) }.isSuccess
            }
            _ui.update { it.copy(message = if (done) "Wiederhergestellt" else "Wiederherstellen fehlgeschlagen") }
            refresh(path)
        }
    }

    /** Löscht alle Stände der aktiven Datei. */
    fun clearFile() {
        val ui = _ui.value
        val rel = ui.relativePath ?: return
        scope.launch {
            if (!context.feedback().confirm("Historie löschen?", "Alle ${ui.rows.size} Stände von $rel löschen.", "Löschen")) return@launch
            withContext(Dispatchers.IO) { store()?.clear(rel) }
            refresh(ui.path)
        }
    }

    fun dismissMessage() = _ui.update { it.copy(message = null) }

    private suspend fun currentText(path: String): String? {
        val snapshot = ide.editor.snapshot()
        if (snapshot.path == path) return snapshot.text
        return runCatching { withContext(Dispatchers.IO) { ide.files.read(path) } }.getOrNull()
    }

    private fun relative(path: String): String? {
        val root = ide.files.projectRoot()?.trimEnd('/') ?: return null
        val abs = File(path).absolutePath
        return abs.takeIf { it.startsWith("$root/") }?.removePrefix("$root/")
    }

    private fun store(): HistoryStore? {
        val root = ide.files.projectRoot() ?: return null
        return HistoryStore(File(context.hostServices.homeDir, "$STORE_DIR/${HistoryStore.projectKey(root)}"))
    }

    private companion object {
        const val STATS_FOR = 10
        const val STORE_DIR = ".local/share/codeforge/local-history"
    }
}
