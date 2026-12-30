// Modul: :feature:git
package com.codeforge.feature.git

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.model.GitCloneOptions
import com.codeforge.core.domain.model.GitCloneProgress
import com.codeforge.core.domain.model.RecentProject
import com.codeforge.core.domain.repository.GitRepository
import com.codeforge.core.domain.repository.ProjectsDirectoryProvider
import com.codeforge.core.domain.repository.RecentProjectsRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Steuert das Klonen eines Repositories (Eingaben, Fortschritt, Abbruch und Navigation). */
@HiltViewModel
class GitCloneViewModel @Inject constructor(
    private val gitRepository: GitRepository,
    private val recentProjectsRepository: RecentProjectsRepository,
    private val projectsDirectoryProvider: ProjectsDirectoryProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        GitCloneUiState(targetDirectory = projectsDirectoryProvider.getProjectsRoot().absolutePath)
    )
    /** UI-Zustand. */
    val uiState: StateFlow<GitCloneUiState> = _uiState.asStateFlow()

    private val _effect = MutableSharedFlow<GitCloneUiEffect>()
    /** Einmalige Effekte. */
    val effect: SharedFlow<GitCloneUiEffect> = _effect.asSharedFlow()

    /** Verarbeitet eine Aktion des Nutzers. */
    fun onEvent(event: GitCloneUiEvent) {
        when (event) {
            is GitCloneUiEvent.UrlChanged -> _uiState.update {
                // Andere URL → geladene Branches gehören nicht mehr dazu.
                it.copy(repositoryUrl = event.url, remoteBranches = emptyList(), defaultBranch = null, branchesError = null)
            }
            is GitCloneUiEvent.BranchChanged -> _uiState.update { it.copy(branch = event.branch.trim()) }
            GitCloneUiEvent.LoadBranches -> loadBranches()
            is GitCloneUiEvent.SubmodulesChanged -> _uiState.update { it.copy(submodules = event.enabled) }
            is GitCloneUiEvent.ShallowChanged -> _uiState.update { it.copy(shallow = event.enabled) }

            is GitCloneUiEvent.TargetDirChanged ->
                _uiState.update { it.copy(targetDirectory = event.path, targetEdited = true) }

            GitCloneUiEvent.ScreenResumed -> refreshDefaultTarget()
            GitCloneUiEvent.CloneClicked -> startClone()
            GitCloneUiEvent.RetryClicked -> startClone()
        }
    }

    /**
     * Setzt den Standard-Zielordner (`CodeForgeMobileProjects` im externen Speicher) neu, solange der Nutzer ihn
     * nicht geändert hat. Der Pfad hängt von der Speicherberechtigung ab und darf nicht nur einmal gelesen werden.
     */
    private fun refreshDefaultTarget() {
        _uiState.update { s ->
            if (s.targetEdited) s else s.copy(targetDirectory = projectsDirectoryProvider.getProjectsRoot().absolutePath)
        }
    }

    private fun loadBranches() {
        val url = _uiState.value.repositoryUrl.trim()
        if (url.isEmpty() || _uiState.value.branchesLoading) return
        _uiState.update { it.copy(branchesLoading = true, branchesError = null) }
        viewModelScope.launch {
            gitRepository.remoteBranches(url)
                .onSuccess { result ->
                    _uiState.update { s ->
                        if (s.repositoryUrl.trim() != url) return@update s.copy(branchesLoading = false)
                        s.copy(
                            branchesLoading = false,
                            remoteBranches = result.branches,
                            defaultBranch = result.defaultBranch,
                        )
                    }
                }
                .onFailure { e -> _uiState.update { it.copy(branchesLoading = false, branchesError = e.message) } }
        }
    }

    private fun startClone() {
        refreshDefaultTarget()
        val state = _uiState.value
        if (state.repositoryUrl.isBlank() || state.targetDirectory.isBlank()) {
            _uiState.update { it.copy(phase = GitClonePhase.FAILED, errorMessage = Res.string(R.string.git_url_und_zielverzeichnis_duerfen_nicht)) }
            return
        }

        val repoName = state.repositoryUrl.substringAfterLast('/').removeSuffix(".git")
        val fullTargetPath = "${state.targetDirectory}/$repoName"

        _uiState.update { it.copy(phase = GitClonePhase.CLONING, progressPercent = 0, errorMessage = null) }

        viewModelScope.launch {
            val options = GitCloneOptions(
                branch = state.branch.ifBlank { null },
                submodules = state.submodules,
                depth = if (state.shallow) 1 else null,
            )
            gitRepository.clone(state.repositoryUrl, fullTargetPath, options).collect { progress ->
                when (progress) {
                    is GitCloneProgress.InProgress ->
                        _uiState.update { it.copy(currentTask = progress.taskTitle, progressPercent = progress.percent) }

                    GitCloneProgress.Completed -> {
                        _uiState.update { it.copy(phase = GitClonePhase.DONE) }
                        recentProjectsRepository.addOrUpdate(
                            RecentProject(
                                id = fullTargetPath,
                                name = repoName,
                                path = fullTargetPath,
                                lastOpenedEpochMillis = System.currentTimeMillis()
                            )
                        )
                        _effect.emit(GitCloneUiEffect.NavigateToFileTree(fullTargetPath))
                    }

                    is GitCloneProgress.Failed ->
                        _uiState.update { it.copy(phase = GitClonePhase.FAILED, errorMessage = progress.message) }
                }
            }
        }
    }
}
