/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.repository

import com.codeforge.core.domain.model.PluginDetails
import com.codeforge.core.domain.model.PluginDocument
import com.codeforge.core.domain.model.InstalledPlugin
import com.codeforge.core.domain.model.PluginInstallEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Verwaltet installierte Plugins (Metadaten + Enabled-Status). Implementiert in
 * :libs:plugin-api, konsumiert von :feature:plugins.
 */
interface PluginRepository {
    /** Installierte Plugins. */
    val installedPlugins: Flow<List<InstalledPlugin>>

    /** `versionName` der App, gegen die `minHostVersion` geprüft wird; leer = unbekannt (keine Prüfung). */
    val hostVersion: String get() = ""

    /** Zur Laufzeit tatsächlich geladene Plugin-IDs (nicht persistiert, geräteweit pro Prozess). */
    val loadedPluginIds: StateFlow<Set<String>>

    /**
     * Installiert ein Plugin-ZIP. Mit [declarativeOnly] = true (Store) werden Archive mit ausführbarem Code
     * (entryPointClass, .dex/.jar/.so …) abgelehnt; [allowTools] erlaubt zusätzlich `contributes.tools` mit Skripten (Store-Kategorie „tool“); Code-Plugins nur per manuellem Sideload (false).
     */
    fun installFromFile(archivePath: String, declarativeOnly: Boolean = false, allowTools: Boolean = false): Flow<PluginInstallEvent>

    /** true: Plugin laden + als aktiviert speichern. false: Plugin entladen + als deaktiviert speichern. */
    suspend fun setEnabled(pluginId: String, enabled: Boolean): Result<Unit>
    /**
     * Deinstalliert ein Plugin (ruft `onUninstall` und entfernt Dateien).
     *
     * @param pluginId Plugin-ID.
     */
    suspend fun uninstall(pluginId: String): Result<Unit>

    /**
     * Langbeschreibung eines installierten Plugins aus dem Paket: `README.<Sprache>.md`, sonst `README.md`.
     *
     * Liefert `null`, wenn das Paket keine README mitbringt.
     */
    suspend fun readme(pluginId: String): String? = null

    /** Angaben für Info-Block und Info-Seite (Repository, Webseite, Lizenz, Build-Datum, Icon); `null`, wenn nicht installiert. */
    suspend fun details(pluginId: String): PluginDetails? = null

    /** Text eines Paketdokuments ([PluginDocument]); `null`, wenn das Paket keines mitbringt. */
    suspend fun document(pluginId: String, kind: PluginDocument): String? = null
}
