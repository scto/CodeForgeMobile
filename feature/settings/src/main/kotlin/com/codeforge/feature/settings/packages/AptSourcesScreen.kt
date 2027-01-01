/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings.packages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.domain.model.AptSource
import com.codeforge.core.domain.model.AptSourceError
import com.codeforge.core.domain.model.AptSources
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow
import kotlinx.coroutines.flow.collectLatest

/** Route „Paketquellen“: APT-Repos (Main, Extras, Extras2, eigene) verwalten. */
@Composable
fun AptSourcesRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    viewModel: AptSourcesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            if (effect is AptSourcesEffect.ShowSnackbar) snackbar.showSnackbar(effect.message)
        }
    }
    AptSourcesScreen(state = state, snackbarHostState = snackbar, onBack = onBack, onEvent = viewModel::onEvent, modifier = modifier)
}

/** Zustandslose Oberfläche der Seite „Paketquellen“. */
@Composable
fun AptSourcesScreen(
    state: AptSourcesState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onEvent: (AptSourcesEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    state.draft?.let { draft -> AptSourceDialog(draft = draft, onEvent = onEvent) }
    state.pendingDelete?.let { target ->
        CfDialog(
            title = stringRes(R.string.aptsrc_delete_title),
            confirmLabel = stringRes(R.string.aptsrc_delete),
            onConfirm = { onEvent(AptSourcesEvent.DeleteConfirmed) },
            onDismiss = { onEvent(AptSourcesEvent.DeleteDismissed) },
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) {
            Text(stringRes(R.string.aptsrc_delete_confirm, target.name), color = CfColors.textSecondary)
        }
    }

    SettingsScaffold(
        title = stringRes(R.string.aptsrc_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            if (state.editable) {
                CfIconButton(Icons.Filled.Add, stringRes(R.string.aptsrc_add), { onEvent(AptSourcesEvent.Add()) })
                CfIconButton(
                    Icons.Filled.Refresh, stringRes(R.string.pkgmgr_refresh_index), { onEvent(AptSourcesEvent.RefreshIndex) },
                    enabled = state.refreshing == null,
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            state.refreshing?.let { p -> LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth()) }
            when {
                state.isLoading && state.sources.isEmpty() ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                !state.editable -> CfEmptyState(
                    title = stringRes(R.string.aptsrc_termux_only_title),
                    message = stringRes(R.string.aptsrc_termux_only),
                    icon = Icons.Filled.Dns,
                )
                else -> SourceList(state = state, onEvent = onEvent)
            }
        }
    }
}

@Composable
private fun SourceList(state: AptSourcesState, onEvent: (AptSourcesEvent) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(bottom = CfSpace.Xxl), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        if (state.dirty) {
            item(key = "dirty") {
                CfCard(modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S)) {
                    Text(stringRes(R.string.aptsrc_dirty), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(CfSpace.S))
                    CfPrimaryButton(
                        text = stringRes(R.string.pkgmgr_refresh_index),
                        onClick = { onEvent(AptSourcesEvent.RefreshIndex) },
                        enabled = state.refreshing == null,
                    )
                }
            }
        }
        item(key = "h-sources") { CfSectionHeader(stringRes(R.string.aptsrc_section_sources), count = state.sources.size) }
        items(state.sources, key = { it.id }) { source -> SourceRow(source = source, onEvent = onEvent) }
        if (state.availablePresets.isNotEmpty()) {
            item(key = "h-presets") { CfSectionHeader(stringRes(R.string.aptsrc_section_presets)) }
            items(state.availablePresets, key = { "p-" + it.id }) { preset -> PresetRow(preset = preset, onEvent = onEvent) }
        }
        item(key = "hint") {
            Text(
                stringRes(R.string.aptsrc_hint),
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.M),
            )
        }
    }
}

@Composable
private fun SourceRow(source: AptSource, onEvent: (AptSourcesEvent) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    CfListRow(
        title = source.name,
        subtitle = AptSources.debLine(source),
        onClick = { onEvent(AptSourcesEvent.Edit(source.id)) },
        leading = { Icon(Icons.Filled.Dns, contentDescription = null, tint = if (source.enabled) CfColors.brand else CfColors.textSecondary) },
    ) {
        if (source.isMain) CfBadge(stringRes(R.string.aptsrc_main_badge), CfColors.blueprint)
        Switch(checked = source.enabled, onCheckedChange = { onEvent(AptSourcesEvent.Toggle(source.id, it)) })
        Box {
            CfIconButton(Icons.Filled.MoreVert, stringRes(R.string.aptsrc_more), { menu = true })
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringRes(R.string.aptsrc_edit)) }, onClick = {
                    menu = false
                    onEvent(AptSourcesEvent.Edit(source.id))
                })
                if (!source.isMain) {
                    DropdownMenuItem(text = { Text(stringRes(R.string.aptsrc_delete), color = CfColors.error) }, onClick = {
                        menu = false
                        onEvent(AptSourcesEvent.DeleteRequested(source.id))
                    })
                }
            }
        }
    }
}

@Composable
private fun PresetRow(preset: AptSource, onEvent: (AptSourcesEvent) -> Unit) {
    CfListRow(
        title = preset.name,
        subtitle = stringRes(if (preset.id.endsWith("2")) R.string.aptsrc_preset_extras2 else R.string.aptsrc_preset_extras),
        leading = { Icon(Icons.Filled.Dns, contentDescription = null, tint = CfColors.textSecondary) },
    ) {
        CfSecondaryButton(text = stringRes(R.string.aptsrc_add_short), onClick = { onEvent(AptSourcesEvent.AddPreset(preset)) })
    }
}

@Composable
private fun AptSourceDialog(draft: AptSourceDraft, onEvent: (AptSourcesEvent) -> Unit) {
    fun change(d: AptSourceDraft) = onEvent(AptSourcesEvent.DraftChanged(d))
    var advanced by rememberSaveable { mutableStateOf(draft.options.isNotBlank()) }
    CfDialog(
        title = stringRes(if (draft.originalId == null) R.string.aptsrc_add else R.string.aptsrc_edit),
        confirmLabel = stringRes(R.string.common_speichern),
        onConfirm = { onEvent(AptSourcesEvent.SaveDraft) },
        onDismiss = { onEvent(AptSourcesEvent.CancelDraft) },
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            draft.error?.let { Text(errorText(it), color = CfColors.error, style = MaterialTheme.typography.labelMedium) }
            CfField(label = stringRes(R.string.aptsrc_name)) {
                OutlinedTextField(draft.name, { change(draft.copy(name = it)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            CfField(label = stringRes(R.string.aptsrc_url), supporting = stringRes(R.string.aptsrc_url_hint)) {
                OutlinedTextField(draft.url, { change(draft.copy(url = it)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            CfField(label = stringRes(R.string.aptsrc_kind)) {
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    CfChip(stringRes(R.string.aptsrc_kind_flat), draft.flat, { change(draft.copy(flat = true)) })
                    CfChip(stringRes(R.string.aptsrc_kind_classic), !draft.flat, { change(draft.copy(flat = false)) })
                }
            }
            if (!draft.flat) {
                CfField(label = stringRes(R.string.aptsrc_suite)) {
                    OutlinedTextField(draft.suite, { change(draft.copy(suite = it)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                CfField(label = stringRes(R.string.aptsrc_components), supporting = stringRes(R.string.aptsrc_components_hint)) {
                    OutlinedTextField(
                        draft.components, { change(draft.copy(components = it)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (advanced) {
                CfField(label = stringRes(R.string.aptsrc_options), supporting = stringRes(R.string.aptsrc_options_hint)) {
                    OutlinedTextField(draft.options, { change(draft.copy(options = it)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            } else {
                CfChip(stringRes(R.string.aptsrc_options_show), false, { advanced = true }, Modifier.padding(horizontal = CfSpace.L))
            }
            CfSwitchRow(title = stringRes(R.string.aptsrc_enabled), checked = draft.enabled, onCheckedChange = { change(draft.copy(enabled = it)) })
            Text(
                AptSources.debLine(draft.toSource(emptySet())),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
            )
        }
    }
}

@Composable
private fun errorText(error: AptSourceError): String = stringRes(
    when (error) {
        AptSourceError.NAME_EMPTY -> R.string.aptsrc_err_name
        AptSourceError.URL_INVALID -> R.string.aptsrc_err_url
        AptSourceError.SUITE_EMPTY -> R.string.aptsrc_err_suite
        AptSourceError.COMPONENTS_REQUIRED -> R.string.aptsrc_err_components
        AptSourceError.OPTIONS_INVALID -> R.string.aptsrc_err_options
        AptSourceError.ID_TAKEN -> R.string.aptsrc_err_taken
    },
)
