// Modul: :feature:settings
package com.codeforge.feature.settings.suite

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.extension.PluginSettingItem
import com.codeforge.core.domain.extension.TreeSitterLibraryStatus
import com.codeforge.core.domain.model.LspFeature
import com.codeforge.core.ui.LspInfoModel
import com.codeforge.core.ui.LspRuntimeInfo

/** Abschnitt Sprachserver: Schalter des Servers, angebotene [features] und ausgeschaltete [disabled]. */
@Immutable
data class SuiteLspUi(
    val key: String,
    val label: String,
    val languages: List<String>,
    val enabled: Boolean,
    val features: List<LspFeature>,
    val disabled: Set<LspFeature>,
    val settings: List<PluginSettingItem>
)

/** Abschnitt Formatierer: Name, Dateiendungen, Befehl und die zugehörigen Einstellungen. */
@Immutable
data class SuiteFormatterUi(
    val label: String,
    val extensions: List<String>,
    val command: String,
    val settings: List<PluginSettingItem>
)

/** Datei des Plugins (Grammatik, Snippets, Query) mit Zustand. */
@Immutable
data class SuiteFileUi(val label: String, val path: String, val present: Boolean, val detail: String = "")

/** Abschnitt Sprachdateien: TextMate-Grammatik, Snippets, Tree-sitter-Queries und Zustand der Bibliothek. */
@Immutable
data class SuiteFilesUi(
    val textMate: List<SuiteFileUi> = emptyList(),
    val snippets: List<SuiteFileUi> = emptyList(),
    val queries: List<SuiteFileUi> = emptyList(),
    val library: TreeSitterLibraryStatus? = null,
    val libraryAbis: List<String> = emptyList()
)

/** Befehl der Befehlspalette mit Suchbegriffen, Bedingungen und Ziel. */
@Immutable
data class SuiteCommandUi(
    val id: String,
    val title: String,
    val keywords: List<String>,
    val requiresActiveFile: Boolean,
    val requiresSelection: Boolean,
    val target: String?
)

/** Zustand der Suite-Einstellungen. */
@Immutable
data class SuiteSettingsUiState(
    val pluginId: String = "",
    val title: String = "",
    val version: String = "",
    val isLoading: Boolean = true,
    /** Plugin ist keine Suite (oder nicht mehr aktiv). */
    val notFound: Boolean = false,
    val lsp: SuiteLspUi? = null,
    val formatter: SuiteFormatterUi? = null,
    /** Einstellungen ohne eigenen Abschnitt. */
    val general: List<PluginSettingItem> = emptyList(),
    val values: Map<String, String> = emptyMap(),
    val files: SuiteFilesUi? = null,
    val commands: List<SuiteCommandUi> = emptyList(),
    /** Fehlende Voraussetzungen (Programmnamen). */
    val missing: List<String> = emptyList(),
    /** Laufende Installation: letzte Zeile und Prozent. */
    val installLine: String? = null,
    val installPercent: Int? = null,
    val infoModel: LspInfoModel? = null,
    val infoRuntime: LspRuntimeInfo? = null,
    /** Inhalt von licenses/NOTICE.md, solange der Dialog offen ist. */
    val notice: String? = null
)

/** Aktionen in den Suite-Einstellungen. */
sealed interface SuiteSettingsUiEvent {
    /** Sprachserver ein- oder ausschalten. */
    data class SetServerEnabled(val enabled: Boolean) : SuiteSettingsUiEvent
    /** Fähigkeit des Servers schalten. */
    data class SetFeature(val feature: LspFeature, val enabled: Boolean) : SuiteSettingsUiEvent
    /** Plugin-Einstellung ändern; `null` = Vorgabe. */
    data class SettingChanged(val key: String, val value: String?) : SuiteSettingsUiEvent
    /** Fehlende Programme installieren. */
    data object InstallRequirements : SuiteSettingsUiEvent
    /** Info-Dialog öffnen. */
    data object OpenInfo : SuiteSettingsUiEvent
    /** Info-Dialog schließen. */
    data object CloseInfo : SuiteSettingsUiEvent
    /** Lizenzhinweise öffnen. */
    data object OpenNotice : SuiteSettingsUiEvent
    /** Lizenzhinweise schließen. */
    data object CloseNotice : SuiteSettingsUiEvent
    /** Zustand neu lesen (Dateien, Bibliothek). */
    data object Refresh : SuiteSettingsUiEvent
}
