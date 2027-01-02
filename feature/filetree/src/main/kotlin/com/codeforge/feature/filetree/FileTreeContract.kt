/**
 * Modul: :feature:filetree
 * @author Thomas Schmid
 *
 * Der Baum wird als flache Zeilenliste ([FileTreeEntry]) im ViewModel aufgebaut
 * ([FileTreeBuilder]); Sortierung, Ansicht und Expand-Zustand liegen im State.
 */
package com.codeforge.feature.filetree

import androidx.compose.runtime.Immutable

/** Art der Dateiaktion. */
enum class FileTreeActionType { CREATE_FILE, CREATE_DIRECTORY, RENAME }

/** Ausstehende Dateiaktion mit Zielpfad. */
data class FileTreeAction(val type: FileTreeActionType, val targetPath: String)

/** Langgedrückter Knoten, für den das Kontextmenü (Umbenennen/Löschen) angezeigt wird. */
data class FileTreeContextTarget(val path: String, val isDirectory: Boolean)

/** Zwischenablage des Dateibaums: [cut] = verschieben statt kopieren. */
@Immutable
data class FileTreeClipboard(val path: String, val isDirectory: Boolean, val cut: Boolean)

/** Datei-Aktionen der Zwischenablage (Ausschneiden, Kopieren, Einfügen, Pfad kopieren). */
enum class FileTreeClipAction {
    /** Zum Verschieben vormerken. */
    CUT,

    /** Zum Kopieren vormerken. */
    COPY,

    /** In den Ordner (bzw. Ordner der Datei) des Kontextmenüs einfügen. */
    PASTE,

    /** In die Projektwurzel einfügen (Leiste über dem Baum). */
    PASTE_ROOT,

    /** Zwischenablage leeren. */
    CLEAR,

    /** Absoluten Pfad in die System-Zwischenablage. */
    COPY_PATH,

    /** Pfad relativ zur Projektwurzel in die System-Zwischenablage. */
    COPY_RELATIVE_PATH,
}

/** Ein im PT-Menü angebotenes Plugin-Werkzeug. */
@Immutable
data class FileTreeTool(val pluginId: String, val tool: com.codeforge.core.domain.extension.ToolContribution)

/** Phase eines Plugin-Werkzeugs. */
enum class ToolPhase { INSTALLING, RUNNING, DONE }

/** Zustand des Werkzeug-Dialogs: Eingabe/Bestätigung → ggf. Installation fehlender Programme → Lauf mit Live-Ausgabe. */
sealed interface ToolDialogState {
    /** Das betroffene Werkzeug. */
    val item: FileTreeTool

    /** Eingabeformular des Werkzeugs. */
    data class Form(override val item: FileTreeTool, val input: String) : ToolDialogState
    /** Installationsabfrage des Werkzeugs. */
    data class Install(
        override val item: FileTreeTool,
        val input: String,
        val missing: List<com.codeforge.core.domain.extension.RequirementContribution>
    ) : ToolDialogState
    /** Werkzeug läuft. */
    data class Running(
        override val item: FileTreeTool,
        val phase: ToolPhase,
        val lines: List<String> = emptyList(),
        val exitCode: Int? = null,
        val timedOut: Boolean = false
    ) : ToolDialogState
}

/** Zustand des Dateibaums (Einträge, Optionen, Dialoge, Werkzeuge). */
@Immutable
data class FileTreeUiState(
    val rootPath: String = "",
    /** Weitere Wurzelordner des Workspace (absolute Pfade). */
    val workspaceRoots: Set<String> = emptySet(),
    val pendingAction: FileTreeAction? = null,
    val contextTarget: FileTreeContextTarget? = null,
    /** Git-Aktionen für [contextTarget]; `null` außerhalb eines Repositories. */
    val contextGit: FileTreeGitContext? = null,
    val deleteConfirmTarget: FileTreeContextTarget? = null,
    val propertiesTarget: FilePropertiesData? = null,
    /** Ausgeschnittener oder kopierter Eintrag, der auf „Einfügen“ wartet. */
    val clipboard: FileTreeClipboard? = null,
    /** Wird bei jeder Dateisystem-Mutation erhöht und löst einen Neuaufbau der Zeilenliste aus. */
    val refreshToken: Int = 0,
    /** Sortierung/Ansicht/Versteckte (persistiert in den App-Einstellungen). */
    val options: FileTreeOptions = FileTreeOptions(),
    /** Aktuell sichtbare Zeilen des Baums (im ViewModel auf IO berechnet). */
    val entries: List<FileTreeEntry> = emptyList(),
    /** Git-Status zum Einfärben der Namen; leer, wenn deaktiviert oder kein Repository. */
    val gitStatus: FileTreeGitStatus = FileTreeGitStatus.EMPTY,
    /** Von Code-Plugins im Datei-Kontextmenü angebotene Aktionen. */
    val pluginMenuEntries: List<com.codeforge.core.domain.extension.PluginMenuEntry> = emptyList(),
    /** Werkzeuge der aktivierten Plugins (PT-Menü). */
    val tools: List<FileTreeTool> = emptyList(),
    val toolDialog: ToolDialogState? = null,
    /** Folgeänderungen eines Umbenennens, die bestätigt werden müssen. */
    val renamePlan: RenamePlanState? = null,
    /** Folgeänderungen werden gerade ermittelt (Sprachserver/Projekt durchsuchen). */
    val isPlanningRename: Boolean = false
)

/** Umbenennen mit Folgeänderungen ([plan]) auf den neuen Namen [newName]. */
@Immutable
data class RenamePlanState(val plan: com.codeforge.core.domain.refactoring.RenameRefactorPlan, val newName: String)

/** Aktionen im Dateibaum. */
sealed interface FileTreeUiEvent {
    /** Workspace-Befehl [commandId] (`cfm.workspace.*`) für den Eintrag des Kontextmenüs. */
    data class WorkspaceAction(val commandId: String) : FileTreeUiEvent
    /** Werkzeug eines Plugins gewählt. */
    data class ToolClicked(val pluginId: String, val toolId: String) : FileTreeUiEvent
    /** Eingabe des Werkzeugs geändert. */
    data class ToolInputChanged(val value: String) : FileTreeUiEvent
    /** Werkzeugformular bestätigt. */
    data object ToolFormConfirmed : FileTreeUiEvent
    /** Installation des Werkzeugs bestätigt. */
    data object ToolInstallConfirmed : FileTreeUiEvent
    /** Werkzeugdialog geschlossen. */
    data object ToolDialogDismissed : FileTreeUiEvent
    /** Klappt Ordner/Modul/Gruppe mit dem Zeilen-[key] auf oder zu. */
    data class ToggleExpanded(val key: String) : FileTreeUiEvent
    /** Sortiermodus geändert. */
    data class SortModeChanged(val value: FileTreeSortMode) : FileTreeUiEvent
    /** Sortierkriterium geändert. */
    data class SortByChanged(val value: FileTreeSortBy) : FileTreeUiEvent
    /** Absteigende Sortierung geändert. */
    data class DescendingChanged(val value: Boolean) : FileTreeUiEvent
    /** Ansicht geändert. */
    data class ViewChanged(val value: FileTreeView) : FileTreeUiEvent
    /** Versteckte Dateien ein-/ausblenden. */
    data class ShowHiddenChanged(val value: Boolean) : FileTreeUiEvent

    /** Datei geöffnet. */
    data class FileOpened(val path: String) : FileTreeUiEvent
    /** Kontextmenü angefordert. */
    data class ContextMenuRequested(val path: String, val isDirectory: Boolean) : FileTreeUiEvent
    /** Kontextmenü geschlossen. */
    data object DismissContextMenu : FileTreeUiEvent

    /** Führt einen Plugin-Befehl für die im Kontextmenü gewählte Datei/den Ordner aus. */
    data class RunPluginEntry(val pluginId: String, val commandId: String) : FileTreeUiEvent
    /** Neue Datei. */
    data object CreateFileClicked : FileTreeUiEvent
    /** Neuer Ordner. */
    data object CreateDirectoryClicked : FileTreeUiEvent
    /** Umbenennen. */
    data object RenameClicked : FileTreeUiEvent
    /** Eigenschaften anzeigen. */
    data object PropertiesClicked : FileTreeUiEvent
    /** APK analysieren. */
    data object AnalyzeApkClicked : FileTreeUiEvent
    /** Auf fest eingebaute Texte prüfen. */
    data object ScanHardcodedStringsClicked : FileTreeUiEvent
    /** „Öffnen mit …“ im Kontextmenü (Editor wählen, auch Plugin-Editoren). */
    data object OpenWithClicked : FileTreeUiEvent
    /** Layout nach Compose umwandeln. */
    data object ConvertLayoutToComposeClicked : FileTreeUiEvent
    /** Eigenschaften schließen. */
    data object DismissProperties : FileTreeUiEvent
    /** Löschen angefordert. */
    data object DeleteClicked : FileTreeUiEvent
    /** Löschen bestätigt. */
    data object ConfirmDelete : FileTreeUiEvent
    /** Löschen abgebrochen. */
    data object CancelDelete : FileTreeUiEvent
    /** Aktion mit Namenseingabe bestätigt. */
    data class ActionConfirmed(val inputName: String) : FileTreeUiEvent
    /** Aktion abgebrochen. */
    data object ActionCancelled : FileTreeUiEvent
    /** Umbenennen bestätigt; [adjustReferences] = Folgeänderungen (package/import …) mit anwenden. */
    data class ConfirmRenamePlan(val adjustReferences: Boolean) : FileTreeUiEvent
    /** Umbenennen mit Folgeänderungen abgebrochen. */
    data object CancelRenamePlan : FileTreeUiEvent
    /** Neu einlesen. */
    data object Refresh : FileTreeUiEvent

    /** Ausschneiden, Kopieren, Einfügen, Pfad kopieren. */
    data class Clip(val action: FileTreeClipAction) : FileTreeUiEvent

    /** Git-Aktion für das Ziel des Kontextmenüs. */
    data class GitAction(val action: FileTreeGitAction) : FileTreeUiEvent
}

/** Einmalige Effekte. */
sealed interface FileTreeUiEffect {
    /** Signalisiert der Host-Composable (NavigationDrawer in :app), die Drawer zu schließen. */
    data class FileOpenedInEditor(val path: String) : FileTreeUiEffect
    /** APK-Analyse öffnen. */
    data class OpenApkAnalyzer(val path: String) : FileTreeUiEffect
    /** Prüfung auf fest eingebaute Texte öffnen. */
    data class ScanHardcodedStrings(val path: String) : FileTreeUiEffect
    /** Editor-Auswahl für [path] öffnen. */
    data class OpenWith(val path: String) : FileTreeUiEffect
    /** Layout-Umwandlung öffnen. */
    data class ConvertLayoutToCompose(val path: String) : FileTreeUiEffect
    /** Meldung anzeigen. */
    data class ShowSnackbar(val message: String) : FileTreeUiEffect
    /** Text in die System-Zwischenablage legen. */
    data class CopyText(val text: String) : FileTreeUiEffect
}

/** Git-Aktionen im Kontextmenü des Dateibaums. */
enum class FileTreeGitAction {
    /** Änderungen vormerken (`git add`). */
    STAGE,

    /** Nicht mehr verfolgen (`git rm --cached`). */
    UNTRACK,

    /** Ausführrecht umschalten (`git update-index --chmod`). */
    TOGGLE_EXECUTABLE,

    /** In `.gitignore` eintragen. */
    IGNORE,
}
