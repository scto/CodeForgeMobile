/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 *
 * Zustand und Ereignisse des grafischen Editors für settings.json, lsp.json und workspace.json.
 */
package com.codeforge.feature.settings.config

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.config.ConfigGroup
import com.codeforge.core.domain.config.ConfigSettingDef
import com.codeforge.core.domain.config.IdeConfigFileKind
import com.codeforge.core.domain.workspace.WorkspaceFolderRef
import kotlinx.serialization.json.JsonElement

/** Eine Zeile: Einstellung mit dem Wert aus der Datei ([explicit] `null` = Vorgabe gilt). */
@Immutable
data class ConfigRow(val def: ConfigSettingDef, val explicit: JsonElement?) {
    /** Wirksamer Wert. */
    val value: JsonElement? get() = explicit ?: def.default

    /** Steht in der Datei (geändert gegenüber der Vorgabe). */
    val modified: Boolean get() = explicit != null
}

/** Abschnitt mit seinen Zeilen. */
@Immutable
data class ConfigSection(val group: ConfigGroup, val rows: List<ConfigRow>) {
    /** Zahl der geänderten Einstellungen. */
    val modifiedCount: Int get() = rows.count { it.modified }
}

/** UI-Zustand. */
@Immutable
data class ConfigEditorUiState(
    val file: IdeConfigFileKind = IdeConfigFileKind.SETTINGS,
    val query: String = "",
    val onlyModified: Boolean = false,
    val sections: List<ConfigSection> = emptyList(),
    /** Pfad der angezeigten Datei. */
    val path: String = "",
    /** Ein Projekt ist geöffnet (sonst kein Reiter „Projekt“). */
    val projectOpen: Boolean = false,
    /** Name des Workspace (Datei) oder `null` bei einem einzelnen Ordner. */
    val workspaceName: String? = null,
    /** Wurzelordner des Workspace (Reiter „Ordner“ nur bei einer Workspace-Datei). */
    val folders: List<WorkspaceFolderRef> = emptyList(),
    /** Gewählter Ordner für den Reiter „Ordner“. */
    val folder: String? = null,
    /** Datei ist kein gültiges JSONC: nur über „Als JSON öffnen“ reparierbar. */
    val invalid: Boolean = false,
    val loading: Boolean = true,
)

/** Aktionen. */
sealed interface ConfigEditorUiEvent {
    /** Datei (Reiter) wählen. */
    data class SelectFile(val file: IdeConfigFileKind) : ConfigEditorUiEvent
    /** Ordner für den Reiter „Ordner“ wählen. */
    data class SelectFolder(val path: String) : ConfigEditorUiEvent
    /** Suchtext. */
    data class Query(val query: String) : ConfigEditorUiEvent
    /** Nur geänderte Einstellungen zeigen. */
    data class OnlyModified(val enabled: Boolean) : ConfigEditorUiEvent
    /** Wert in die Datei schreiben. */
    data class SetValue(val def: ConfigSettingDef, val value: JsonElement) : ConfigEditorUiEvent
    /** Eintrag aus der Datei entfernen (Vorgabe gilt). */
    data class Reset(val def: ConfigSettingDef) : ConfigEditorUiEvent
    /** Datei im Editor öffnen. */
    data object OpenJson : ConfigEditorUiEvent
    /** Datei und Schema neu laden. */
    data object Reload : ConfigEditorUiEvent
}

/** Einmalige Rückmeldungen. */
sealed interface ConfigEditorUiEffect {
    /** Hinweis als Snackbar. */
    data class Message(val text: String) : ConfigEditorUiEffect
}
