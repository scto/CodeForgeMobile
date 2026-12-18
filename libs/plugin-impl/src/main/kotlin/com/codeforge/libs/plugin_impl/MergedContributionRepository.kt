/**
 * Modul: :libs:plugin-impl
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_impl

import com.codeforge.core.domain.extension.ActiveContributions
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.PluginSettingsRepository
import com.codeforge.core.domain.extension.UserTools
import com.codeforge.core.domain.extension.UserToolsRepository
import com.codeforge.core.domain.extension.applySettingConditions
import com.codeforge.core.domain.extension.conditionValues
import com.codeforge.core.domain.extension.conditionalPluginIds
import com.codeforge.core.domain.extension.effectiveValues
import com.codeforge.core.domain.extension.withUserTools
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/** Gesamtsicht aus Plugin-Beiträgen und Nutzer-Werkzeugen (externe Sprachserver, Formatierer). */
@Singleton
class MergedContributionRepository @Inject constructor(
    plugins: PluginRepositoryImpl,
    user: UserToolsRepository,
    private val pluginSettings: PluginSettingsRepository,
) : ContributionRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Gespeicherte Einstellungen der Plugins mit `whenSetting`-Beiträgen (API 6): ändern sie sich, ändert sich die Sicht.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val conditionSettings: Flow<Map<String, Map<String, String>>> = plugins.contributions
        .map { c -> c.conditionalPluginIds() }
        .distinctUntilChanged()
        .flatMapLatest { ids ->
            if (ids.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(ids.map { id -> pluginSettings.observe(id).map { id to it } }) { pairs -> pairs.toMap() }
            }
        }

    override val contributions: StateFlow<ActiveContributions> =
        combine(plugins.contributions, user.tools, conditionSettings) { c, u, stored -> merge(c, u, stored) }
            .stateIn(scope, SharingStarted.Eagerly, merge(plugins.contributions.value, user.tools.value, emptyMap()))

    override val allContributions: StateFlow<ActiveContributions> =
        combine(plugins.contributions, user.tools) { c, u -> c.withUserTools(u) }
            .stateIn(scope, SharingStarted.Eagerly, plugins.contributions.value.withUserTools(user.tools.value))

    private fun merge(c: ActiveContributions, u: UserTools, stored: Map<String, Map<String, String>>): ActiveContributions =
        c.applySettingConditions { id ->
            val items = c.settings.firstOrNull { it.pluginId == id }?.item?.items.orEmpty()
            conditionValues(items, stored[id] ?: pluginSettings.observe(id).value)
        }.withUserTools(u)

    override fun settingValues(pluginId: String): Map<String, String> =
        contributions.value.settings
            .firstOrNull { it.pluginId == pluginId }
            ?.item
            ?.items
            ?.effectiveValues(pluginSettings.observe(pluginId).value)
            .orEmpty()
}
