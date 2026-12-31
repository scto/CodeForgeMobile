// Modul: :feature:settings
package com.codeforge.feature.settings.store

import com.codeforge.core.domain.config.WorkspaceExtensions
import com.codeforge.core.domain.repository.WorkspaceExtensionsRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.PluginToolRunner
import com.codeforge.core.domain.repository.PluginRepository
import com.codeforge.core.resources.R
import com.codeforge.feature.plugins.RequirementInstallCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/** ViewModel des Stores (Laden, Installation, Server-Status). */
@HiltViewModel
class StoreViewModel @Inject constructor(
    private val repository: StoreRepository,
    private val installer: StoreInstaller,
    private val plugins: PluginRepository,
    private val toolRunner: PluginToolRunner,
    private val contributions: ContributionRepository,
    private val requirements: RequirementInstallCoordinator,
    private val settings: SettingsRepository,
    @ApplicationContext private val context: Context,
    private val workspaceExtensions: WorkspaceExtensionsRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StoreUiState())
    /** UI-Zustand. */
    val uiState: StateFlow<StoreUiState> = _uiState.asStateFlow()

    // Debug-Einstellung „Code-Plugins aus dem Store“: markiert Code-Plugins im Katalog als direkt installierbar.
    @Volatile private var codeFromStore = true

    // Sortierung bleibt über App-Starts erhalten (Standard A–Z).
    private val sortPrefs = context.getSharedPreferences("store", android.content.Context.MODE_PRIVATE)

    init {
        sortPrefs.getString(SORT_KEY, null)?.let { saved ->
            StoreSort.entries.firstOrNull { it.name == saved }?.let { s -> _uiState.update { it.copy(sort = s) } }
        }
        load()
        // Suche von außen (Befehl cfm.store.open, z. B. Empfehlungen) übernehmen.
        viewModelScope.launch {
            com.codeforge.core.domain.extension.StoreRequests.pendingQuery.filterNotNull().collect {
                com.codeforge.core.domain.extension.StoreRequests.consume()?.let { q -> onEvent(StoreUiEvent.Search(q)) }
            }
        }
        viewModelScope.launch {
            settings.appSettings.map { !it.debug.sideloadCodePluginsOnly }.distinctUntilChanged().collect { allow ->
                codeFromStore = allow
                _uiState.update { it.copy(catalog = it.catalog?.withCodeFromStore(allow)) }
            }
        }
        viewModelScope.launch {
            plugins.installedPlugins.collect { list ->
                val own = list.map { p -> p.id }.toSet()
                // In einer Suite enthaltene Tools gelten als installiert, solange die Suite installiert ist.
                val provided = list.flatMap { p -> p.provides.map { id -> id to p.name } }.filter { it.first !in own }.toMap()
                _uiState.update { it.copy(installedPluginIds = own + provided.keys, providedBy = provided) }
                refreshServerStates()
                val recommendations = workspaceExtensions?.load()
                val missing = recommendations?.let { WorkspaceExtensions.missing(it, own + provided.keys) }.orEmpty()
                _uiState.update { it.copy(recommendedIds = missing) }
            }
        }
        viewModelScope.launch {
            requirements.active.collect { active ->
                _uiState.update { it.copy(installingServerIds = active.keys) }
            }
        }
        viewModelScope.launch {
            requirements.outcomes.collect { outcome ->
                refreshServerStates()
                val name = _uiState.value.catalog?.items?.firstOrNull { it.id == outcome.pluginId }?.name ?: outcome.pluginId
                val text = if (outcome.success) context.getString(R.string.store_server_installed, name)
                else context.getString(R.string.store_server_install_failed, outcome.tail.lastOrNull().orEmpty())
                _uiState.update { it.copy(message = text) }
            }
        }
    }

    /**
     * Gleicht je installiertem LSP-Plugin ab, ob seine Programme (`requires`) vorhanden sind – das Plugin bindet den
     * Server nur ein.
     */
    private fun refreshServerStates() {
        val items = _uiState.value.catalog?.items.orEmpty()
        val installed = _uiState.value.installedPluginIds
        viewModelScope.launch {
            val states = buildMap {
                for (item in items) {
                    if (item.categoryId != StoreItem.LSP_CATEGORY || item.id !in installed) continue
                    val missing = toolRunner.missingRequirements(item.id)
                    put(item.id, if (missing.isEmpty()) LspServerState.PRESENT else LspServerState.MISSING)
                }
            }
            _uiState.update { it.copy(serverStates = states) }
        }
    }

    private fun installServer(item: StoreItem) = requirements.install(item.id, item.name)

    // Neu installierte Plugins (auch Bundle-Mitglieder) = installierte IDs jetzt minus vorher.
    private suspend fun installRequirementsAfter(item: StoreItem, before: Set<String>) {
        kotlinx.coroutines.withTimeoutOrNull(CONTRIBUTIONS_TIMEOUT_MS) {
            _uiState.first { item.id in it.installedPluginIds }
        }
        val ids = listOf(item.id) + (_uiState.value.installedPluginIds - before - item.id)
        // Die Contributions der neuen Plugins kommen asynchron an; vorher wären keine Voraussetzungen bekannt.
        kotlinx.coroutines.withTimeoutOrNull(CONTRIBUTIONS_TIMEOUT_MS) {
            contributions.contributions.first { c -> c.requires.any { it.pluginId in ids } }
        }
        val names = _uiState.value.catalog?.items.orEmpty().associate { it.id to it.name }
        requirements.installAll(ids.map { it to (names[it] ?: it) })
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: StoreUiEvent) {
        when (event) {
            StoreUiEvent.Reload -> load(force = true)
            is StoreUiEvent.SelectCategory -> _uiState.update { it.copy(selectedCategoryId = event.id) }
            is StoreUiEvent.Install -> install(event.item, event.chosen)
            is StoreUiEvent.InstallServer -> installServer(event.item)
            is StoreUiEvent.Uninstall -> uninstall(event.item)
            is StoreUiEvent.ShowMessage -> _uiState.update { it.copy(message = event.text) }
            StoreUiEvent.MessageShown -> _uiState.update { it.copy(message = null) }
            is StoreUiEvent.Search -> _uiState.update { it.copy(query = event.query.take(MAX_QUERY)) }
            is StoreUiEvent.ToggleTag -> _uiState.update {
                it.copy(selectedTags = if (event.tag in it.selectedTags) it.selectedTags - event.tag else it.selectedTags + event.tag)
            }
            is StoreUiEvent.SetSort -> setSort(event.sort)
            is StoreUiEvent.ShowDetail -> _uiState.update { it.copy(detailId = event.id) }
            StoreUiEvent.ClearFilters -> _uiState.update { it.copy(query = "", selectedTags = emptySet(), selectedCategoryId = null) }
        }
    }

    /** Entfernt das Plugin samt den Programmen, die die App dafür installiert hat und kein anderes Plugin braucht. */
    private fun uninstall(item: StoreItem) {
        viewModelScope.launch {
            val errors = mutableListOf<String>()
            _uiState.value.providedBy[item.id]?.let { suite ->
                _uiState.update { it.copy(message = context.getString(R.string.store_part_of_suite, item.name, suite)) }
                return@launch
            }
            if (item.id in _uiState.value.installedPluginIds) {
                toolRunner.releaseRequirements(item.id).collect { }
                plugins.uninstall(item.id).onFailure { errors += it.message ?: it.javaClass.simpleName }
            }
            refreshServerStates()
            _uiState.update {
                it.copy(message = if (errors.isEmpty()) context.getString(R.string.store_removed, item.name)
                else context.getString(R.string.store_install_failed, errors.joinToString("; ")))
            }
        }
    }

    private fun install(item: StoreItem, chosen: List<String> = emptyList()) {
        if (_uiState.value.installingId != null) return
        _uiState.update { it.copy(installingId = item.id, installProgress = null) }
        val before = _uiState.value.installedPluginIds
        viewModelScope.launch {
            val result = installer.install(
                item,
                onDownloadProgress = { p -> _uiState.update { it.copy(installProgress = p) } },
                onInstallProgress = { pct -> _uiState.update { it.copy(installProgress = pct / 100f) } },
                catalog = _uiState.value.catalog?.items.orEmpty(),
                installedIds = _uiState.value.installedPluginIds,
                chosen = chosen,
            )
            val text = when (result) {
                is StoreInstallResult.Installed -> result.warning?.let { w ->
                    context.getString(R.string.virustotal_installed_with_warning, result.name, w.stats.detections, w.stats.engines)
                } ?: context.getString(R.string.store_install_success, result.name)
                StoreInstallResult.HashMismatch -> context.getString(R.string.store_hash_mismatch)
                is StoreInstallResult.Failed -> context.getString(R.string.store_install_failed, result.message)
                is StoreInstallResult.Blocked -> virusTotalBlockedText(context, result.result)
            }
            _uiState.update { it.copy(installingId = null, installProgress = null, message = text) }
            refreshServerStates()
            // Plugin installiert → fehlende Programme (contributes.requires) im selben Zug nachholen, auch für die
            // Mitglieder eines Bundles; nacheinander, Plugins ohne Voraussetzungen werden übersprungen.
            if (result is StoreInstallResult.Installed) installRequirementsAfter(item, before)
        }
    }

    // Wie der CodeAssist-Store: sofort die letzte bekannte Fassung zeigen (Datei oder eingebauter Katalog),
    // parallel Statistik laden und im Hintergrund bedingt nach einer neueren Fassung fragen.
    private fun load(force: Boolean = false) {
        if (force) repository.invalidate()
        _uiState.update { it.copy(isLoading = it.catalog == null, refreshing = true, errorMessage = null, unsupportedSchema = false) }
        viewModelScope.launch {
            val lang = Locale.getDefault().language
            if (_uiState.value.catalog == null) showCachedCatalog(lang)
            val statsJob = _uiState.value.catalog?.let { shown -> launch { loadStats(shown.statsUrl) } }
            applyLoadResult(repository.load(lang, force))
            refreshServerStates()
            val catalog = _uiState.value.catalog ?: return@launch
            if (statsJob == null) loadStats(catalog.statsUrl) else statsJob.join()
        }
    }

    private suspend fun showCachedCatalog(lang: String) {
        repository.cached(lang)?.let { cached ->
            _uiState.update { it.copy(isLoading = false, catalog = cached.catalog.withCodeFromStore(codeFromStore)) }
            refreshServerStates()
        }
        val stats = repository.cachedStats()
        if (stats.items.isNotEmpty()) _uiState.update { it.copy(stats = stats) }
    }

    private fun applyLoadResult(result: StoreLoadResult) = _uiState.update { state ->
        when (result) {
            is StoreLoadResult.Online -> state.copy(
                isLoading = false, refreshing = false, catalog = result.catalog.withCodeFromStore(codeFromStore), cachedAt = null,
            )
            is StoreLoadResult.Cached -> state.copy(
                isLoading = false,
                refreshing = false,
                catalog = result.catalog.withCodeFromStore(codeFromStore),
                cachedAt = result.cachedAt.takeUnless { result.bundled },
            )
            is StoreLoadResult.Failed -> state.copy(
                isLoading = false,
                refreshing = false,
                errorMessage = result.message,
                unsupportedSchema = result.unsupportedSchema,
            )
        }
    }

    private suspend fun loadStats(url: String) {
        val stats = repository.loadStats(url)
        _uiState.update { it.copy(stats = stats) }
    }

    private fun setSort(sort: StoreSort) {
        _uiState.update { it.copy(sort = sort) }
        sortPrefs.edit().putString(SORT_KEY, sort.name).apply()
    }

    private companion object {
        const val CONTRIBUTIONS_TIMEOUT_MS = 5_000L
        const val MAX_QUERY = 100
        const val SORT_KEY = "sort"
    }
}
