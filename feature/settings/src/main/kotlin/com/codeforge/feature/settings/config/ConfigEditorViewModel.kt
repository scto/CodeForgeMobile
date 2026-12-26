/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 *
 * ViewModel des grafischen Konfig-Editors: liest die gewählte Datei, baut aus Schema und Inhalt die Abschnitte und
 * schreibt Änderungen mit [JsoncEdit] zurück (Kommentare und Reihenfolge bleiben erhalten).
 */
package com.codeforge.feature.settings.config

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.config.ConfigSchema
import com.codeforge.core.domain.config.ConfigSchemaInput
import com.codeforge.core.domain.config.ConfigSettingDef
import com.codeforge.core.domain.config.IdeConfigFileKind
import com.codeforge.core.domain.workspace.WorkspaceSessionRepository
import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.config.JsoncEdit
import com.codeforge.core.domain.config.SuiteConfigSource
import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.ide.IdeCommandRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import java.io.File
import javax.inject.Inject

/** ViewModel des Konfig-Editors. */
@HiltViewModel
class ConfigEditorViewModel @Inject constructor(
    private val config: IdeConfigRepository,
    private val contributions: ContributionRepository,
    private val commands: IdeCommandRegistry,
    private val sessions: WorkspaceSessionRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConfigEditorUiState(projectOpen = config.workspaceFile() != null))
    /** UI-Zustand. */
    val uiState: StateFlow<ConfigEditorUiState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<ConfigEditorUiEffect>(extraBufferCapacity = 4)
    /** Rückmeldungen. */
    val effect: SharedFlow<ConfigEditorUiEffect> = _effect.asSharedFlow()

    // Inhalt der angezeigten Datei und ihr Schema (neu bei Dateiwechsel oder geänderten Plugins).
    private var text: String = ""
    private var defs: List<ConfigSettingDef> = emptyList()

    init {
        viewModelScope.launch { contributions.allContributions.collect { load() } }
        viewModelScope.launch { config.config.collect { reloadText() } }
    }

    /** Verarbeitet eine Aktion. */
    fun onEvent(event: ConfigEditorUiEvent) {
        when (event) {
            is ConfigEditorUiEvent.SelectFile -> {
                _uiState.update { it.copy(file = event.file) }
                load()
            }
            is ConfigEditorUiEvent.SelectFolder -> {
                _uiState.update { it.copy(folder = event.path) }
                load()
            }
            is ConfigEditorUiEvent.Query -> {
                _uiState.update { it.copy(query = event.query) }
                publish()
            }
            is ConfigEditorUiEvent.OnlyModified -> {
                _uiState.update { it.copy(onlyModified = event.enabled) }
                publish()
            }
            is ConfigEditorUiEvent.SetValue -> {
                edit { JsoncEdit.set(it, event.def.path, event.value) }
            }
            is ConfigEditorUiEvent.Reset -> {
                edit { JsoncEdit.remove(it, event.def.path) }
            }
            ConfigEditorUiEvent.OpenJson -> {
                openJson()
            }
            ConfigEditorUiEvent.Reload -> {
                load()
            }
        }
    }

    private fun pathOf(kind: IdeConfigFileKind): String? = when (kind) {
        IdeConfigFileKind.SETTINGS -> config.settingsFile
        IdeConfigFileKind.LSP -> config.lspFile
        IdeConfigFileKind.WORKSPACE -> config.workspaceFile()
        IdeConfigFileKind.FOLDER -> _uiState.value.folder?.let { File(it, FOLDER_FILE).path }
    }

    // Workspace-Datei geöffnet: Ordner für den Reiter „Ordner“ (Vorgabe: Hauptordner).
    private fun workspaceInfo(s: ConfigEditorUiState): ConfigEditorUiState {
        val session = sessions?.current?.value?.takeIf { it.isFileBased && config.workspaceFile() == it.file }
        val folders = session?.folders.orEmpty()
        val folder = s.folder?.takeIf { f -> folders.any { it.path == f } } ?: folders.firstOrNull()?.path
        val file = if (s.file == IdeConfigFileKind.FOLDER && folder == null) IdeConfigFileKind.WORKSPACE else s.file
        return s.copy(workspaceName = session?.name, folders = folders, folder = folder, file = file)
    }

    private fun load() = viewModelScope.launch {
        val kind = _uiState.value.file
        defs = ConfigSchema.build(kind, input(contributions.allContributions.value))
        reloadText()
    }

    private suspend fun reloadText() {
        _uiState.update(::workspaceInfo)
        val path = pathOf(_uiState.value.file)
        text = path?.let { p -> withContext(Dispatchers.IO) { File(p).takeIf { it.isFile }?.readText() } } ?: "{}\n"
        _uiState.update {
            workspaceInfo(it).copy(path = path.orEmpty(), projectOpen = config.workspaceFile() != null, invalid = JsoncEdit.parse(text) == null)
        }
        publish()
    }

    private fun publish() {
        val s = _uiState.value
        _uiState.update { it.copy(sections = ConfigEditorRules.sections(defs, text, s.query, s.onlyModified), loading = false) }
    }

    private fun edit(change: (String) -> String?) = viewModelScope.launch {
        val path = pathOf(_uiState.value.file) ?: return@launch
        val result = withContext(Dispatchers.IO) {
            val file = File(config.ensureFile(path))
            val updated = change(file.readText()) ?: return@withContext false
            file.writeText(updated)
            true
        }
        if (!result) _effect.emit(ConfigEditorUiEffect.Message(INVALID_MESSAGE))
        config.reload()
        reloadText()
    }

    private fun openJson() = viewModelScope.launch {
        val id = when (_uiState.value.file) {
            IdeConfigFileKind.SETTINGS -> "cfm.config.openSettings"
            IdeConfigFileKind.LSP -> "cfm.config.openLsp"
            IdeConfigFileKind.WORKSPACE -> "cfm.config.openWorkspace"
            IdeConfigFileKind.FOLDER -> "cfm.workspace.folder.settings"
        }
        val args = _uiState.value.folder?.takeIf { _uiState.value.file == IdeConfigFileKind.FOLDER }?.let { mapOf("path" to it) }.orEmpty()
        commands.execute(id, args).onSuccess { msg -> msg?.let { _effect.emit(ConfigEditorUiEffect.Message(it)) } }
            .onFailure { _effect.emit(ConfigEditorUiEffect.Message(it.message ?: id)) }
    }

    private fun input(c: ActiveContributions): ConfigSchemaInput = ConfigSchemaInput(
        plugins = c.settings.map { s ->
            SuiteConfigSource(s.pluginId, s.item.title ?: s.pluginId, s.item.items, emptyList())
        }.sortedBy { it.name.lowercase() },
        servers = c.lspServers.map { it.item }.distinctBy { it.id }.sortedBy { it.label.lowercase() },
    )

    private companion object {
        const val FOLDER_FILE = ".codeforge/workspace.json"
        const val INVALID_MESSAGE = "Die Datei ist kein gültiges JSON – bitte als JSON öffnen und korrigieren."
    }
}

/** Reine Logik des Editors (ohne Android, testbar). */
object ConfigEditorRules {
    /** Abschnitte aus [defs] mit den Werten aus [text], gefiltert nach [query] und [onlyModified]. */
    fun sections(defs: List<ConfigSettingDef>, text: String, query: String, onlyModified: Boolean): List<ConfigSection> {
        val terms = query.trim().lowercase().split(' ').filter { it.isNotBlank() }
        return defs.map { def -> ConfigRow(def, ConfigSchema.read(text, def)) }
            .filter { row -> !onlyModified || row.modified }
            .filter { row -> terms.all { t -> haystack(row.def).contains(t) } }
            .groupBy { it.def.group }
            .map { (group, rows) -> ConfigSection(group, rows) }
    }

    private fun haystack(def: ConfigSettingDef): String =
        listOf(def.title, def.description, def.id, def.localKey, def.group.title, def.group.id).joinToString(" ").lowercase()

    /** Titel einer Zeile: aus dem Manifest oder aus dem Pfad („format.enabled“ → „Format › Enabled“). */
    fun title(def: ConfigSettingDef): String = def.title.ifBlank {
        def.localKey.split('.').joinToString(" › ") { part ->
            part.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").replaceFirstChar { it.uppercase() }
        }
    }

    /** Ob [value] für [def] gültig ist (Zahlen, JSON). */
    fun isValid(def: ConfigSettingDef, raw: String): Boolean = ConfigSchema.parseInput(def.type, raw) != null

    /** Wert aus der Eingabe [raw]. */
    fun parse(def: ConfigSettingDef, raw: String): JsonElement? = ConfigSchema.parseInput(def.type, raw)
}
