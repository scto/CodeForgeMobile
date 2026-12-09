// Modul: :feature:plugins
package com.codeforge.feature.plugins

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.extension.ContributionRepository
import com.codeforge.core.domain.extension.PluginSettingItem
import com.codeforge.core.domain.extension.PluginSettingsRepository
import com.codeforge.core.domain.extension.pendingInstallChoices
import com.codeforge.core.domain.repository.PluginRepository
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfRadioOption
import com.codeforge.ui3.CfSpace
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Offene Auswahl eines Plugins nach der Installation (z. B. welcher Sprachserver der Kotlin-Suite). */
@Immutable
data class SuiteChoice(val pluginId: String, val pluginName: String, val items: List<PluginSettingItem>)

/** Offene Auswahlen aller Plugins (`askOnInstall`) und deren Beantwortung. */
@HiltViewModel
class SuiteChoiceViewModel @Inject constructor(
    contributions: ContributionRepository,
    plugins: PluginRepository,
    private val pluginSettings: PluginSettingsRepository,
) : ViewModel() {

    /** Erste offene Auswahl (je Plugin ein Dialog). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pending: StateFlow<SuiteChoice?> = contributions.contributions
        .map { c -> c.settings.filter { s -> s.item.items.any { it.askOnInstall } }.map { it.pluginId to it.item.items } }
        .flatMapLatest { list ->
            if (list.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(list.map { (id, items) -> pluginSettings.observe(id).map { stored -> id to pendingInstallChoices(items, stored) } }) {
                    it.filter { (_, open) -> open.isNotEmpty() }
                }
            }
        }
        .combine(plugins.installedPlugins) { open, installed ->
            open.firstOrNull()?.let { (id, items) -> SuiteChoice(id, installed.firstOrNull { it.id == id }?.name ?: id, items) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_MS), null)

    /** Speichert die Auswahl; danach installiert der [SuiteRequirementAutoInstaller] die passenden Programme. */
    fun choose(pluginId: String, values: Map<String, String>) {
        viewModelScope.launch { values.forEach { (key, value) -> pluginSettings.set(pluginId, key, value) } }
    }

    private companion object {
        const val STOP_MS = 5_000L
    }
}

/**
 * Fragt nach der Installation einer Suite mit Auswahl (z. B. Kotlin: kmp-lsp oder Kotlin Language Server) einmal nach;
 * „Später“ übernimmt die Vorgaben. Liegt im Wurzel-Layout der App, damit der Dialog überall erscheint.
 */
@Composable
fun SuiteChoiceDialogHost(viewModel: SuiteChoiceViewModel = hiltViewModel()) {
    val choice by viewModel.pending.collectAsState()
    val current = choice ?: return
    val picked = remember(current.pluginId) { mutableStateMapOf<String, String>().apply { current.items.forEach { put(it.key, it.default) } } }
    CfDialog(
        title = stringRes(R.string.suite_choice_title, current.pluginName),
        confirmLabel = stringRes(R.string.suite_choice_install),
        onConfirm = { viewModel.choose(current.pluginId, picked.toMap()) },
        onDismiss = { viewModel.choose(current.pluginId, current.items.associate { it.key to it.default }) },
        dismissLabel = stringRes(R.string.suite_choice_default),
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            current.items.forEach { item ->
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = CfColors.text)
                if (item.description.isNotEmpty()) {
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                }
                item.options.forEach { option ->
                    CfRadioOption(
                        title = option.label,
                        description = "",
                        selected = picked[item.key] == option.value,
                        onClick = { picked[item.key] = option.value },
                        badge = if (option.value == item.default) stringRes(R.string.virustotal_recommended) else null,
                    )
                }
            }
        }
    }
}
