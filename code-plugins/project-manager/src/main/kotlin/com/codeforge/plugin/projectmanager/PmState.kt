package com.codeforge.plugin.projectmanager

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_api.PluginContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Zustand der Projektliste. */
@Immutable
data class PmUi(
    val saved: List<Project> = emptyList(),
    val found: List<Project> = emptyList(),
    val current: String? = null,
    val query: String = "",
    val loading: Boolean = false,
    val message: String? = null,
)

/** Lädt, speichert und öffnet Projekte (Favoriten, zuletzt geöffnet, gefunden). */
class PmState(private val scope: CoroutineScope, private val context: PluginContext, private val ide: IdeApi) {
    private val store = File(context.hostServices.homeDir, ".local/share/codeforge/project-manager.tsv")
    private val _ui = MutableStateFlow(PmUi())
    val ui: StateFlow<PmUi> = _ui.asStateFlow()

    fun load(current: String? = _ui.value.current) {
        _ui.update { it.copy(loading = true, current = current ?: it.current) }
        scope.launch {
            val (saved, found) = withContext(Dispatchers.IO) {
                val saved = runCatching { Projects.parse(store.readText()) }.getOrDefault(emptyList())
                    .map { it.copy(type = typeOf(it.path)) }
                val found = Projects.scan(roots(current, saved), depth()).filter { f -> saved.none { it.path == f.path } }
                saved to found
            }
            _ui.update { it.copy(saved = saved, found = found, loading = false) }
        }
    }

    fun query(q: String) = _ui.update { it.copy(query = q) }

    fun dismissMessage() = _ui.update { it.copy(message = null) }

    /** Vom Projekt-Ereignis: Projekt als zuletzt geöffnet merken. */
    fun opened(path: String) = save(Projects.touch(_ui.value.saved, path, System.currentTimeMillis())) { it.copy(current = path) }

    fun toggleFavorite(project: Project) = save(Projects.toggleFavorite(_ui.value.saved, project)) {
        it.copy(found = it.found.filter { f -> f.path != project.path })
    }

    fun remove(project: Project) = save(_ui.value.saved.filter { it.path != project.path }) { it }

    fun open(project: Project) {
        if (!File(project.path).isDirectory) {
            _ui.update { it.copy(message = "Ordner nicht gefunden: ${project.path}") }
            return
        }
        opened(project.path)
        ide.navigation.navigate(IdeNavTarget.OpenProject(project.path))
    }

    private fun save(list: List<Project>, also: (PmUi) -> PmUi) {
        val typed = list.map { it.copy(type = it.type ?: typeOf(it.path)) }
        _ui.update { also(it.copy(saved = typed)) }
        scope.launch(Dispatchers.IO) {
            runCatching {
                store.parentFile?.mkdirs()
                store.writeText(Projects.serialize(typed))
            }
        }
    }

    private fun typeOf(path: String): String? = File(path).list()?.toSet()?.let { Projects.type(it) }

    /** Suchordner: Einstellung „roots“ oder die Elternordner bekannter Projekte. */
    private fun roots(current: String?, saved: List<Project>): List<File> {
        val home = context.hostServices.homeDir
        val configured = context.settings().getString("roots").split(',').map { it.trim() }.filter { it.isNotEmpty() }
            .map { File(if (it.startsWith("~/")) home + it.substring(1) else it) }
        if (configured.isNotEmpty()) return configured
        return (listOfNotNull(current) + saved.map { it.path }).mapNotNull { File(it).parentFile }.distinct().take(MAX_ROOTS)
    }

    private fun depth(): Int = context.settings().getString("depth").toIntOrNull()?.coerceIn(1, MAX_DEPTH) ?: DEFAULT_DEPTH

    private companion object {
        const val MAX_ROOTS = 6
        const val MAX_DEPTH = 4
        const val DEFAULT_DEPTH = 2
    }
}
