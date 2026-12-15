// Plugin: Todo Tree
package com.codeforge.plugin.todotree

import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ergebnis der Suche. */
data class TodoResult(
    val root: String? = null,
    val items: List<TodoItem> = emptyList(),
    val scanning: Boolean = false,
    val tags: List<String> = TodoSettings.DEFAULT_TAGS
)

/** Zustand der Seitenleiste; Dateizugriffe laufen auf Dispatchers.IO. */
class TodoState(
    private val scope: CoroutineScope,
    private val ide: IdeApi,
    private val settings: () -> TodoSettings
) {
    private val _result = MutableStateFlow(TodoResult())
    /** Aktuelle Treffer. */
    val result: StateFlow<TodoResult> = _result.asStateFlow()
    private var job: Job? = null

    /** Durchsucht das Projekt [root] (`null` = aktuelles Projekt). */
    fun scan(root: String? = ide.files.projectRoot()) {
        val dir = root?.let(::File)?.takeIf { it.isDirectory } ?: return
        job?.cancel()
        val s = settings()
        _result.update { it.copy(root = dir.absolutePath, scanning = true, tags = s.tags) }
        job = scope.launch {
            val items = withContext(Dispatchers.IO) { TodoScanner.scan(dir, s) { !isActive } }
            _result.update { it.copy(items = items, scanning = false) }
        }
    }

    /** Liest nur [path] neu (nach dem Speichern). */
    fun rescanFile(path: String) {
        val root = _result.value.root ?: return
        if (!path.startsWith(root)) return
        scope.launch {
            val s = settings()
            val fresh = withContext(Dispatchers.IO) {
                File(path).takeIf { it.isFile && it.length() <= s.maxFileBytes }
                    ?.let { runCatching { it.readText() }.getOrNull() }
                    ?.let { TodoScanner.scanText(path, it, TodoScanner.pattern(s.tags)) }
                    .orEmpty()
            }
            _result.update { r -> r.copy(items = r.items.filterNot { it.path == path } + fresh) }
        }
    }

    /** Öffnet den Treffer im Editor. */
    fun open(item: TodoItem) {
        scope.launch { ide.editor.open(item.path, item.line, 0) }
    }
}
