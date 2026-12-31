// Plugin: Empfehlungen – Zustand: Workspace scannen, installierte Plugins abfragen, extensions.json pflegen
package com.codeforge.plugin.recommendations

import com.codeforge.core.domain.config.WorkspaceExtensions
import com.codeforge.libs.plugin_api.IdeApi
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Ergebnis eines Durchlaufs. */
data class RecommendationsResult(
    val root: String? = null,
    val items: List<Recommendation> = emptyList(),
    val scanning: Boolean = false,
    val message: String? = null,
)

/** Hält die Empfehlungen des geöffneten Workspace; [onChange] meldet die Zahl offener Empfehlungen (Statusleiste). */
class RecommendationsState(
    private val scope: CoroutineScope,
    private val ide: IdeApi,
    private val onChange: (open: Int) -> Unit,
) {
    private val _result = MutableStateFlow(RecommendationsResult())
    val result: StateFlow<RecommendationsResult> = _result.asStateFlow()

    /** Workspace [root] neu durchsuchen (null = geöffnetes Projekt). */
    fun refresh(root: String? = null) {
        val dir = root ?: ide.files.projectRoot() ?: run {
            _result.value = RecommendationsResult(message = "Kein Projekt geöffnet")
            onChange(0)
            return
        }
        _result.update { it.copy(root = dir, scanning = true, message = null) }
        scope.launch {
            val facts = withContext(Dispatchers.IO) { Recommender.scan(File(dir)) }
            val installed = Recommender.parseInstalled(runCatching { ide.commands.execute(INSTALLED) }.getOrNull())
            val items = Recommender.recommend(facts, installed)
            _result.value = RecommendationsResult(dir, items, scanning = false)
            onChange(items.count { !it.installed })
        }
    }

    /** Öffnet den Store mit [id] als Suche. */
    fun install(id: String) {
        scope.launch {
            runCatching { ide.commands.execute(STORE, mapOf("query" to id)) }
                .onFailure { e -> _result.update { it.copy(message = "Store nicht erreichbar: ${e.message}") } }
        }
    }

    /** In `.codeforge/extensions.json` empfehlen (für alle, die den Workspace öffnen). */
    fun recommendForWorkspace(id: String) = editExtensions { WorkspaceExtensions.withRecommendation(it, id, recommend = true) }

    /** Vorschlag für diesen Workspace ausblenden (`unwantedRecommendations`). */
    fun hide(id: String) = editExtensions { text ->
        val removed = WorkspaceExtensions.withRecommendation(text, id, recommend = false)
        WorkspaceExtensions.withUnwanted(removed, id, unwanted = true)
    }

    private fun editExtensions(change: (String?) -> String) {
        val root = _result.value.root ?: return
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(root, ".codeforge/${WorkspaceExtensions.FILE_NAME}")
                    f.parentFile?.mkdirs()
                    f.writeText(change(f.takeIf { it.isFile }?.readText()))
                }.isSuccess
            }
            if (ok) refresh(root) else _result.update { it.copy(message = "extensions.json konnte nicht geschrieben werden") }
        }
    }

    private companion object {
        const val INSTALLED = "cfm.plugins.installed"
        const val STORE = "cfm.store.open"
    }
}
