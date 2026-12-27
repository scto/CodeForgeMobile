// Modul: :feature:settings
package com.codeforge.feature.settings.update

import androidx.compose.foundation.layout.Arrangement
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codeforge.core.common.io.CatalogInterval
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsDivider
import com.codeforge.core.ui.SettingsGroup
import com.codeforge.core.ui.SettingsSwitchRow
import com.codeforge.core.ui.SettingsHint
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.core.ui.SettingsSectionLabel

/** Einstellungsseite „Updates und Kataloge“: Intervalle für Store, SDK-Manager, Pakete und App-Updates. */
@Composable
fun UpdatesSettingsRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: UpdatesSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.messageShown()
        }
    }
    SettingsScaffold(
        title = stringRes(R.string.updates_settings_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SettingsSectionLabel(stringRes(R.string.updates_section_catalogs))
            SettingsGroup {
                IntervalRow(R.string.updates_store, UpdateTarget.STORE, state, viewModel::setInterval)
                SettingsDivider()
                IntervalRow(R.string.updates_sdk, UpdateTarget.SDK, state, viewModel::setInterval)
                SettingsDivider()
                IntervalRow(R.string.updates_packages, UpdateTarget.PACKAGES, state, viewModel::setInterval)
            }
            OutlinedButton(
                onClick = viewModel::refreshCatalogs,
                enabled = !state.busy,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Text(stringRes(R.string.updates_refresh_now)) }
            SettingsSectionLabel(stringRes(R.string.updates_section_app))
            SettingsGroup {
                IntervalRow(R.string.updates_app, UpdateTarget.APP, state, viewModel::setInterval)
                SettingsDivider()
                SettingsSwitchRow(
                    title = stringRes(R.string.updates_prereleases),
                    summary = stringRes(R.string.updates_prereleases_summary),
                    checked = state.includePrereleases,
                    onCheckedChange = viewModel::setIncludePrereleases,
                    enabled = !state.busy,
                )
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = viewModel::checkApp, enabled = !state.busy) { Text(stringRes(R.string.updates_check_now)) }
                if (state.skippedVersion > 0) {
                    TextButton(onClick = viewModel::resetSkipped) { Text(stringRes(R.string.updates_reset_skipped, state.skippedVersion)) }
                }
            }
            SettingsHint(stringRes(R.string.updates_hint_v2))
        }
    }
}

@Composable
private fun IntervalRow(
    title: Int,
    target: UpdateTarget,
    state: UpdatesSettingsState,
    onChange: (UpdateTarget, CatalogInterval) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val current = state.intervals[target] ?: CatalogInterval.DAILY
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringRes(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringRes(R.string.updates_last_check, state.lastChecked[target] ?: stringRes(R.string.updates_never)),
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary,
            )
        }
        TextButton(onClick = { open = true }) { Text(stringRes(intervalLabel(current))) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            CatalogInterval.entries.forEach { i ->
                DropdownMenuItem(text = { Text(stringRes(intervalLabel(i))) }, onClick = {
                    open = false
                    onChange(target, i)
                })
            }
        }
    }
}

private fun intervalLabel(i: CatalogInterval): Int = when (i) {
    CatalogInterval.ON_START -> R.string.updates_interval_start
    CatalogInterval.DAILY -> R.string.updates_interval_daily
    CatalogInterval.WEEKLY -> R.string.updates_interval_weekly
    CatalogInterval.MANUAL -> R.string.updates_interval_manual
}
