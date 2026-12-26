// Modul: :feature:welcome
package com.codeforge.feature.welcome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.common.crash.CfmCrashHandler
import com.codeforge.core.domain.model.RecentProject
import com.codeforge.core.domain.repository.LegacyProjectMigrator
import com.codeforge.core.domain.repository.ProjectsDirectoryProvider
import com.codeforge.core.domain.repository.RecentProjectsRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.codeforge.core.domain.repository.GitSafeDirectoryRepository
import com.codeforge.core.domain.workspace.CfmWorkspaceFile
import com.codeforge.core.domain.workspace.WorkspaceSessionRepository
import java.io.File
import javax.inject.Inject

/** ViewModel des Startbildschirms. */
@HiltViewModel
class WelcomeViewModel @Inject constructor(
    private val recentProjectsRepository: RecentProjectsRepository,
    private val projectsDirectoryProvider: ProjectsDirectoryProvider? = null,
    private val legacyProjectMigrator: LegacyProjectMigrator? = null,
    private val safeDirectory: GitSafeDirectoryRepository? = null,
    // Workspace-Dateien (*.cfm-workspace) und einzelne Ordner öffnen.
    private val sessions: WorkspaceSessionRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WelcomeUiState(workspaceDirectory = sessions?.defaultDirectory.orEmpty()))
    /** UI-Zustand. */
    val uiState: StateFlow<WelcomeUiState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<WelcomeUiEffect>()
    /** Einmalige Effekte. */
    val effect: SharedFlow<WelcomeUiEffect> = _effect.asSharedFlow()

    private val recent = MutableStateFlow<List<RecentProject>>(emptyList())
    private val discovered = MutableStateFlow<List<RecentProject>>(emptyList())

    init {
        recentProjectsRepository.recentProjects
            .onEach { recent.value = it; _uiState.update { s -> s.copy(isLoading = false) } }
            .launchIn(viewModelScope)

        combine(recent, discovered) { r, d ->
            ProjectDiscovery.merge(r, d) to ProjectDiscovery.autoListedPaths(d)
        }.onEach { (projects, auto) ->
            _uiState.update { it.copy(recentProjects = projects, autoListedPaths = auto) }
        }.launchIn(viewModelScope)

        refreshDiscoveredProjects()

        checkForCrashLogs()
        checkLegacyProjects()
        observeDeletions()
    }

    /** Liest `CodeForgeMobileProjects` neu ein; neue Ordner erscheinen automatisch in der Liste. */
    private fun refreshDiscoveredProjects() = viewModelScope.launch(Dispatchers.IO) {
        val workspaces = sessions?.let { WelcomeWorkspaces.scan(File(it.defaultDirectory)) }.orEmpty()
        val root = projectsDirectoryProvider?.getProjectsRoot()
        discovered.value = root?.let(ProjectDiscovery::scan).orEmpty() + workspaces
        root?.let(ProjectTrash::purgeLeftovers)
    }

    private fun checkForCrashLogs() = viewModelScope.launch(Dispatchers.IO) {
        val root = projectsDirectoryProvider?.getProjectsRoot() ?: return@launch
        val crashDir = File(root, ".cfm/crash")
        val ackFile = File(crashDir, ".acknowledged")
        val acknowledgedNames = if (ackFile.exists()) {
            ackFile.readLines().map { it.trim() }.toSet()
        } else {
            emptySet()
        }

        val crashLogs = CfmCrashHandler.listCrashLogs(crashDir)
        val unacknowledged = crashLogs.firstOrNull { it.name !in acknowledgedNames }
        if (unacknowledged != null) {
            _uiState.update { it.copy(pendingCrashLog = unacknowledged) }
        }
    }

    private fun markCrashLogAcknowledged(file: File) {
        try {
            val ackFile = File(file.parentFile, ".acknowledged")
            ackFile.appendText("${file.name}\n")
        } catch (_: Throwable) {}
    }

    private fun checkLegacyProjects() = viewModelScope.launch {
        val migrator = legacyProjectMigrator ?: return@launch
        if (migrator.hasLegacyProjects() && !migrator.isMigrationDeclined()) {
            val count = migrator.listLegacyProjects().size
            _uiState.update { it.copy(showMigrationDialog = true, legacyProjectsCount = count) }
        }
    }

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: WelcomeUiEvent) {
        when (event) {
            WelcomeUiEvent.CreateProjectClicked -> emit(WelcomeUiEffect.NavigateToProjectWizard)
            WelcomeUiEvent.ImportProjectClicked -> emit(WelcomeUiEffect.NavigateToImportPicker)
            WelcomeUiEvent.CloneProjectClicked -> emit(WelcomeUiEffect.NavigateToCloneDialog)
            WelcomeUiEvent.TerminalClicked -> emit(WelcomeUiEffect.NavigateToTerminal)
            WelcomeUiEvent.SettingsClicked -> emit(WelcomeUiEffect.NavigateToSettings)
            WelcomeUiEvent.RefreshProjects -> refreshDiscoveredProjects()
            is WelcomeUiEvent.RecentProjectSelected ->
                _uiState.update { it.copy(selectedProjectId = event.projectId) }
            is WelcomeUiEvent.RecentProjectOpened -> openRecentProject(event.projectId)
            is WelcomeUiEvent.RecentProjectRemoved -> removeRecentProject(event.projectId)
            is WelcomeUiEvent.RecentProjectDeleteRequested ->
                _uiState.update { s -> s.copy(pendingDelete = s.recentProjects.find { it.id == event.projectId }) }
            WelcomeUiEvent.DeleteProjectDismissed -> _uiState.update { it.copy(pendingDelete = null) }
            WelcomeUiEvent.DeleteProjectConfirmed -> deletePendingProject()
            is WelcomeUiEvent.ProjectNameRequested -> requestName(event)
            is WelcomeUiEvent.ProjectNameConfirmed -> confirmName(event.name)
            WelcomeUiEvent.ProjectNameDismissed -> _uiState.update { it.copy(pendingName = null) }
            is WelcomeUiEvent.RecentProjectSettingsClicked -> openProjectSettings(event.projectId)
            WelcomeUiEvent.NewWorkspaceClicked -> _uiState.update { it.copy(workspaceDialog = WorkspaceDialogMode.CREATE) }
            WelcomeUiEvent.OpenWorkspaceClicked -> _uiState.update { it.copy(workspaceDialog = WorkspaceDialogMode.OPEN) }
            WelcomeUiEvent.WorkspaceDialogDismissed -> _uiState.update { it.copy(workspaceDialog = null) }
            is WelcomeUiEvent.CreateWorkspaceConfirmed -> createWorkspace(event.name, event.folders)
            is WelcomeUiEvent.OpenWorkspaceConfirmed -> openWorkspaceFile(event.path)

            // Task 55 Crash-Log Events
            WelcomeUiEvent.ViewCrashLogClicked -> viewCrashDetails()
            WelcomeUiEvent.ShareCrashLogClicked -> shareCrashLog()
            WelcomeUiEvent.DeleteCrashLogClicked -> deleteCrashLog()
            WelcomeUiEvent.DismissCrashLogClicked -> dismissCrashLog()
            WelcomeUiEvent.DismissCrashDetails -> _uiState.update { it.copy(showCrashDetails = false) }

            // Task 55 Migration Events
            WelcomeUiEvent.ConfirmMigrationClicked -> executeMigration()
            WelcomeUiEvent.DeclineMigrationClicked -> declineMigration()
        }
    }

    private fun viewCrashDetails() {
        val file = _uiState.value.pendingCrashLog ?: return
        val text = try { file.readText() } catch (e: Exception) { e.message.orEmpty() }
        _uiState.update { it.copy(showCrashDetails = true, crashDetailsText = text) }
    }

    private fun shareCrashLog() {
        val file = _uiState.value.pendingCrashLog ?: return
        emit(WelcomeUiEffect.ShareCrashFile(file))
    }

    private fun deleteCrashLog() {
        val file = _uiState.value.pendingCrashLog ?: return
        file.delete()
        markCrashLogAcknowledged(file)
        _uiState.update { it.copy(pendingCrashLog = null, showCrashDetails = false) }
        emit(WelcomeUiEffect.ShowSnackbar(Res.string(R.string.crash_report_deleted)))
    }

    private fun dismissCrashLog() {
        val file = _uiState.value.pendingCrashLog ?: return
        markCrashLogAcknowledged(file)
        _uiState.update { it.copy(pendingCrashLog = null, showCrashDetails = false) }
    }

    private fun executeMigration() = viewModelScope.launch {
        _uiState.update { it.copy(showMigrationDialog = false) }
        val migrator = legacyProjectMigrator ?: return@launch
        val result = migrator.migrateLegacyProjects()
        result.fold(
            onSuccess = { summary ->
                emit(WelcomeUiEffect.ShowSnackbar(
                    Res.string(R.string.migration_success, summary.movedProjectCount, summary.backupZipPath.orEmpty())
                ))
            },
            onFailure = { error ->
                emit(WelcomeUiEffect.ShowSnackbar(
                    Res.string(R.string.migration_failed, error.message.orEmpty())
                ))
            }
        )
    }

    private fun declineMigration() = viewModelScope.launch {
        legacyProjectMigrator?.setMigrationDeclined(true)
        _uiState.update { it.copy(showMigrationDialog = false) }
    }

    private fun openProjectSettings(projectId: String) = viewModelScope.launch {
        val project = _uiState.value.recentProjects.find { it.id == projectId }
        if (project != null) {
            _effect.emit(WelcomeUiEffect.NavigateToProjectSettings(project.path))
        } else {
            _effect.emit(WelcomeUiEffect.ShowSnackbar(Res.string(R.string.welcome_projekt_nicht_gefunden)))
        }
    }

    private fun openRecentProject(projectId: String) = viewModelScope.launch {
        val project = _uiState.value.recentProjects.find { it.id == projectId }
        when {
            project == null -> {
                _effect.emit(WelcomeUiEffect.ShowSnackbar(Res.string(R.string.welcome_projekt_nicht_gefunden)))
            }
            WelcomeWorkspaces.isWorkspace(project) -> {
                openWorkspaceFile(project.path)
            }
            else -> {
                recentProjectsRepository.addOrUpdate(project.copy(lastOpenedEpochMillis = System.currentTimeMillis()))
                // Ordner allein öffnen (ein zuvor offener Workspace mit demselben Hauptordner gilt dann nicht mehr).
                sessions?.openFolder(project.path)
                _effect.emit(WelcomeUiEffect.NavigateToEditor(project.path))
            }
        }
    }

    // Workspace-Datei öffnen: in die Liste eintragen und zum Hauptordner navigieren.
    private fun openWorkspaceFile(path: String) {
        val repo = sessions ?: return
        _uiState.update { it.copy(workspaceDialog = null) }
        viewModelScope.launch {
            repo.openWorkspace(path.trim())
                .onSuccess { session ->
                    val file = File(session.file ?: path)
                    recentProjectsRepository.addOrUpdate(WelcomeWorkspaces.entry(file, System.currentTimeMillis()))
                    _effect.emit(WelcomeUiEffect.NavigateToEditor(session.primary))
                }
                .onFailure { _effect.emit(WelcomeUiEffect.ShowSnackbar(it.message ?: path)) }
        }
    }

    // Neue Workspace-Datei im Vorgabeordner anlegen und öffnen.
    private fun createWorkspace(name: String, folders: List<String>) {
        val repo = sessions ?: return
        val file = WelcomeWorkspaces.fileFor(File(repo.defaultDirectory), name)
        if (file == null) {
            emit(WelcomeUiEffect.ShowSnackbar(Res.string(R.string.welcome_workspace_name_fehler, name)))
            return
        }
        _uiState.update { it.copy(workspaceDialog = null) }
        viewModelScope.launch {
            repo.createWorkspace(file.path, folders)
                .onSuccess { session ->
                    recentProjectsRepository.addOrUpdate(WelcomeWorkspaces.entry(File(session.file ?: file.path), System.currentTimeMillis()))
                    refreshDiscoveredProjects()
                    _effect.emit(WelcomeUiEffect.NavigateToEditor(session.primary))
                }
                .onFailure { _effect.emit(WelcomeUiEffect.ShowSnackbar(it.message ?: name)) }
        }
    }

    private fun removeRecentProject(projectId: String) = viewModelScope.launch {
        val project = _uiState.value.recentProjects.find { it.id == projectId }
        // Projekte im Projektstamm werden immer automatisch gelistet – Entfernen wäre wirkungslos.
        if (project != null && ProjectDiscovery.normalize(project.path) in _uiState.value.autoListedPaths) return@launch
        recentProjectsRepository.remove(projectId)
    }

    /**
     * Löscht den Ordner des bestätigten Projekts (nur im Projektstamm) im Hintergrund: Er verschwindet sofort aus der
     * Liste, der Fortschritt steht oben im Startbildschirm ([ProjectTrash]).
     */
    private fun deletePendingProject() {
        val project = _uiState.value.pendingDelete ?: return
        _uiState.update { it.copy(pendingDelete = null) }
        // Workspace-Datei: nur die Datei löschen, die Ordner bleiben unberührt.
        if (WelcomeWorkspaces.isWorkspace(project)) {
            viewModelScope.launch {
                val deleted = withContext(Dispatchers.IO) { File(project.path).delete() }
                recentProjectsRepository.remove(project.id)
                refreshDiscoveredProjects()
                val msg = if (deleted) Res.string(R.string.welcome_projekt_geloescht, project.name) else Res.string(R.string.welcome_projekt_loeschen_fehlgeschlagen)
                _effect.emit(WelcomeUiEffect.ShowSnackbar(msg))
            }
            return
        }
        viewModelScope.launch {
            val root = projectsDirectoryProvider?.getProjectsRoot()
            val started = root != null && withContext(Dispatchers.IO) { ProjectTrash.delete(root, File(project.path)) }
            if (started) {
                recentProjectsRepository.remove(project.id)
                refreshDiscoveredProjects()
            } else {
                _effect.emit(WelcomeUiEffect.ShowSnackbar(Res.string(R.string.welcome_projekt_loeschen_fehlgeschlagen)))
            }
        }
    }

    private fun observeDeletions() {
        var finished = emptySet<Long>()
        ProjectTrash.deletions.onEach { list ->
            _uiState.update { it.copy(deletions = list) }
            list.filter { it.done && it.id !in finished }.forEach { d ->
                val res = if (d.failed) R.string.welcome_projekt_loeschen_fehlgeschlagen else R.string.welcome_projekt_geloescht
                _effect.emit(WelcomeUiEffect.ShowSnackbar(if (d.failed) Res.string(res) else Res.string(res, d.name)))
                if (d.failed) refreshDiscoveredProjects()
            }
            finished = list.filter { it.done }.mapTo(HashSet()) { it.id }
        }.launchIn(viewModelScope)
    }

    private fun requestName(event: WelcomeUiEvent.ProjectNameRequested) {
        val project = _uiState.value.recentProjects.find { it.id == event.projectId } ?: return
        viewModelScope.launch {
            val root = projectsDirectoryProvider?.getProjectsRoot()
            val suggested = when {
                event.kind == ProjectNameKind.RENAME -> project.name
                WelcomeWorkspaces.isWorkspace(project) -> WelcomeWorkspaces.copyName(File(project.path))
                else -> root?.let { ProjectOperations.copyName(it, project.name) } ?: "${project.name}-kopie"
            }
            _uiState.update { it.copy(pendingName = ProjectNameAction(project, event.kind, suggested)) }
        }
    }

    // Benennt um oder dupliziert (nur im Projektstamm), trägt den neuen Pfad ein und pflegt `safe.directory`.
    private fun confirmName(name: String) {
        val action = _uiState.value.pendingName ?: return
        _uiState.update { it.copy(pendingName = null) }
        viewModelScope.launch {
            val source = File(action.project.path)
            val result = withContext(Dispatchers.IO) { renamed(action.kind, source, name) }
            if (result == null) {
                _effect.emit(WelcomeUiEffect.ShowSnackbar(Res.string(R.string.welcome_workspace_name_fehler, name)))
                return@launch
            }
            if (action.kind == ProjectNameKind.RENAME) recentProjectsRepository.remove(action.project.id)
            val entry = if (result.isFile) {
                WelcomeWorkspaces.entry(result, System.currentTimeMillis())
            } else {
                action.project.copy(id = result.absolutePath, name = result.name, path = result.absolutePath, lastOpenedEpochMillis = System.currentTimeMillis())
            }
            recentProjectsRepository.addOrUpdate(entry)
            if (File(result, ".git").exists()) safeDirectory?.ensure(result.absolutePath)
            refreshDiscoveredProjects()
            val done = if (action.kind == ProjectNameKind.RENAME) R.string.welcome_workspace_umbenannt else R.string.welcome_workspace_dupliziert
            _effect.emit(WelcomeUiEffect.ShowSnackbar(Res.string(done, result.name)))
        }
    }

    // Umbenennen/Duplizieren: Workspace-Datei im selben Ordner, Projektordner nur im Projektstamm.
    private fun renamed(kind: ProjectNameKind, source: File, name: String): File? {
        if (CfmWorkspaceFile.isWorkspaceFile(source.path)) {
            return if (kind == ProjectNameKind.RENAME) WelcomeWorkspaces.rename(source, name) else WelcomeWorkspaces.duplicate(source, name)
        }
        val root = projectsDirectoryProvider?.getProjectsRoot()?.takeIf { ProjectOperations.isValidName(name) } ?: return null
        return when (kind) {
            ProjectNameKind.RENAME -> ProjectOperations.rename(root, source, name)
            ProjectNameKind.DUPLICATE -> ProjectOperations.duplicate(root, source, name)
        }
    }

    private fun emit(effect: WelcomeUiEffect) = viewModelScope.launch {
        _effect.emit(effect)
    }
}
