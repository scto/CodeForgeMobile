// Modul: :feature:plugins
package com.codeforge.feature.plugins

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.SettingsLayoutType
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
    private val installer: RequirementInstallCoordinator
) {
    private val attempted: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Beobachtet die aktiven Plugins in [scope] und stößt die Installation fehlender Programme an. */
    fun start(scope: CoroutineScope) {
        scope.launch { contributions.contributions.collect { autoInstall(it) } }
    }

    private suspend fun autoInstall(active: ActiveContributions) {
        val suites = suitePluginIds(active).filter { attempted.add(it) }
        if (suites.isEmpty()) return
        val names = pluginRepository.installedPlugins.first().associate { it.id to it.name }
        installer.installAll(suites.map { it to (names[it] ?: it) })
    }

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
