// Modul: :feature:welcome
package com.codeforge.feature.welcome

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.model.RecentProject
import java.io.File

/** Zustand des Startbildschirms (zuletzt geöffnete Projekte, Absturzbericht, Migration). */
@Immutable
data class WelcomeUiState(
    val recentProjects: List<RecentProject> = emptyList(),
    val selectedProjectId: String? = null,
    /** Normalisierte Pfade der automatisch aus dem Projektstamm gelisteten Projekte (nicht entfernbar). */
    val autoListedPaths: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    /** Projekt, für das gerade die Löschbestätigung angezeigt wird. */
    val pendingDelete: RecentProject? = null,
    /** Offener Namensdialog (Umbenennen oder Duplizieren). */
    val pendingName: ProjectNameAction? = null,
    /** Löschvorgänge im Hintergrund (Fortschritt oben in der Liste). */
    val deletions: List<ProjectDeletion> = emptyList(),

    // Task 55: Crash-Bericht Dialog
    val pendingCrashLog: File? = null,
    val showCrashDetails: Boolean = false,
    val crashDetailsText: String = "",

    // Task 55: Migration Dialog
    val showMigrationDialog: Boolean = false,
    val legacyProjectsCount: Int = 0,
    /** Offener Workspace-Dialog (neu anlegen oder öffnen). */
    val workspaceDialog: WorkspaceDialogMode? = null,
    /** Vorgabeordner für neue Workspace-Dateien. */
    val workspaceDirectory: String = "",
)

/** Art des Workspace-Dialogs. */
enum class WorkspaceDialogMode {
    /** Neue Workspace-Datei mit gewählten Ordnern. */
    CREATE,

    /** Vorhandene Workspace-Datei öffnen. */
    OPEN,
}

/** Art eines Namensdialogs für einen Workspace. */
enum class ProjectNameKind {
    /** Projektordner umbenennen. */
    RENAME,

    /** Projektordner kopieren (ohne Build-Ausgaben). */
    DUPLICATE,
}

/** Namensdialog für [project]; [suggestedName] ist der Startwert des Eingabefelds. */
@Immutable
data class ProjectNameAction(val project: RecentProject, val kind: ProjectNameKind, val suggestedName: String)

/** Aktionen im Startbildschirm. */
sealed interface WelcomeUiEvent {
    /** Neues Projekt. */
    data object CreateProjectClicked : WelcomeUiEvent
    /** Projekt importieren. */
    data object ImportProjectClicked : WelcomeUiEvent
    /** Projekt klonen. */
    data object CloneProjectClicked : WelcomeUiEvent
    /** Terminal öffnen. */
    data object TerminalClicked : WelcomeUiEvent
    /** Einstellungen öffnen. */
    data object SettingsClicked : WelcomeUiEvent
    /** Projektliste neu laden. */
    data object RefreshProjects : WelcomeUiEvent
    /** Projekt markiert. */
    data class RecentProjectSelected(val projectId: String) : WelcomeUiEvent
    /** Projekt geöffnet. */
    data class RecentProjectOpened(val projectId: String) : WelcomeUiEvent
    /** Projekt aus der Liste entfernt. */
    data class RecentProjectRemoved(val projectId: String) : WelcomeUiEvent
    /** „Projekt löschen“ gewählt: Bestätigung anzeigen. */
    data class RecentProjectDeleteRequested(val projectId: String) : WelcomeUiEvent
    /** Löschen bestätigt: Projektordner wird gelöscht. */
    data object DeleteProjectConfirmed : WelcomeUiEvent
    /** Löschen abgebrochen. */
    data object DeleteProjectDismissed : WelcomeUiEvent

    /** Namensdialog (Umbenennen/Duplizieren) für ein Projekt öffnen. */
    data class ProjectNameRequested(val projectId: String, val kind: ProjectNameKind) : WelcomeUiEvent

    /** Namensdialog mit [name] bestätigt. */
    data class ProjectNameConfirmed(val name: String) : WelcomeUiEvent

    /** Namensdialog geschlossen. */
    data object ProjectNameDismissed : WelcomeUiEvent

    /** „Neuer Workspace“ gewählt. */
    data object NewWorkspaceClicked : WelcomeUiEvent

    /** „Workspace öffnen“ gewählt. */
    data object OpenWorkspaceClicked : WelcomeUiEvent

    /** Workspace-Dialog geschlossen. */
    data object WorkspaceDialogDismissed : WelcomeUiEvent

    /** Neuen Workspace [name] mit [folders] anlegen und öffnen. */
    data class CreateWorkspaceConfirmed(val name: String, val folders: List<String>) : WelcomeUiEvent

    /** Workspace-Datei [path] öffnen. */
    data class OpenWorkspaceConfirmed(val path: String) : WelcomeUiEvent
    /** Projekteinstellungen öffnen. */
    data class RecentProjectSettingsClicked(val projectId: String) : WelcomeUiEvent

    // Task 55 Events
    /** Absturzbericht ansehen. */
    data object ViewCrashLogClicked : WelcomeUiEvent
    /** Absturzbericht teilen. */
    data object ShareCrashLogClicked : WelcomeUiEvent
    /** Absturzbericht löschen. */
    data object DeleteCrashLogClicked : WelcomeUiEvent
    /** Hinweis auf Absturz schließen. */
    data object DismissCrashLogClicked : WelcomeUiEvent
    /** Absturzdetails schließen. */
    data object DismissCrashDetails : WelcomeUiEvent

    /** Migration bestätigt. */
    data object ConfirmMigrationClicked : WelcomeUiEvent
    /** Migration abgelehnt. */
    data object DeclineMigrationClicked : WelcomeUiEvent
}

/** Einmalige Effekte. */
sealed interface WelcomeUiEffect {
    /** Zum Projektassistenten. */
    data object NavigateToProjectWizard : WelcomeUiEffect
    /** Zur Importauswahl. */
    data object NavigateToImportPicker : WelcomeUiEffect
    /** Zum Klon-Dialog. */
    data object NavigateToCloneDialog : WelcomeUiEffect
    /** Zum Terminal. */
    data object NavigateToTerminal : WelcomeUiEffect
    /** Zu den Einstellungen. */
    data object NavigateToSettings : WelcomeUiEffect
    /** Zum Editor. */
    data class NavigateToEditor(val projectPath: String) : WelcomeUiEffect
    /** Zu den Projekteinstellungen. */
    data class NavigateToProjectSettings(val projectPath: String) : WelcomeUiEffect
    /** Meldung anzeigen. */
    data class ShowSnackbar(val message: String) : WelcomeUiEffect
    /** Absturzdatei teilen. */
    data class ShareCrashFile(val file: File) : WelcomeUiEffect
}
