// Modul: :feature:settings
package com.codeforge.feature.settings.suite

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.model.LspServerDefaults
import com.codeforge.core.domain.extension.PluginSettingsRepository
import com.codeforge.core.domain.extension.PluginToolRunner
import com.codeforge.core.domain.extension.SettingsLayout
import com.codeforge.core.domain.extension.TreeSitterLibraryProbe
import com.codeforge.core.domain.extension.normalize
import com.codeforge.core.domain.model.LspRuntimeStatsProvider
import com.codeforge.core.domain.model.LspServerSettings
import com.codeforge.core.domain.repository.LspSettingsRepository
import com.codeforge.core.domain.repository.PluginRepository
import com.codeforge.feature.plugins.PluginLspInfo
import com.codeforge.feature.plugins.RequirementInstallCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Einstellungen einer Sprach-Suite (`hasSettings.type = languageSuite`): Sprachserver mit Fähigkeiten, Formatierer,
 * Sprachdateien mit Bibliotheksstatus, Befehlspalette, Info und Lizenzen. Plugin-ID aus der Route (`pluginId`) oder
 * über [load] (Bottom-Sheet in der Sprachserver-Liste).
 */
@HiltViewModel
class SuiteSettingsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val contributionRepository: ContributionRepository,
    private val pluginRepository: PluginRepository,
    private val toolRunner: PluginToolRunner,
    private val installer: RequirementInstallCoordinator,
    private val lspSettings: LspSettingsRepository,
    private val pluginSettings: PluginSettingsRepository,
    private val probe: TreeSitterLibraryProbe,
    private val runtimeStats: LspRuntimeStatsProvider? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(SuiteSettingsUiState())
    /** UI-Zustand. */
    val uiState: StateFlow<SuiteSettingsUiState> = _uiState.asStateFlow()

    private var observeJob: Job? = null
    private var infoJob: Job? = null

    init {
        savedStateHandle.get<String>(PLUGIN_ID_ARG)?.let(::load)
    }

    /** Lädt die Suite [pluginId] (ohne Wirkung, wenn sie schon geladen ist). */
    fun load(pluginId: String) {
        if (pluginId == _uiState.value.pluginId && observeJob != null) return
        observeJob?.cancel()
        _uiState.value = SuiteSettingsUiState(pluginId = pluginId)
        observeJob = viewModelScope.launch {
            launch {
                installer.active.collect { active ->
                    val run = active[pluginId]
                    _uiState.update { it.copy(installLine = run?.lastLine, installPercent = run?.percent) }
                }
            }
            launch { installer.outcomes.collect { if (it.pluginId == pluginId) refreshFiles() } }
            combine(
                contributionRepository.contributions,
                lspSettings.settings,
                pluginSettings.observe(pluginId)
            ) { c, lsp, values -> Triple(c, lsp, values) }
                .collectLatest { (c, lsp, values) -> rebuild(pluginId, c, lsp, values) }
        }
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: SuiteSettingsUiEvent) {
        val state = _uiState.value
        when (event) {
            is SuiteSettingsUiEvent.SetServerEnabled -> {
                updateLsp { it.copy(enabled = event.enabled) }
            }
            is SuiteSettingsUiEvent.SetFeature -> {
                updateLsp {
                    val off = if (event.enabled) it.disabledFeatures - event.feature else it.disabledFeatures + event.feature
                    it.copy(disabledFeatures = off)
                }
            }
            is SuiteSettingsUiEvent.SettingChanged -> {
                changeSetting(event.key, event.value)
            }
            SuiteSettingsUiEvent.InstallRequirements -> {
                installer.install(state.pluginId, state.title.ifBlank { state.pluginId })
            }
            SuiteSettingsUiEvent.OpenInfo -> {
                openInfo()
            }
            SuiteSettingsUiEvent.CloseInfo -> {
                infoJob?.cancel()
                _uiState.update { it.copy(infoModel = null, infoRuntime = null) }
            }
            SuiteSettingsUiEvent.OpenNotice -> {
                openNotice()
            }
            SuiteSettingsUiEvent.CloseNotice -> {
                _uiState.update { it.copy(notice = null) }
            }
            SuiteSettingsUiEvent.Refresh -> {
                viewModelScope.launch { refreshFiles() }
            }
        }
    }

    private fun updateLsp(change: (LspServerSettings) -> LspServerSettings) {
        val key = _uiState.value.lsp?.key ?: return
        viewModelScope.launch { lspSettings.update(key, change) }
    }

    private fun changeSetting(key: String, value: String?) {
        val state = _uiState.value
        val all = state.lsp?.settings.orEmpty() + state.formatter?.settings.orEmpty() + state.general
        val item = all.firstOrNull { it.key == key } ?: return
        viewModelScope.launch { pluginSettings.set(state.pluginId, key, value?.let(item::normalize)) }
    }

    private suspend fun rebuild(
        pluginId: String,
        c: ActiveContributions,
        lsp: Map<String, LspServerSettings>,
        values: Map<String, String>
    ) {
        val layout = c.settingsLayouts.firstOrNull { it.pluginId == pluginId }?.item
        val plugin = pluginRepository.installedPlugins.first().firstOrNull { it.id == pluginId }
        if (layout == null || plugin == null) {
            _uiState.update { it.copy(isLoading = false, notFound = true) }
            return
        }
        val parts = SuiteSettingsMapper.sections(pluginId, layout, c, lsp)
        _uiState.update {
            it.copy(
                title = plugin.name,
                version = plugin.version,
                isLoading = false,
                notFound = false,
                lsp = parts.lsp,
                formatter = parts.formatter,
                general = parts.general,
                values = values,
                commands = if (layout.commands) parts.commands else emptyList()
            )
        }
        refreshFiles()
    }

    // Dateien, Bibliothek und fehlende Programme (Dateisystem, Laden der Bibliothek) im IO-Thread.
    private suspend fun refreshFiles() {
        val pluginId = _uiState.value.pluginId
        val c = contributionRepository.contributions.value
        val layout: SettingsLayout? = c.settingsLayouts.firstOrNull { it.pluginId == pluginId }?.item
        val (files, missing) = withContext(Dispatchers.IO) {
            val f = if (layout?.languageFiles == true) SuiteSettingsMapper.files(pluginId, c, probe) else null
            f to toolRunner.missingRequirements(pluginId).map { it.name }
        }
        _uiState.update { it.copy(files = files, missing = missing) }
    }

    private fun openInfo() {
        val pluginId = _uiState.value.pluginId
        infoJob?.cancel()
        infoJob = viewModelScope.launch {
            while (true) {
                val c = contributionRepository.contributions.value
                val servers = c.lspServers.filter { it.pluginId == pluginId }
                val requires = c.requires.filter { it.pluginId == pluginId }.map { it.item }
                val plugin = pluginRepository.installedPlugins.first().firstOrNull { it.id == pluginId } ?: break
                val model = PluginLspInfo.build(
                    plugin, servers.map { it.item }, servers.firstOrNull()?.pluginDir,
                    toolRunner.missingRequirements(pluginId), requires
                )
                val stats = runtimeStats?.statsFor(servers.map { it.item.id }.toSet())
                _uiState.update { it.copy(infoModel = model, infoRuntime = PluginLspInfo.runtime(stats)) }
                delay(INFO_REFRESH_MS)
            }
        }
    }

    private fun openNotice() {
        val pluginId = _uiState.value.pluginId
        val dir = contributionRepository.contributions.value.settingsLayouts.firstOrNull { it.pluginId == pluginId }?.pluginDir
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                dir?.let { File(it, NOTICE_PATH) }?.takeIf { it.isFile }?.let { runCatching { it.readText() }.getOrNull() }
            }
            _uiState.update { it.copy(notice = text ?: "") }
        }
    }

    /** Konstanten der Suite-Einstellungen. */
    companion object {
        /** Argument der Route (Plugin-ID). */
        const val PLUGIN_ID_ARG = "pluginId"
        private const val INFO_REFRESH_MS = 2_000L
        private const val NOTICE_PATH = "licenses/NOTICE.md"
    }
}

/** Abschnitte der Suite aus Layout und Beiträgen (reine Logik, testbar ohne Android). */
internal object SuiteSettingsMapper {
    private const val KB = 1024

    /** Ergebnis von [sections]. */
    data class Parts(
        val lsp: SuiteLspUi?,
        val formatter: SuiteFormatterUi?,
        val general: List<com.codeforge.core.domain.extension.PluginSettingItem>,
        val commands: List<SuiteCommandUi>
    )

    fun sections(pluginId: String, layout: SettingsLayout, c: ActiveContributions, lsp: Map<String, LspServerSettings>): Parts {
        val items = c.settings.firstOrNull { it.pluginId == pluginId }?.item?.items.orEmpty()
        fun pick(keys: List<String>) = keys.mapNotNull { k -> items.firstOrNull { it.key == k } }
        val lspUi = layout.lsp?.let { section ->
            // Mit Serverwahl (whenSetting) ist nur der gewählte Server aktiv; er ersetzt den im Layout genannten.
            val active = c.lspServers.firstOrNull { it.pluginId == pluginId && it.item.id == section.server }
                ?: c.lspServers.firstOrNull { it.pluginId == pluginId }
            active?.item?.let { server ->
                val key = LspServerDefaults.keyFor(server.id)
                val settings = lsp[key] ?: LspServerSettings()
                SuiteLspUi(key, server.label, server.languages, settings.enabled, section.features, settings.disabledFeatures, pick(section.settings))
            }
        }
        val formatterUi = layout.formatter?.let { section ->
            c.formatters.firstOrNull { it.pluginId == pluginId && it.item.id == section.id }?.item?.let { f ->
                SuiteFormatterUi(f.label, f.extensions, f.command.joinToString(" "), pick(section.settings))
            }
        }
        val commands = c.commands.filter { it.pluginId == pluginId }.map { (_, _, cmd) ->
            SuiteCommandUi(cmd.id, cmd.title, cmd.keywords, cmd.requiresActiveFile, cmd.requiresSelection, cmd.run?.command)
        }
        return Parts(lspUi, formatterUi, items.filter { it.key !in layout.assignedSettings }, commands)
    }

    /** Dateien und Bibliothek der Suite; [probe] lädt die Tree-sitter-Bibliothek bei Bedarf. */
    fun files(pluginId: String, c: ActiveContributions, probe: TreeSitterLibraryProbe): SuiteFilesUi {
        fun row(label: String, dir: String, path: String, detail: (File) -> String = { "" }): SuiteFileUi {
            val file = File(dir, path)
            return SuiteFileUi(label, path, file.isFile, if (file.isFile) detail(file) else "")
        }
        val grammars = c.grammars.filter { it.pluginId == pluginId }.map { g ->
            row(g.item.scopeName, g.pluginDir, g.item.path) { f -> "${f.length() / KB} KB" }
        }
        val snippets = c.snippets.filter { it.pluginId == pluginId }.map { s ->
            row(s.item.languageId, s.pluginDir, s.item.path) { f -> countSnippets(f) }
        }
        val ts = c.treeSitterGrammars.firstOrNull { it.pluginId == pluginId }
        val queries = ts?.let { g ->
            listOfNotNull(
                "highlights" to g.item.highlights,
                g.item.blocks?.let { "blocks" to it },
                g.item.locals?.let { "locals" to it }
            ).map { (label, path) -> row(label, g.pluginDir, path) { f -> "${f.readLines().size} Zeilen" } }
        }.orEmpty()
        return SuiteFilesUi(
            textMate = grammars,
            snippets = snippets,
            queries = queries,
            library = ts?.let { runCatching { probe.probe(it) }.getOrNull() },
            libraryAbis = ts?.item?.libraries?.keys?.sorted().orEmpty()
        )
    }

    // Anzahl der Snippets (oberste Schlüssel des VS-Code-Snippet-Objekts).
    private fun countSnippets(file: File): String = runCatching {
        val root = kotlinx.serialization.json.Json.parseToJsonElement(file.readText())
        "${(root as? kotlinx.serialization.json.JsonObject)?.size ?: 0} Snippets"
    }.getOrDefault("")
}
