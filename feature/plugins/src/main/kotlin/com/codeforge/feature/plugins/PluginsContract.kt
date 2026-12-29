/**
 * Modul: :feature:plugins
 * @author Thomas Schmid
 */
package com.codeforge.feature.plugins

import com.codeforge.core.domain.model.PluginDetails
import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.extension.PluginIssue
import com.codeforge.core.domain.extension.PluginLogLine
import com.codeforge.core.domain.extension.PluginSettingItem
import com.codeforge.core.domain.extension.RequirementContribution
import com.codeforge.core.domain.model.InstalledPlugin
import com.codeforge.core.ui.LspInfoModel
import com.codeforge.core.ui.LspRuntimeInfo

/** Zustand der Plugin-Verwaltung. */
@Immutable
data class PluginsUiState(
    val plugins: List<InstalledPlugin> = emptyList(),
    val loadedPluginIds: Set<String> = emptySet(),
    /** Inkompatibilitäten je Plugin-ID (zu alte App, fehlende/deaktivierte Abhängigkeit); solche Plugins werden nicht geladen. */
    val issues: Map<String, List<PluginIssue>> = emptyMap(),
    val installProgressPercent: Int? = null,
    val isLoading: Boolean = true,
    /** Noch nicht installierte Programme je aktiviertem Plugin (`contributes.requires`). */
    val missingRequirements: Map<String, List<RequirementContribution>> = emptyMap(),
    val requirementDialog: RequirementDialog? = null,
    /** Offener Info-Dialog eines Language-Server-Plugins (Zustand/Laufzeit/Allgemein). */
    val infoDialog: PluginInfoDialog? = null,
    /** Offenes Protokoll eines Plugins. */
    val logDialog: PluginLogDialog? = null,
    /** Plugins mit Einstellungsseite (`contributes.settings`). */
    val pluginsWithSettings: Set<String> = emptySet(),
    /** Offene Einstellungsseite. */
    val settingsSheet: PluginSettingsSheet? = null,
    /** Plugins mit leeren Pflicht-Einstellungen. */
    val needsSettings: Set<String> = emptySet(),
    /** Angaben je Plugin-ID für Icon und Info-Block (Repository, Webseite, Lizenz, Build-Datum). */
    val details: Map<String, PluginDetails> = emptyMap(),
    /** Offene Info-Seite eines Plugins. */
    val detailsSheet: PluginDetailsSheet? = null,
    /** Für das offene Projekt empfohlene Plugin-IDs; `null` = kein Projekt offen. */
    val projectRecommended: Set<String>? = null,
    /** Ergebnis des Sicherheits-Scans vor einer Installation aus dem Speicher; `null` = kein offener Dialog. */
    val securityScan: SecurityScanDialog? = null,
) {
    /**
     * Plugins, die nicht in Ordnung sind (roter Marker): fehlende Programme, Inkompatibilität, fehlende Pflicht-
     * Einstellungen, fehlende Bundle-Mitglieder oder ein aktiviertes Code-Plugin, das nicht geladen ist.
     */
    val problemIds: Set<String>
        get() {
            val installed = plugins.mapTo(HashSet()) { it.id }
            return plugins.filter { p ->
                p.isEnabled && (
                    missingRequirements[p.id].orEmpty().isNotEmpty() ||
                        issues[p.id].orEmpty().isNotEmpty() ||
                        p.id in needsSettings ||
                        p.packMembers.any { it !in installed } ||
                        (!p.isDeclarativeOnly && p.id !in loadedPluginIds && !isLoading)
                    )
            }.mapTo(HashSet()) { it.id }
        }
}

/** Einstellungsseite eines Plugins; [values] = wirksame Werte (Nutzer oder Vorgabe). */
@Immutable
data class PluginSettingsSheet(
    val pluginId: String,
    val title: String,
    val items: List<PluginSettingItem>,
    val values: Map<String, String>,
    /** Langbeschreibung aus der README des Pakets; `null`, wenn keine vorliegt. */
    val readme: String? = null,
)

/** Info-Seite eines Plugins: Kopf mit Info-Block, dann Beschreibung, Änderungsprotokoll und Lizenz. */
@Immutable
data class PluginDetailsSheet(
    val plugin: InstalledPlugin,
    val details: PluginDetails,
    /** Langbeschreibung (README); sonst gilt die Kurzbeschreibung aus dem Manifest. */
    val readme: String? = null,
    /** Änderungsprotokoll (CHANGELOG); `null` = keines im Paket. */
    val changelog: String? = null,
    /** Lizenztext (LICENSE); `null` = nur die Kennung aus [PluginDetails.license]. */
    val licenseText: String? = null,
)

/** Protokoll-Dialog eines Plugins (letzte Zeilen, älteste zuerst). */
@Immutable
data class PluginLogDialog(val pluginId: String, val title: String, val lines: List<PluginLogLine> = emptyList())

/** Info-Dialog zu einem Plugin. */
@Immutable
data class PluginInfoDialog(val pluginId: String, val model: LspInfoModel, val runtime: LspRuntimeInfo? = null)

/** Dialog zum Installieren fehlender Programme: erst Bestätigung, dann Live-Ausgabe. */
sealed interface RequirementDialog {
    /** ID des Plugins. */
    val pluginId: String

    /** Voraussetzungen bestätigen. */
    data class Confirm(override val pluginId: String, val missing: List<RequirementContribution>) : RequirementDialog
    /** Voraussetzungen werden installiert. */
    data class Running(
        override val pluginId: String,
        val lines: List<String> = emptyList(),
        val done: Boolean = false,
        val exitCode: Int? = null
    ) : RequirementDialog
}

/** Aktionen der Plugin-Verwaltung. */
sealed interface PluginsUiEvent {
    /** Plugin ein-/ausschalten. */
    data class ToggleEnabled(val pluginId: String, val enabled: Boolean) : PluginsUiEvent
    /** Plugin deinstallieren. */
    data class Uninstall(val pluginId: String) : PluginsUiEvent
    /** Plugin aus Archiv installieren. */
    data class InstallFromFile(val archivePath: String) : PluginsUiEvent

    /** Sicherheits-Scan gesehen: trotzdem installieren. */
    data object SecurityScanConfirmed : PluginsUiEvent

    /** Sicherheits-Scan gesehen: nicht installieren. */
    data object SecurityScanDismissed : PluginsUiEvent
    /** Voraussetzungen anzeigen. */
    data class RequirementsClicked(val pluginId: String) : PluginsUiEvent
    /** Voraussetzungen bestätigt. */
    data object RequirementsConfirmed : PluginsUiEvent
    /** Voraussetzungen abgelehnt. */
    data object RequirementsDismissed : PluginsUiEvent
    /** Info anzeigen. */
    data class InfoClicked(val pluginId: String) : PluginsUiEvent
    /** Info schließen. */
    data object InfoDismissed : PluginsUiEvent
    /** Protokoll eines Plugins öffnen. */
    data class LogClicked(val pluginId: String) : PluginsUiEvent
    /** Protokoll schließen. */
    data object LogDismissed : PluginsUiEvent
    /** Protokoll des offenen Plugins leeren. */
    data object LogCleared : PluginsUiEvent
    /** Einstellungsseite öffnen. */
    data class SettingsClicked(val pluginId: String) : PluginsUiEvent
    /** Einstellungsseite schließen. */
    data object SettingsDismissed : PluginsUiEvent
    /** Wert geändert; `null` = Vorgabe wiederherstellen. */
    data class SettingChanged(val key: String, val value: String?) : PluginsUiEvent

    /** Info-Seite eines Plugins öffnen bzw. schließen. */
    sealed interface Details : PluginsUiEvent {
        /** Info-Seite von [pluginId] öffnen. */
        data class Open(val pluginId: String) : Details

        /** Info-Seite schließen. */
        data object Dismiss : Details

        /** Plugin für das offene Projekt empfehlen bzw. die Empfehlung zurücknehmen (`.codeforge/extensions.json`). */
        data class ToggleRecommended(val pluginId: String) : Details
    }
}

/** Einmalige Effekte. */
sealed interface PluginsUiEffect {
    /** Meldung anzeigen. */
    data class ShowSnackbar(val message: String) : PluginsUiEffect
}

/** Sicherheits-Scan eines Archivs ([archivePath]) vor der Installation mit seinen Funden ([report]). */
@androidx.compose.runtime.Immutable
data class SecurityScanDialog(val archivePath: String, val name: String, val report: com.codeforge.core.domain.extension.security.ScanReport)
