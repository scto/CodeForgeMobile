package com.codeforge.feature.assetstudio

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.feature.assetstudio.logic.IconRepo
import com.codeforge.feature.assetstudio.logic.IconRepos
import com.codeforge.feature.assetstudio.logic.RepoIcon
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Zustand des Symbolkatalogs: Material (eingebaut) oder eine GitHub-Sammlung. */
@Immutable
data class IconCatalogUiState(
    val sources: List<IconRepo> = emptyList(),
    /** `null` = eingebaute Material-Symbole. */
    val selected: IconRepo? = null,
    val icons: List<RepoIcon> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val showAdd: Boolean = false,
)

/** Aktionen im Symbolkatalog. */
sealed interface IconCatalogIntent {
    /** Quelle wählen (`null` = Material). */
    data class Select(val repo: IconRepo?) : IconCatalogIntent
    /** Index der gewählten Sammlung neu von GitHub laden. */
    data object Refresh : IconCatalogIntent
    /** Sammlung hinzufügen (und wählen). */
    data class Add(val repo: IconRepo) : IconCatalogIntent
    /** Sammlung entfernen (samt Cache). */
    data class Remove(val repo: IconRepo) : IconCatalogIntent
    /** Dialog „Sammlung hinzufügen“. */
    data class ShowAdd(val show: Boolean) : IconCatalogIntent
}

/** ViewModel des Symbolkatalogs (Material + Icon-Sammlungen aus GitHub). */
@HiltViewModel
class IconCatalogViewModel @Inject constructor(private val store: IconRepoStore) : ViewModel() {
    private val _state = MutableStateFlow(IconCatalogUiState())
    /** UI-Zustand. */
    val state: StateFlow<IconCatalogUiState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            val sources = withContext(Dispatchers.IO) { store.sources() }
            _state.update { it.copy(sources = sources) }
        }
    }

    /** Verarbeitet eine Aktion. */
    fun onIntent(intent: IconCatalogIntent) {
        when (intent) {
            is IconCatalogIntent.Select -> select(intent.repo, refresh = false)
            IconCatalogIntent.Refresh -> _state.value.selected?.let { select(it, refresh = true) }
            is IconCatalogIntent.Add -> add(intent.repo)
            is IconCatalogIntent.Remove -> remove(intent.repo)
            is IconCatalogIntent.ShowAdd -> _state.update { it.copy(showAdd = intent.show) }
        }
    }

    /** Vorschau-Vektor eines Icons der gewählten Sammlung (blockierend, aus Dispatchers.IO). */
    suspend fun preview(repo: IconRepo, icon: RepoIcon): ImageVector? = withContext(Dispatchers.IO) { store.vector(repo, icon) }

    private fun select(repo: IconRepo?, refresh: Boolean) {
        loadJob?.cancel()
        _state.update { it.copy(selected = repo, icons = emptyList(), error = null, loading = repo != null) }
        if (repo == null) return
        loadJob = viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { store.index(repo, refresh) } }
            _state.update { s ->
                if (s.selected != repo) {
                    s
                } else {
                    s.copy(icons = result.getOrDefault(emptyList()), loading = false, error = result.exceptionOrNull()?.message)
                }
            }
        }
    }

    private fun add(repo: IconRepo) {
        val sources = _state.value.sources
        val next = if (sources.any { it.id == repo.id }) sources else sources + repo
        _state.update { it.copy(sources = next, showAdd = false) }
        viewModelScope.launch(Dispatchers.IO) { store.saveSources(next) }
        select(next.first { it.id == repo.id }, refresh = false)
    }

    private fun remove(repo: IconRepo) {
        val next = _state.value.sources.filterNot { it.id == repo.id }
        _state.update { it.copy(sources = next) }
        if (_state.value.selected?.id == repo.id) select(null, refresh = false)
        viewModelScope.launch(Dispatchers.IO) {
            store.saveSources(next)
            store.clear(repo)
        }
    }

    /** Noch nicht hinzugefügte Vorlagen. */
    fun presets(): List<IconRepo> = IconRepos.PRESETS.filter { p -> _state.value.sources.none { it.id == p.id } }
}
