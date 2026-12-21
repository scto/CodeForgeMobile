// Modul: :feature:plugins
package com.codeforge.feature.plugins

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.PluginSettingsRepository
import com.codeforge.core.domain.extension.SettingsLayoutType
import com.codeforge.core.domain.extension.pendingInstallChoices
import com.codeforge.core.domain.repository.PluginRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sprach-Suiten (`hasSettings.type = languageSuite`) bringen ihren Sprachserver und Formatierer als Voraussetzungen mit.
 * Fehlen sie, installiert die App sie ohne Nachfrage nach – einmal je Plugin und Satz von Voraussetzungen. Schlägt die
 * Installation fehl (Netz, Paketverwaltung beim Start noch nicht bereit), folgen bis zu [AUTO_RETRY_DELAYS] weitere
 * Versuche im Hintergrund; danach versucht [retryFailed] es frühestens nach [RETRY_AFTER_MILLIS] erneut, wenn die App
 * wieder in den Vordergrund kommt – nie in einer Schleife.
 */
@Singleton
class SuiteRequirementAutoInstaller @Inject constructor(
    private val contributions: ContributionRepository,
    private val pluginRepository: PluginRepository,
    private val installer: RequirementInstallCoordinator,
    private val pluginSettings: PluginSettingsRepository,
) {
    private val attempted: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val failedAt = ConcurrentHashMap<String, Long>()
    private val retries = ConcurrentHashMap<String, Int>()
    private var scope: CoroutineScope? = null

    /** Beobachtet die aktiven Plugins in [scope] und stößt die Installation fehlender Programme an. */
    fun start(scope: CoroutineScope) {
        this.scope = scope
        // Auch auf Einstellungen der Suiten reagieren: Bestätigt der Nutzer im Auswahldialog den vorgegebenen
        // Sprachserver, ändern sich die aktiven Beiträge nicht – ohne diesen Auslöser bliebe die Installation aus.
        // Ebenso, wenn die gespeicherten Einstellungen erst nach den Beiträgen geladen sind.
        scope.launch { triggers().collect { autoInstall(it) } }
        scope.launch {
            installer.outcomes.collect { outcome ->
                if (outcome.success) {
                    failedAt.remove(outcome.pluginId)
                    retries.remove(outcome.pluginId)
                } else {
                    failedAt[outcome.pluginId] = now()
                    scheduleRetry(outcome.pluginId)
                }
            }
        }
    }

    /**
     * App wieder im Vordergrund: Suiten, deren Installation vor mindestens [RETRY_AFTER_MILLIS] fehlschlug, erneut
     * versuchen. [nowMillis] ist in Tests ersetzbar.
     */
    fun retryFailed(nowMillis: Long = now()) {
        val due = retryDue(failedAt, nowMillis)
        if (due.isEmpty()) return
        due.forEach { id -> failedAt.remove(id); attempted.removeAll { it.startsWith("$id|") } }
        scope?.launch { autoInstall(contributions.contributions.value) }
    }

    // Nach einem Fehlschlag automatisch erneut versuchen (z. B. Paketverwaltung beim App-Start noch nicht bereit).
    private fun scheduleRetry(pluginId: String) {
        val attempt = retries.merge(pluginId, 1, Int::plus) ?: 1
        val wait = AUTO_RETRY_DELAYS.getOrNull(attempt - 1) ?: return
        scope?.launch {
            delay(wait)
            failedAt.remove(pluginId)
            attempted.removeAll { it.startsWith("$pluginId|") }
            autoInstall(contributions.contributions.value)
        }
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

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun triggers(): Flow<ActiveContributions> = contributions.contributions.flatMapLatest { active ->
        val ids = suitePluginIds(active)
        if (ids.isEmpty()) flowOf(active) else combine(ids.map { pluginSettings.observe(it) }) { active }
    }

    private fun settingItems(active: ActiveContributions, pluginId: String) =
        active.settings.firstOrNull { it.pluginId == pluginId }?.item?.items.orEmpty()

    /** IDs der aktiven Sprach-Suiten mit Voraussetzungen. */
    internal companion object {
        /** Frühester neuer Versuch nach einem Fehlschlag. */
        const val RETRY_AFTER_MILLIS = 2 * 60 * 1000L

        /** Wartezeiten der automatischen Wiederholungen nach einem Fehlschlag (danach nur noch [retryFailed]). */
        val AUTO_RETRY_DELAYS: List<Long> = listOf(20_000L, 60_000L, 5 * 60_000L)

        private fun now() = System.currentTimeMillis()

        /** Plugins, deren letzter Fehlschlag mindestens [RETRY_AFTER_MILLIS] zurückliegt. */
        fun retryDue(failedAt: Map<String, Long>, nowMillis: Long): List<String> =
            failedAt.filterValues { nowMillis - it >= RETRY_AFTER_MILLIS }.keys.toList()

        fun suitePluginIds(active: ActiveContributions): List<String> {
            val withRequires = active.requires.map { it.pluginId }.toSet()
            return active.settingsLayouts
                .filter { it.item.type == SettingsLayoutType.LANGUAGE_SUITE && it.pluginId in withRequires }
                .map { it.pluginId }
                .distinct()
        }
    }
}
