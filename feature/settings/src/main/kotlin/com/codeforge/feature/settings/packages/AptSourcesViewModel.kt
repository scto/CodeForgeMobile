/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings.packages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.model.AptSource
import com.codeforge.core.domain.model.AptSources
import com.codeforge.core.domain.model.PackageEvent
import com.codeforge.core.domain.repository.AptSourceRepository
import com.codeforge.core.domain.repository.PackageRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** ViewModel der Seite „Paketquellen“: APT-Repos anlegen, bearbeiten, löschen, ein- und ausschalten. */
@HiltViewModel
class AptSourcesViewModel @Inject constructor(
    private val sources: AptSourceRepository,
    private val packages: PackageRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AptSourcesState())
    /** UI-Zustand. */
    val uiState: StateFlow<AptSourcesState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<AptSourcesEffect>(extraBufferCapacity = 8)
    /** Einmalige Effekte. */
    val effect: SharedFlow<AptSourcesEffect> = _effect.asSharedFlow()

    init {
        reload()
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: AptSourcesEvent) {
        when (event) {
            is AptSourcesEvent.Toggle -> find(event.id)?.let { persist(it.copy(enabled = event.enabled)) }
            is AptSourcesEvent.Edit -> find(event.id)?.let { s -> _uiState.update { it.copy(draft = s.toDraft()) } }
            is AptSourcesEvent.Add -> _uiState.update {
                it.copy(draft = event.preset?.toDraft(isNew = true) ?: AptSourceDraft())
            }
            is AptSourcesEvent.AddPreset -> addPreset(event.preset)
            is AptSourcesEvent.DraftChanged -> _uiState.update { it.copy(draft = event.draft.copy(error = null)) }
            AptSourcesEvent.SaveDraft -> saveDraft()
            AptSourcesEvent.CancelDraft -> _uiState.update { it.copy(draft = null) }
            is AptSourcesEvent.DeleteRequested -> _uiState.update { it.copy(pendingDelete = find(event.id)) }
            AptSourcesEvent.DeleteDismissed -> _uiState.update { it.copy(pendingDelete = null) }
            AptSourcesEvent.DeleteConfirmed -> confirmDelete()
            AptSourcesEvent.RefreshIndex -> refreshIndex()
            AptSourcesEvent.Reload -> reload()
        }
    }

    private fun find(id: String): AptSource? = _uiState.value.sources.firstOrNull { it.id == id }

    private fun reload() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, editable = sources.isEditable) }
            sources.list()
                .onSuccess { list -> _uiState.update { it.copy(sources = list) } }
                .onFailure { say(it.message ?: Res.string(R.string.aptsrc_load_failed)) }
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    private fun addPreset(preset: AptSource) {
        val taken = _uiState.value.sources.map { it.id }.toSet()
        val id = if (preset.id in taken) AptSources.idFor(preset.name, taken + AptSources.MAIN_ID) else preset.id
        persist(preset.copy(id = id), added = true)
    }

    private fun saveDraft() {
        val draft = _uiState.value.draft ?: return
        val taken = _uiState.value.sources.map { it.id }.filter { it != draft.originalId }.toSet()
        val source = draft.toSource(taken)
        val error = AptSources.validate(source, taken)
        if (error != null) {
            _uiState.update { it.copy(draft = draft.copy(error = error)) }
            return
        }
        _uiState.update { it.copy(draft = null) }
        persist(source, previousId = draft.originalId, added = draft.originalId == null)
    }

    private fun persist(source: AptSource, previousId: String? = null, added: Boolean = false) {
        viewModelScope.launch {
            sources.save(source, previousId)
                .onSuccess {
                    _uiState.update { it.copy(dirty = true) }
                    if (added) say(Res.string(R.string.aptsrc_added, source.name))
                }
                .onFailure { say(Res.string(R.string.aptsrc_save_failed, it.message.orEmpty())) }
            reload()
        }
    }

    private fun confirmDelete() {
        val target = _uiState.value.pendingDelete ?: return
        _uiState.update { it.copy(pendingDelete = null) }
        viewModelScope.launch {
            sources.delete(target.id)
                .onSuccess {
                    _uiState.update { it.copy(dirty = true) }
                    say(Res.string(R.string.aptsrc_deleted, target.name))
                }
                .onFailure { say(Res.string(R.string.aptsrc_save_failed, it.message.orEmpty())) }
            reload()
        }
    }

    private fun refreshIndex() {
        if (_uiState.value.refreshing != null) return
        _uiState.update { it.copy(refreshing = 0) }
        viewModelScope.launch {
            packages.refreshIndex().collect { event ->
                when (event) {
                    is PackageEvent.Progress -> {
                        _uiState.update { it.copy(refreshing = event.percent) }
                    }
                    is PackageEvent.Success -> {
                        _uiState.update { it.copy(dirty = false) }
                        say(Res.string(R.string.pkgmgr_index_updated))
                    }
                    is PackageEvent.Error -> {
                        say(event.exception.message ?: Res.string(R.string.aptsrc_refresh_failed))
                    }
                }
            }
            _uiState.update { it.copy(refreshing = null) }
        }
    }

    private fun say(message: String) {
        _effect.tryEmit(AptSourcesEffect.ShowSnackbar(message))
    }
}
