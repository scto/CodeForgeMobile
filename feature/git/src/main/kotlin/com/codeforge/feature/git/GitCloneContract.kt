// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.runtime.Immutable

/** Phase des Klonens. */
enum class GitClonePhase { IDLE, CLONING, DONE, FAILED }

/** Zustand des Klon-Bildschirms (URL, Zielordner, Fortschritt, Phase, Fehler). */
@Immutable
data class GitCloneUiState(
    val repositoryUrl: String = "",
    val targetDirectory: String = "",
    /** true, sobald der Nutzer den Zielordner selbst geändert hat; dann wird er nie automatisch ersetzt. */
    val targetEdited: Boolean = false,
    val currentTask: String = "",
    val progressPercent: Int = 0,
    val phase: GitClonePhase = GitClonePhase.IDLE,
    val errorMessage: String? = null,
    /** Branch, der ausgecheckt wird; leer = Standard-Branch des Remotes. */
    val branch: String = "",
    /** Vom Remote geladene Branches (leer, bis „Branches laden“ lief). */
    val remoteBranches: List<String> = emptyList(),
    /** Standard-Branch des Remotes (`HEAD`), falls bekannt. */
    val defaultBranch: String? = null,
    val branchesLoading: Boolean = false,
    /** Fehler beim Laden der Branches (Klonen bleibt möglich). */
    val branchesError: String? = null,
    /** Submodule rekursiv mitklonen. */
    val submodules: Boolean = false,
    /** Flach klonen (nur der neueste Commit). */
    val shallow: Boolean = false,
)

/** Aktionen im Klon-Bildschirm. */
sealed interface GitCloneUiEvent {
    /** Die URL wurde geändert. */
    data class UrlChanged(val url: String) : GitCloneUiEvent
    /** Der Zielordner wurde geändert. */
    data class TargetDirChanged(val path: String) : GitCloneUiEvent
    /** Branch eingegeben oder aus der Liste gewählt. */
    data class BranchChanged(val branch: String) : GitCloneUiEvent
    /** Branches des Remotes laden. */
    data object LoadBranches : GitCloneUiEvent
    /** Submodule mitklonen an/aus. */
    data class SubmodulesChanged(val enabled: Boolean) : GitCloneUiEvent

    /** Flacher Klon (`--depth 1`) an/aus. */
    data class ShallowChanged(val enabled: Boolean) : GitCloneUiEvent
    /** Bildschirm wurde (wieder) sichtbar, z. B. nach Erteilen der Speicherberechtigung. */
    data object ScreenResumed : GitCloneUiEvent
    /** Klonen starten. */
    data object CloneClicked : GitCloneUiEvent
    /** Nach einem Fehler erneut versuchen. */
    data object RetryClicked : GitCloneUiEvent
}

/** Einmalige Effekte des Klon-Bildschirms. */
sealed interface GitCloneUiEffect {
    /** Zum Dateibaum des geklonten Projekts wechseln. */
    data class NavigateToFileTree(val rootPath: String) : GitCloneUiEffect
}
