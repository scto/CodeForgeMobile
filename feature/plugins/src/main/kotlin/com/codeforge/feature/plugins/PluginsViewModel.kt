/**
 * Modul: :feature:plugins
 * @author Thomas Schmid
 */
package com.codeforge.feature.plugins

import java.io.File
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineDispatcher
import com.codeforge.core.domain.extension.security.PluginSecurityScanner
import com.codeforge.core.common.dispatchers.IoDispatcher
import com.codeforge.core.domain.security.VirusTotalDecision
import com.codeforge.core.domain.security.VirusTotalRepository
import com.codeforge.core.domain.security.VirusTotalResult
import com.codeforge.core.domain.security.checkDownload
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.PluginCompatibility
import com.codeforge.core.domain.extension.PluginNode
import com.codeforge.core.domain.extension.PluginToolRunner
import com.codeforge.core.domain.extension.ToolRunEvent
import com.codeforge.core.domain.model.InstalledPlugin
import com.codeforge.core.domain.repository.WorkspaceExtensionsRepository
import com.codeforge.core.domain.model.PluginDetails
import com.codeforge.core.domain.model.PluginDocument
import com.codeforge.core.domain.model.PluginInstallEvent
import kotlinx.coroutines.Job
import com.codeforge.core.domain.repository.PluginRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.codeforge.core.domain.extension.PluginLogRepository
import com.codeforge.core.domain.extension.PluginSettingsRepository
import com.codeforge.core.domain.extension.missingRequiredSettings
import com.codeforge.core.domain.extension.effectiveValues
import com.codeforge.core.domain.extension.normalize

/** ViewModel der Plugin-Verwaltung. */
@HiltViewModel
class PluginsViewModel @Inject constructor(
    private val pluginRepository: PluginRepository,
    private val contributionRepository: ContributionRepository? = null,
    private val toolRunner: PluginToolRunner? = null,
    private val runtimeStats: com.codeforge.core.domain.model.LspRuntimeStatsProvider? = null,
    private val pluginLogs: PluginLogRepository? = null,
    private val pluginSettings: PluginSettingsRepository? = null,
    private val requirementInstaller: RequirementInstallCoordinator? = null,
    private val virusTotal: VirusTotalRepository? = null,
    private val workspaceExtensions: WorkspaceExtensionsRepository? = null,
    @IoDispatcher private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private var settingsJob: Job? = null

    private var logJob: Job? = null

    private var detailsJob: Job? = null

    // Version, zu der die Angaben eines Plugins geladen wurden.
    private val detailsVersions = HashMap<String, String>()

    private val _uiState = MutableStateFlow(PluginsUiState())
    /** UI-Zustand. */
    val uiState: StateFlow<PluginsUiState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<PluginsUiEffect>()
    /** Einmalige Effekte. */
    val effect: SharedFlow<PluginsUiEffect> = _effect.asSharedFlow()

    private var installJob: Job? = null

    init {
        contributionRepository?.let { repo ->
            repo.contributions.onEach { c ->
                refreshMissing()
                _uiState.update { it.copy(pluginsWithSettings = c.settings.map { s -> s.pluginId }.toSet()) }
                refreshNeedsSettings()
            }.launchIn(viewModelScope)
        }
        combine(
            pluginRepository.installedPlugins,
            pluginRepository.loadedPluginIds
        ) { plugins, loadedIds -> plugins to loadedIds }
            .onEach { (plugins, loadedIds) ->
                val issues = PluginCompatibility.checkAll(
                    plugins.associate { p -> p.id to PluginNode(p.isEnabled, p.minHostVersion, p.dependsOn) },
                    pluginRepository.hostVersion.ifBlank { Int.MAX_VALUE.toString() },
                ).filterValues { it.isNotEmpty() }
                _uiState.update { it.copy(plugins = plugins, loadedPluginIds = loadedIds, issues = issues, isLoading = false) }
                loadDetails(plugins)
                loadRecommendations()
            }
            .launchIn(viewModelScope)
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: PluginsUiEvent) {
        when (event) {
            is PluginsUiEvent.ToggleEnabled -> toggle(event)
            is PluginsUiEvent.Uninstall -> uninstall(event)
            is PluginsUiEvent.InstallFromFile -> install(event)
            PluginsUiEvent.SecurityScanConfirmed -> confirmScan()
            PluginsUiEvent.SecurityScanDismissed -> _uiState.update { it.copy(securityScan = null) }
            is PluginsUiEvent.RequirementsClicked -> {
                val missing = _uiState.value.missingRequirements[event.pluginId].orEmpty()
                if (missing.isNotEmpty()) _uiState.update { it.copy(requirementDialog = RequirementDialog.Confirm(event.pluginId, missing)) }
            }
            PluginsUiEvent.RequirementsConfirmed -> installRequirements()
            is PluginsUiEvent.InfoClicked -> openInfo(event.pluginId)
            PluginsUiEvent.InfoDismissed -> closeInfo()
            is PluginsUiEvent.LogClicked -> openLog(event.pluginId)
            PluginsUiEvent.LogDismissed -> {
                logJob?.cancel()
                _uiState.update { it.copy(logDialog = null) }
            }
            PluginsUiEvent.LogCleared -> _uiState.value.logDialog?.let { pluginLogs?.clear(it.pluginId) }
            is PluginsUiEvent.SettingsClicked -> openSettings(event.pluginId)
            PluginsUiEvent.SettingsDismissed -> {
                settingsJob?.cancel()
                _uiState.update { it.copy(settingsSheet = null) }
            }
            is PluginsUiEvent.SettingChanged -> {
                val sheet = _uiState.value.settingsSheet ?: return
                val item = sheet.items.firstOrNull { it.key == event.key } ?: return
                viewModelScope.launch {
                    pluginSettings?.set(sheet.pluginId, item.key, event.value?.let(item::normalize))
                    refreshNeedsSettings()
                }
            }
            is PluginsUiEvent.Details -> onDetails(event)
            PluginsUiEvent.RequirementsDismissed -> {
                installJob?.cancel()
                _uiState.update { it.copy(requirementDialog = null) }
                refreshMissing()
            }
        }
    }

    private var infoJob: Job? = null

    /** Baut den Info-Dialog und aktualisiert Zustand und Laufzeitdaten alle 2 s, solange er offen ist. */
    private fun openInfo(pluginId: String) {
        infoJob?.cancel()
        infoJob = viewModelScope.launch {
            while (true) {
                val plugin = _uiState.value.plugins.firstOrNull { it.id == pluginId } ?: break
                val contributions = contributionRepository?.contributions?.value
                val servers = contributions?.lspServers.orEmpty().filter { it.pluginId == pluginId }
                val requires = contributions?.requires.orEmpty().filter { it.pluginId == pluginId }.map { it.item }
                val missing = toolRunner?.missingRequirements(pluginId) ?: _uiState.value.missingRequirements[pluginId].orEmpty()
                val model = PluginLspInfo.build(plugin, servers.map { it.item }, servers.firstOrNull()?.pluginDir, missing, requires)
                val stats = runtimeStats?.statsFor(servers.map { it.item.id }.toSet())
                _uiState.update { it.copy(infoDialog = PluginInfoDialog(pluginId, model, PluginLspInfo.runtime(stats))) }
                kotlinx.coroutines.delay(2_000)
            }
        }
    }

    private fun closeInfo() {
        infoJob?.cancel()
        infoJob = null
        _uiState.update { it.copy(infoDialog = null) }
    }

    /** Prüft für alle aktivierten Plugins, welche deklarierten Programme fehlen. */
    private fun refreshMissing() {
        val runner = toolRunner ?: return
        val repo = contributionRepository ?: return
        viewModelScope.launch {
            val ids = repo.contributions.value.requires.map { it.pluginId }.distinct()
            val result = ids.associateWith { runner.missingRequirements(it) }.filterValues { it.isNotEmpty() }
            _uiState.update { it.copy(missingRequirements = result) }
        }
    }

    private fun installRequirements() {
        val runner = toolRunner ?: return
        val d = _uiState.value.requirementDialog as? RequirementDialog.Confirm ?: return
        _uiState.update { it.copy(requirementDialog = RequirementDialog.Running(d.pluginId)) }
        installJob?.cancel()
        installJob = viewModelScope.launch {
            runner.install(d.missing, ownerId = d.pluginId).collect { ev ->
                _uiState.update { st ->
                    val cur = st.requirementDialog as? RequirementDialog.Running ?: return@update st
                    when (ev) {
                        is ToolRunEvent.Line -> st.copy(requirementDialog = cur.copy(lines = (cur.lines + ev.text).takeLast(1000)))
                        is ToolRunEvent.Finished -> st.copy(requirementDialog = cur.copy(done = true, exitCode = ev.exitCode))
                    }
                }
            }
            refreshMissing()
        }
    }

    private fun toggle(event: PluginsUiEvent.ToggleEnabled) = viewModelScope.launch {
        pluginRepository.setEnabled(event.pluginId, event.enabled)
            .onFailure { _effect.emit(PluginsUiEffect.ShowSnackbar(it.message ?: Res.string(R.string.plugins_konnte_status_nicht_aendern))) }
    }

    private fun uninstall(event: PluginsUiEvent.Uninstall) = viewModelScope.launch {
        // Erst entfernen, was die App für das Plugin installiert hat (braucht noch dessen Contributions).
        toolRunner?.releaseRequirements(event.pluginId)?.collect { }
        pluginRepository.uninstall(event.pluginId)
            .onFailure { _effect.emit(PluginsUiEffect.ShowSnackbar(it.message ?: Res.string(R.string.common_deinstallation_fehlgeschlagen))) }
    }

    private fun install(event: PluginsUiEvent.InstallFromFile) = viewModelScope.launch {
        // VirusTotal (falls eingeschaltet): gesperrte Archive nicht installieren, Funde im Modus „Warnen“ melden.
        when (val decision = virusTotal?.checkDownload(File(event.archivePath)) ?: VirusTotalDecision.Allow()) {
            is VirusTotalDecision.Block -> {
                _effect.emit(PluginsUiEffect.ShowSnackbar(virusTotalText(decision.result, blocked = true)))
                return@launch
            }
            is VirusTotalDecision.Warn -> _effect.emit(PluginsUiEffect.ShowSnackbar(virusTotalText(decision.result, blocked = false)))
            is VirusTotalDecision.Allow -> Unit
        }
        // Statischer Sicherheits-Scan (DEX-Code und Skripte): Funde zeigt ein Dialog, installiert wird erst nach Bestätigung.
        val archive = File(event.archivePath)
        val report = withContext(io) { PluginSecurityScanner.scan(archive) }
        if (report.findings.isNotEmpty()) {
            val name = withContext(io) { archiveName(archive) }
            _uiState.update { it.copy(securityScan = SecurityScanDialog(event.archivePath, name, report)) }
            return@launch
        }
        installArchive(event.archivePath)
    }

    private fun confirmScan() {
        val dialog = _uiState.value.securityScan ?: return
        _uiState.update { it.copy(securityScan = null) }
        viewModelScope.launch { installArchive(dialog.archivePath) }
    }

    private suspend fun installArchive(archivePath: String) {
        pluginRepository.installFromFile(archivePath).collect { installEvent ->
            when (installEvent) {
                is PluginInstallEvent.Progress ->
                    _uiState.update { it.copy(installProgressPercent = installEvent.percent) }

                is PluginInstallEvent.Success -> {
                    _uiState.update { it.copy(installProgressPercent = null) }
                    val p = installEvent.plugin
                    val text = Res.string(R.string.common_installiert, p.name)
                    _effect.emit(PluginsUiEffect.ShowSnackbar(text))
                    installRequirementsLater(p.id, p.name)
                }

                is PluginInstallEvent.Failed -> {
                    _uiState.update { it.copy(installProgressPercent = null) }
                    _effect.emit(PluginsUiEffect.ShowSnackbar(installEvent.message))
                }
            }
        }
    }

    // Wie im Store: nach der Installation die fehlenden Programme des Plugins ohne Nachfrage installieren. Die Beiträge
    // des neuen Plugins kommen asynchron an; vorher wären keine Voraussetzungen bekannt.
    private fun installRequirementsLater(pluginId: String, name: String) {
        val installer = requirementInstaller ?: return
        val repo = contributionRepository ?: return
        viewModelScope.launch {
            val known = kotlinx.coroutines.withTimeoutOrNull(CONTRIBUTIONS_TIMEOUT_MS) {
                repo.contributions.first { c -> c.requires.any { it.pluginId == pluginId } }
            }
            if (known != null) installer.installAll(listOf(pluginId to name))
        }
    }

    private fun openLog(pluginId: String) {
        val logs = pluginLogs ?: return
        val title = _uiState.value.plugins.firstOrNull { it.id == pluginId }?.name ?: pluginId
        logJob?.cancel()
        logJob = logs.observe(pluginId)
            .onEach { lines -> _uiState.update { it.copy(logDialog = PluginLogDialog(pluginId, title, lines)) } }
            .launchIn(viewModelScope)
    }

    // Plugins mit leeren Pflicht-Einstellungen (roter Marker in „Installiert“).
    private fun refreshNeedsSettings() {
        val repo = contributionRepository ?: return
        val needs = repo.contributions.value.settings.filter { s ->
            missingRequiredSettings(s.item.items, repo.settingValues(s.pluginId)).isNotEmpty()
        }.mapTo(HashSet()) { it.pluginId }
        _uiState.update { it.copy(needsSettings = needs) }
    }

    private fun openSettings(pluginId: String) {
        val contribution = contributionRepository?.contributions?.value?.settings?.firstOrNull { it.pluginId == pluginId }?.item ?: return
        val store = pluginSettings ?: return
        val title = contribution.title ?: _uiState.value.plugins.firstOrNull { it.id == pluginId }?.name ?: pluginId
        settingsJob?.cancel()
        val readme = flow { emit(pluginRepository.readme(pluginId)) }
        settingsJob = combine(store.observe(pluginId), readme) { stored, text ->
            PluginSettingsSheet(pluginId, title, contribution.items, contribution.items.effectiveValues(stored), text)
        }.onEach { sheet ->
            _uiState.update { it.copy(settingsSheet = sheet) }
        }.launchIn(viewModelScope)
    }

    // Angaben (Icon, Repository, Lizenz, Build-Datum) für neue oder geänderte Plugins nachladen.
    private fun loadDetails(plugins: List<InstalledPlugin>) {
        val known = _uiState.value.details
        val todo = plugins.filter { p -> detailsVersions[p.id] != p.version || p.id !in known }
        if (todo.isEmpty()) return
        viewModelScope.launch {
            val loaded = todo.mapNotNull { p -> pluginRepository.details(p.id)?.let { d -> p to d } }
            loaded.forEach { (p, _) -> detailsVersions[p.id] = p.version }
            val ids = plugins.mapTo(HashSet()) { it.id }
            _uiState.update { state ->
                state.copy(details = (state.details + loaded.associate { (p, d) -> p.id to d }).filterKeys { it in ids })
            }
        }
    }

    private fun loadRecommendations() {
        val repo = workspaceExtensions ?: return
        viewModelScope.launch {
            val ids = repo.load()?.recommended?.toSet()
            _uiState.update { it.copy(projectRecommended = ids) }
        }
    }

    private fun toggleRecommended(pluginId: String) {
        val repo = workspaceExtensions ?: return
        val recommend = _uiState.value.projectRecommended?.contains(pluginId) != true
        viewModelScope.launch {
            if (repo.setRecommended(pluginId, recommend)) loadRecommendations()
        }
    }

    private fun onDetails(event: PluginsUiEvent.Details) {
        if (event is PluginsUiEvent.Details.ToggleRecommended) {
            toggleRecommended(event.pluginId)
            return
        }
        detailsJob?.cancel()
        when (event) {
            PluginsUiEvent.Details.Dismiss -> _uiState.update { it.copy(detailsSheet = null) }
            is PluginsUiEvent.Details.ToggleRecommended -> Unit
            is PluginsUiEvent.Details.Open -> {
                val plugin = _uiState.value.plugins.firstOrNull { it.id == event.pluginId } ?: return
                detailsJob = viewModelScope.launch {
                    val details = pluginRepository.details(plugin.id) ?: PluginDetails()
                    val sheet = PluginDetailsSheet(
                        plugin = plugin,
                        details = details,
                        readme = pluginRepository.document(plugin.id, PluginDocument.README),
                        changelog = pluginRepository.document(plugin.id, PluginDocument.CHANGELOG),
                        licenseText = pluginRepository.document(plugin.id, PluginDocument.LICENSE),
                    )
                    _uiState.update { it.copy(detailsSheet = sheet) }
                }
            }
        }
    }

    private companion object {
        const val CONTRIBUTIONS_TIMEOUT_MS = 10_000L
    }
}

/** Hinweis zu einem VirusTotal-Ergebnis beim Sideload. */
internal fun virusTotalText(result: VirusTotalResult, blocked: Boolean): String = when {
    result is VirusTotalResult.Found && blocked -> Res.string(R.string.virustotal_blocked, result.stats.detections, result.stats.engines)
    result is VirusTotalResult.Found -> Res.string(R.string.virustotal_warning, result.stats.detections, result.stats.engines)
    else -> Res.string(R.string.virustotal_blocked_unknown)
}

// Plugin-Name aus plugin.json im Archiv (für den Scan-Dialog); sonst der Dateiname.
internal fun archiveName(archive: File): String = runCatching {
    java.util.zip.ZipFile(archive).use { zip ->
        val entry = zip.getEntry("plugin.json") ?: return@use null
        val json = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
        Regex(""""name"\s*:\s*"([^"]+)"""").find(json)?.groupValues?.get(1)
    }
}.getOrNull() ?: archive.nameWithoutExtension
