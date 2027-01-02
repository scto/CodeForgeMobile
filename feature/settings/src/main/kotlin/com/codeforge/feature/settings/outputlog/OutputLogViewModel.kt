// Modul: :feature:settings
package com.codeforge.feature.settings.outputlog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.repository.OutputViewSettingsRepository
import com.codeforge.core.domain.runtime.withPane
import com.codeforge.core.domain.runtime.withToneColor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** ViewModel der Seite „Log-Ausgabe“ (Build & Ausführen): Darstellung von Build, Logcat, Problemen und Tests. */
@HiltViewModel
class OutputLogViewModel @Inject constructor(
    private val repository: OutputViewSettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OutputLogState(settings = repository.settings.value))

    /** UI-Zustand. */
    val uiState: StateFlow<OutputLogState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { repository.settings.collect { s -> _uiState.update { it.copy(settings = s) } } }
    }

    /** Verarbeitet eine Aktion der Oberfläche. */
    fun onEvent(event: OutputLogEvent) {
        when (event) {
            is OutputLogEvent.SelectPane -> {
                _uiState.update { it.copy(pane = event.pane) }
            }
            is OutputLogEvent.EditTone -> {
                _uiState.update { it.copy(editingTone = event.tone) }
            }
            is OutputLogEvent.SetOption -> {
                val pane = _uiState.value.pane
                save { it.withPane(pane) { p -> OutputOptions.with(p, event.option, event.value) } }
            }
            is OutputLogEvent.SetToneColor -> {
                _uiState.update { it.copy(editingTone = null) }
                save { it.withToneColor(event.tone, event.argb) }
            }
            OutputLogEvent.ResetColors -> {
                save { it.copy(toneColors = emptyMap()) }
            }
        }
    }

    private fun save(change: (com.codeforge.core.domain.runtime.OutputViewSettings) -> com.codeforge.core.domain.runtime.OutputViewSettings) {
        // Sofort anzeigen, dann speichern (der Fluss des Repositorys bestätigt denselben Stand).
        _uiState.update { it.copy(settings = change(it.settings)) }
        viewModelScope.launch { repository.update(change) }
    }
}
