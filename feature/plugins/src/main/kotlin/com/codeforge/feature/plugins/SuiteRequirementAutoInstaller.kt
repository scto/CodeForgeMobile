// Modul: :feature:plugins
package com.codeforge.feature.plugins

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.PluginSettingsRepository
import com.codeforge.core.domain.extension.SettingsLayoutType
import com.codeforge.core.domain.extension.pendingInstallChoices
import com.codeforge.core.domain.repository.PluginRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sprach-Suiten (`hasSettings.type = languageSuite`) bringen ihren Sprachserver und Formatierer als Voraussetzungen mit.
 * Fehlen sie, installiert die App sie ohne Nachfrage nach – einmal je Plugin und App-Start, damit ein fehlgeschlagener
 * Download nicht in einer Schleife wiederholt wird (danach über „Installieren“ in der Plugin- bzw. Sprachserver-Liste).
 */
@Singleton
class SuiteRequirementAutoInstaller @Inject constructor(
    private val contributions: ContributionRepository,
    private val pluginRepository: PluginRepository,
    private val installer: RequirementInstallCoordinator,
    private val pluginSettings: PluginSettingsRepository,
) {
    private val attempted: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Beobachtet die aktiven Plugins in [scope] und stößt die Installation fehlender Programme an. */
    fun start(scope: CoroutineScope) {
        scope.launch { contributions.contributions.collect { autoInstall(it) } }
    }

    // Je Plugin und Satz aktiver Voraussetzungen einmal: Wechselt der Nutzer den Sprachserver (whenSetting), kommt
    // ein neuer Satz und damit eine neue Installation. Offene Auswahlen (askOnInstall) beantwortet zuerst der Dialog.
    private suspend fun autoInstall(active: ActiveContributions) {
        val suites = suitePluginIds(active)
            .filter { id -> pendingInstallChoices(settingItems(active, id), pluginSettings.observe(id).value).isEmpty() }
            .filter { id -> attempted.add(id + "|" + active.requires.filter { it.pluginId == id }.joinToString { it.item.name }) }
        if (suites.isEmpty()) return
        val names = pluginRepository.installedPlugins.first().associate { it.id to it.name }
        installer.installAll(suites.map { it to (names[it] ?: it) })
    }

    private fun settingItems(active: ActiveContributions, pluginId: String) =
        active.settings.firstOrNull { it.pluginId == pluginId }?.item?.items.orEmpty()

    /** IDs der aktiven Sprach-Suiten mit Voraussetzungen. */
    internal companion object {
        fun suitePluginIds(active: ActiveContributions): List<String> {
            val withRequires = active.requires.map { it.pluginId }.toSet()
            return active.settingsLayouts
                .filter { it.item.type == SettingsLayoutType.LANGUAGE_SUITE && it.pluginId in withRequires }
                .map { it.pluginId }
                .distinct()
        }
    }
}
