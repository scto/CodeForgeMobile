/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.model.SdkInstallEvent
import com.codeforge.core.domain.repository.LinuxDistro
import com.codeforge.core.domain.repository.TermuxEnvironmentRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Zustand der Auswahl „Linux-Umgebung“ (Termux oder Ubuntu per PRoot). */
@Immutable
data class LinuxEnvironmentUiState(
    val active: LinuxDistro = LinuxDistro.TERMUX,
    val ubuntuInstalled: Boolean = false,
    val termuxInstalled: Boolean = false,
    val installing: Boolean = false,
    val percent: Int = 0,
    val message: String = "",
    val error: String? = null,
)

/** Ereignisse der Karte „Linux-Umgebung“. */
sealed interface LinuxEnvironmentUiEvent {
    /** Umgebung wählen (Ubuntu nur, wenn eingerichtet). */
    data class Select(val distro: LinuxDistro) : LinuxEnvironmentUiEvent

    /** Ubuntu installieren und danach aktivieren. */
    data object InstallUbuntu : LinuxEnvironmentUiEvent

    /** Status neu lesen. */
    data object Refresh : LinuxEnvironmentUiEvent
}

/** ViewModel der Karte „Linux-Umgebung“ in den Terminal-Einstellungen. */
@HiltViewModel
class LinuxEnvironmentViewModel @Inject constructor(
    private val repository: TermuxEnvironmentRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(read())

    /** Aktueller Zustand. */
    val uiState: StateFlow<LinuxEnvironmentUiState> = _uiState.asStateFlow()

    private var installJob: Job? = null

    /** Verarbeitet ein Ereignis. */
    fun onEvent(event: LinuxEnvironmentUiEvent) {
        when (event) {
            is LinuxEnvironmentUiEvent.Select -> select(event.distro)
            LinuxEnvironmentUiEvent.InstallUbuntu -> install()
            LinuxEnvironmentUiEvent.Refresh -> _uiState.update { read().copy(installing = it.installing, percent = it.percent, message = it.message) }
        }
    }

    private fun select(distro: LinuxDistro) {
        if (installJob?.isActive == true) return
        if (distro == LinuxDistro.UBUNTU && !repository.isUbuntuInstalled()) {
            install()
            return
        }
        repository.setActiveDistro(distro)
        _uiState.update { read() }
    }

    private fun install() {
        if (installJob?.isActive == true) return
        _uiState.update { it.copy(installing = true, percent = 0, message = "", error = null) }
        installJob = viewModelScope.launch {
            repository.installUbuntu().collect { e ->
                when (e) {
                    is SdkInstallEvent.Progress -> {
                        _uiState.update { it.copy(percent = e.percent, message = e.message) }
                    }
                    is SdkInstallEvent.Success -> {
                        repository.setActiveDistro(LinuxDistro.UBUNTU)
                        _uiState.update { read() }
                    }
                    is SdkInstallEvent.Error -> {
                        _uiState.update { read().copy(error = e.exception.message ?: e.exception.javaClass.simpleName) }
                    }
                    else -> {}
                }
            }
            _uiState.update { it.copy(installing = false) }
        }
    }

    private fun read() = LinuxEnvironmentUiState(
        active = repository.activeDistro(),
        ubuntuInstalled = repository.isUbuntuInstalled(),
        termuxInstalled = repository.isTermuxInstalled(),
    )
}
