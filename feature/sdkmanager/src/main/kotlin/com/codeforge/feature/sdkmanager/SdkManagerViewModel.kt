/**
 * Modul: :feature:sdkmanager
 * @author Thomas Schmid
 */
package com.codeforge.feature.sdkmanager

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.model.SdkInstallEvent
import com.codeforge.core.domain.model.ToolItem
import com.codeforge.core.domain.model.ToolType
import com.codeforge.core.domain.repository.SdkRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** ViewModel des SDK-Managers. */
@HiltViewModel
class SdkManagerViewModel @Inject constructor(
    private val sdkRepository: SdkRepository,
    private val queueRunner: SdkQueueRunner,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SdkManagerState())
    /** UI-Zustand. */
    val uiState: StateFlow<SdkManagerState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<SdkManagerEffect>()
    /** Einmalige Effekte. */
    val effect: SharedFlow<SdkManagerEffect> = _effect.asSharedFlow()

    init {
        // Wie der Store: sofort die zuletzt geladene Liste zeigen, dann im Hintergrund aktualisieren.
        viewModelScope.launch {
            sdkRepository.cachedPackages()?.let(::applyItems)
            refresh()
        }
        viewModelScope.launch {
            val tools = runCatching { sdkRepository.toolCatalog() }.getOrNull() ?: return@launch
            _uiState.update { it.copy(tools = tools) }
        }
        viewModelScope.launch { queueRunner.state.collect { q -> _uiState.update { it.copy(queue = q) } } }
        viewModelScope.launch {
            queueRunner.finished.collect { result ->
                refresh()
                val message = if (result.failed == 0) {
                    Res.string(R.string.sdkmanager_queue_finished, result.done)
                } else {
                    Res.string(R.string.sdkmanager_queue_failed, result.done)
                }
                _effect.emit(SdkManagerEffect.ShowSnackbar(message))
            }
        }
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: SdkManagerEvent) {
        when (event) {
            is SdkManagerEvent.CategorySelected ->
                _uiState.update { it.copy(selectedCategory = event.toolType, selectedId = null) }
            is SdkManagerEvent.ItemSelected ->
                _uiState.update { it.copy(selectedId = event.id.takeIf { id -> id != it.selectedId }) }
            SdkManagerEvent.InstallSelected -> installSelected()
            SdkManagerEvent.UninstallRequested ->
                _uiState.update { it.copy(pendingUninstallId = it.selectedItem?.takeIf { item -> item.isInstalled }?.id) }
            SdkManagerEvent.UninstallDismissed -> _uiState.update { it.copy(pendingUninstallId = null) }
            SdkManagerEvent.UninstallConfirmed -> {
                val id = _uiState.value.pendingUninstallId ?: return
                _uiState.update { it.copy(pendingUninstallId = null) }
                uninstall(id)
            }
            SdkManagerEvent.RefreshRemoteList -> refresh(force = true)
            else -> handleQueue(event)
        }
    }

    // Installationskette: vormerken, zurücknehmen, ausführen, Android-Version wechseln.
    private fun handleQueue(event: SdkManagerEvent) {
        when (event) {
            is SdkManagerEvent.QueueToggle -> _uiState.value.selectedItem?.let { queueRunner.toggle(it, event.action) }
            is SdkManagerEvent.QueueRemove -> queueRunner.remove(event.id)
            SdkManagerEvent.QueueUndo -> queueRunner.undo()
            SdkManagerEvent.QueueReset -> queueRunner.reset()
            SdkManagerEvent.QueueRun -> queueRunner.start()
            is SdkManagerEvent.QueueSwitchApi -> queueRunner.replace(SdkQueuePlanner.switchApi(_uiState.value::itemsOf, event.api))
            is SdkManagerEvent.QueueSheet -> _uiState.update { it.copy(queueSheetOpen = event.open) }
            else -> Unit
        }
    }

    private fun refresh(force: Boolean = false) = viewModelScope.launch {
        _uiState.update { it.copy(isLoading = true) }
        sdkRepository.listAvailablePackages(refresh = force)
            .onSuccess { items -> applyItems(items) }
            .onFailure { _effect.emit(SdkManagerEffect.ShowSnackbar(it.message ?: Res.string(R.string.sdkmanager_paketliste_konnte_nicht_geladen_werden))) }
        _uiState.update { it.copy(isLoading = false) }
    }

    private fun applyItems(items: List<ToolItem>) {
        // Flutter und Rust installieren die Store-Plugins „Flutter Full“ / „Rust Full“ (codeforge-env pkg flutter|rust)
        val grouped = items.filterNot { it.id.startsWith("flutter;") || it.id.startsWith("rust;") }.groupBy { categorize(it.id) }
        _uiState.update { state ->
            state.copy(
                jdkVersions = grouped[ToolType.JDK].orEmpty().sortedByVersionDescending(),
                cmdlineToolsVersions = grouped[ToolType.CMDLINE_TOOLS].orEmpty().sortedByVersionDescending(),
                platformToolsVersions = grouped[ToolType.PLATFORM_TOOLS].orEmpty().sortedByVersionDescending(),
                buildToolsVersions = grouped[ToolType.BUILD_TOOLS].orEmpty().sortedByVersionDescending(),
                platformVersions = grouped[ToolType.PLATFORM].orEmpty().sortedByVersionDescending(),
                ndkVersions = grouped[ToolType.NDK].orEmpty().sortedByVersionDescending(),
                cmakeVersions = grouped[ToolType.CMAKE].orEmpty().sortedByVersionDescending()
            )
        }
    }

    /** Installiert den gewählten Eintrag; ein vorhandener wird zuerst entfernt (Neuinstallation). */
    private fun installSelected() {
        val item = _uiState.value.selectedItem ?: return
        if (item.id in _uiState.value.activeDownloads) return
        _uiState.update { it.copy(activeDownloads = it.activeDownloads + (item.id to 0)) }
        viewModelScope.launch {
            if (item.isInstalled) {
                sdkRepository.uninstallSdkTool(item.id).onFailure {
                    _uiState.update { s -> s.copy(activeDownloads = s.activeDownloads - item.id) }
                    _effect.emit(SdkManagerEffect.ShowSnackbar(it.message ?: Res.string(R.string.common_deinstallation_fehlgeschlagen)))
                    return@launch
                }
            }
            sdkRepository.installSdkTool(item.id).collect { installEvent ->
                when (installEvent) {
                    is SdkInstallEvent.Progress ->
                        _uiState.update { it.copy(activeDownloads = it.activeDownloads + (item.id to installEvent.percent)) }

                    is SdkInstallEvent.Success -> {
                        _uiState.update { it.copy(activeDownloads = it.activeDownloads - item.id) }
                        _effect.emit(SdkManagerEffect.ShowSnackbar(Res.string(R.string.common_installiert, installEvent.packagePath)))
                        refresh()
                    }

                    is SdkInstallEvent.Error -> {
                        _uiState.update { it.copy(activeDownloads = it.activeDownloads - item.id) }
                        _effect.emit(SdkManagerEffect.ShowSnackbar(installEvent.exception.message ?: Res.string(R.string.common_installation_fehlgeschlagen)))
                        refresh()
                    }
                }
            }
        }
    }

    private fun uninstall(packagePath: String) = viewModelScope.launch {
        sdkRepository.uninstallSdkTool(packagePath)
            .onSuccess { refresh() }
            .onFailure { _effect.emit(SdkManagerEffect.ShowSnackbar(it.message ?: Res.string(R.string.common_deinstallation_fehlgeschlagen))) }
    }

    private fun categorize(id: String): ToolType = SdkQueuePlanner.typeOf(id)

    private fun List<ToolItem>.sortedByVersionDescending(): List<ToolItem> =
        sortedWith(compareByDescending(VersionComparator) { it.version })

    // Zahlen numerisch, Buchstaben alphabetisch: r29 > r28, r27c > r27b, 37.0.3 > 37.0.2, 36.1 > 36; ein führendes
    // „r“ (NDK) zählt nicht.
    internal object VersionComparator : Comparator<String> {
        private val TOKEN = Regex("""\d+|[A-Za-z]+""")

        override fun compare(a: String, b: String): Int {
            val ta = tokens(a)
            val tb = tokens(b)
            for (i in 0 until maxOf(ta.size, tb.size)) {
                val c = compareToken(ta.getOrNull(i), tb.getOrNull(i))
                if (c != 0) return c
            }
            return 0
        }

        private fun tokens(v: String) = TOKEN.findAll(v.removePrefix("r").removePrefix("R")).map { it.value }.toList()

        private fun compareToken(x: String?, y: String?): Int {
            val nx = x?.toLongOrNull()
            val ny = y?.toLongOrNull()
            return when {
                x == null -> if (y == null) 0 else -1
                y == null -> 1
                nx != null && ny != null -> nx.compareTo(ny)
                nx != null -> 1
                ny != null -> -1
                else -> x.compareTo(y)
            }
        }
    }
}
