// Modul: :feature:settings
package com.codeforge.feature.settings.suite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codeforge.core.domain.extension.PluginSettingItem
import com.codeforge.core.domain.extension.TreeSitterLibraryStatus
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.LspInfoDialog
import com.codeforge.core.ui.SettingsDivider
import com.codeforge.core.ui.SettingsGroup
import com.codeforge.core.ui.SettingsHint
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.core.ui.SettingsSectionLabel
import com.codeforge.core.ui.SettingsSwitchRow
import com.codeforge.feature.plugins.PluginSettingItemView
import com.codeforge.feature.settings.lsp.FEATURE_ROWS
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton

/** Vollbild der Suite-Einstellungen (Einstellungen → Sprachen → Suite). */
@Composable
fun SuiteSettingsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SuiteSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScaffold(
        title = state.title.ifBlank { stringRes(R.string.suite_title) },
        onBack = onBack,
        modifier = modifier,
        actions = {
            CfIconButton(Icons.Filled.Refresh, stringRes(R.string.suite_refresh), { viewModel.onEvent(SuiteSettingsUiEvent.Refresh) })
        }
    ) { padding ->
        SuiteSettingsContent(state, viewModel::onEvent, Modifier.fillMaxSize(), PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp))
    }
    SuiteDialogs(state, viewModel::onEvent)
}

/**
 * Suite-Einstellungen als Bottom-Sheet (Editor → Sprachserver verwalten). [onOpenFullScreen] öffnet das Vollbild.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuiteSettingsSheet(
    pluginId: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenFullScreen: (() -> Unit)? = null,
    viewModel: SuiteSettingsViewModel = hiltViewModel(key = "suite-$pluginId")
) {
    LaunchedEffect(pluginId) { viewModel.load(pluginId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), modifier = modifier) {
        CfPanelHeader(title = state.title.ifBlank { stringRes(R.string.suite_title) }) {
            if (onOpenFullScreen != null) CfIconButton(Icons.Filled.OpenInFull, stringRes(R.string.suite_open_full), onOpenFullScreen)
        }
        SuiteSettingsContent(state, viewModel::onEvent, Modifier.fillMaxWidth().navigationBarsPadding(), PaddingValues(bottom = 16.dp))
    }
    SuiteDialogs(state, viewModel::onEvent)
}

/** Abschnitte der Suite: Sprachserver, Formatierer, Allgemein, Sprachdateien, Befehlspalette, Info. */
@Composable
fun SuiteSettingsContent(
    state: SuiteSettingsUiState,
    onEvent: (SuiteSettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues()
) {
    if (state.isLoading) return
    if (state.notFound) {
        CfEmptyState(title = stringRes(R.string.suite_not_found), modifier = modifier.padding(24.dp))
        return
    }
    LazyColumn(modifier = modifier, contentPadding = contentPadding) {
        requirementsItem(state, onEvent)
        state.lsp?.let { lspSection(it, state.values, onEvent) }
        state.formatter?.let { formatterSection(it, state.values, onEvent) }
        if (state.general.isNotEmpty()) settingsSection(R.string.suite_section_general, "general", state.general, state.values, onEvent)
        state.files?.let { filesSection(it) }
        if (state.commands.isNotEmpty()) commandsSection(state.commands)
        item(key = "buttons") { ButtonsRow(state, onEvent) }
    }
}

private fun LazyListScope.requirementsItem(state: SuiteSettingsUiState, onEvent: (SuiteSettingsUiEvent) -> Unit) {
    if (state.installLine == null && state.missing.isEmpty()) return
    item(key = "requirements") {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val line = state.installLine
            if (line != null) {
                val percent = state.installPercent
                if (percent != null) {
                    LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Text(line, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 1, overflow = TextOverflow.StartEllipsis)
            } else {
                Text(stringRes(R.string.suite_missing, state.missing.joinToString()), style = MaterialTheme.typography.bodySmall, color = CfColors.error)
                CfPrimaryButton(stringRes(R.string.suite_install), { onEvent(SuiteSettingsUiEvent.InstallRequirements) })
            }
        }
    }
}

private fun LazyListScope.lspSection(lsp: SuiteLspUi, values: Map<String, String>, onEvent: (SuiteSettingsUiEvent) -> Unit) {
    item(key = "lsp") {
        SettingsSectionLabel(stringRes(R.string.suite_section_lsp))
        SettingsGroup {
            SettingsSwitchRow(
                title = lsp.label,
                summary = lsp.languages.joinToString(", "),
                checked = lsp.enabled,
                onCheckedChange = { onEvent(SuiteSettingsUiEvent.SetServerEnabled(it)) },
                icon = Icons.Filled.Terminal
            )
            FEATURE_ROWS.filter { it.feature in lsp.features }.forEach { row ->
                SettingsDivider()
                SettingsSwitchRow(
                    title = stringRes(row.title),
                    summary = stringRes(row.summary),
                    checked = row.feature !in lsp.disabled,
                    onCheckedChange = { onEvent(SuiteSettingsUiEvent.SetFeature(row.feature, it)) },
                    icon = row.icon,
                    enabled = lsp.enabled
                )
            }
        }
        if (!lsp.enabled) SettingsHint(stringRes(R.string.lspfeat_server_off))
    }
    if (lsp.settings.isNotEmpty()) settingsItems("lsp-settings", lsp.settings, values, onEvent)
}

private fun LazyListScope.formatterSection(formatter: SuiteFormatterUi, values: Map<String, String>, onEvent: (SuiteSettingsUiEvent) -> Unit) {
    item(key = "formatter") {
        SettingsSectionLabel(stringRes(R.string.suite_section_formatter))
        SettingsGroup {
            InfoRow(formatter.label, stringRes(R.string.suite_formatter_files, formatter.extensions.joinToString(", ")), ok = true)
            SettingsDivider()
            InfoRow(stringRes(R.string.suite_formatter_command), formatter.command, ok = true)
        }
    }
    if (formatter.settings.isNotEmpty()) settingsItems("formatter-settings", formatter.settings, values, onEvent)
}

private fun LazyListScope.settingsSection(
    title: Int,
    key: String,
    items: List<PluginSettingItem>,
    values: Map<String, String>,
    onEvent: (SuiteSettingsUiEvent) -> Unit
) {
    item(key = "$key-label") { SettingsSectionLabel(stringRes(title)) }
    settingsItems(key, items, values, onEvent)
}

// Plugin-Einstellungen als Karte (gleiche Zeilen wie die Plugin-Einstellungsseite).
private fun LazyListScope.settingsItems(
    key: String,
    items: List<PluginSettingItem>,
    values: Map<String, String>,
    onEvent: (SuiteSettingsUiEvent) -> Unit
) {
    item(key = key) {
        SettingsGroup(modifier = Modifier.padding(top = 8.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                items.forEach { setting ->
                    PluginSettingItemView(setting, values[setting.key] ?: setting.default) { value ->
                        onEvent(SuiteSettingsUiEvent.SettingChanged(setting.key, value))
                    }
                }
            }
        }
    }
}

private fun LazyListScope.filesSection(files: SuiteFilesUi) {
    item(key = "files") {
        SettingsSectionLabel(stringRes(R.string.suite_section_files))
        SettingsGroup {
            LibraryRow(files)
            files.queries.forEach {
                SettingsDivider()
                FileRow(stringRes(R.string.suite_queries), it)
            }
            files.textMate.forEach {
                SettingsDivider()
                FileRow(stringRes(R.string.suite_textmate), it)
            }
            files.snippets.forEach {
                SettingsDivider()
                FileRow(stringRes(R.string.suite_snippets), it)
            }
        }
    }
}

private fun LazyListScope.commandsSection(commands: List<SuiteCommandUi>) {
    item(key = "commands") {
        SettingsSectionLabel(stringRes(R.string.suite_section_commands))
        SettingsGroup {
            commands.forEachIndexed { index, cmd ->
                if (index > 0) SettingsDivider()
                val conditions = listOfNotNull(
                    stringRes(R.string.suite_cmd_requires_file).takeIf { cmd.requiresActiveFile },
                    stringRes(R.string.suite_cmd_requires_selection).takeIf { cmd.requiresSelection }
                )
                val detail = listOfNotNull(
                    cmd.keywords.takeIf { it.isNotEmpty() }?.let { stringRes(R.string.suite_cmd_keywords, it.joinToString(", ")) },
                    conditions.takeIf { it.isNotEmpty() }?.joinToString(" · "),
                    cmd.target
                ).joinToString("\n")
                InfoRow(cmd.title, detail, ok = true)
            }
        }
        SettingsHint(stringRes(R.string.suite_cmd_hint))
    }
}

@Composable
private fun LibraryRow(files: SuiteFilesUi) {
    val status = files.library
    val (ok, text) = when (status) {
        is TreeSitterLibraryStatus.Loaded -> true to stringRes(R.string.suite_lib_loaded, status.abi, status.languageVersion)
        is TreeSitterLibraryStatus.NoLibraryForAbi -> false to stringRes(R.string.suite_lib_no_abi, status.deviceAbis.joinToString())
        is TreeSitterLibraryStatus.FileMissing -> false to stringRes(R.string.suite_lib_missing, status.path)
        is TreeSitterLibraryStatus.UnsupportedVersion -> false to stringRes(R.string.suite_lib_version, status.languageVersion)
        is TreeSitterLibraryStatus.Failed -> false to stringRes(R.string.suite_lib_failed, status.message)
        null -> false to stringRes(R.string.suite_lib_none)
    }
    val abis = files.libraryAbis.takeIf { it.isNotEmpty() }?.let { "\n" + stringRes(R.string.suite_lib_abis, it.joinToString()) }.orEmpty()
    InfoRow(stringRes(R.string.suite_library), text + abis, ok)
}

@Composable
private fun FileRow(kind: String, file: SuiteFileUi) {
    val detail = listOf(file.path, if (file.present) file.detail else stringRes(R.string.suite_file_missing))
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    InfoRow("$kind · ${file.label}", detail, file.present)
}

@Composable
private fun InfoRow(title: String, detail: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Error,
            contentDescription = null,
            tint = if (ok) CfColors.success else CfColors.error,
            modifier = Modifier.padding(end = 14.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun ButtonsRow(state: SuiteSettingsUiState, onEvent: (SuiteSettingsUiEvent) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
        if (state.version.isNotBlank()) {
            Text(stringRes(R.string.suite_version, state.version), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CfSecondaryButton(stringRes(R.string.suite_info), { onEvent(SuiteSettingsUiEvent.OpenInfo) })
            CfSecondaryButton(stringRes(R.string.suite_licenses), { onEvent(SuiteSettingsUiEvent.OpenNotice) })
        }
    }
}

@Composable
private fun SuiteDialogs(state: SuiteSettingsUiState, onEvent: (SuiteSettingsUiEvent) -> Unit) {
    state.infoModel?.let { LspInfoDialog(model = it, runtime = state.infoRuntime, onDismiss = { onEvent(SuiteSettingsUiEvent.CloseInfo) }) }
    state.notice?.let { text ->
        CfDialog(
            title = stringRes(R.string.suite_licenses),
            confirmLabel = stringRes(R.string.pw_ok),
            onConfirm = { onEvent(SuiteSettingsUiEvent.CloseNotice) },
            onDismiss = { onEvent(SuiteSettingsUiEvent.CloseNotice) }
        ) {
            Text(
                text.ifBlank { stringRes(R.string.suite_no_notice) },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())
            )
        }
    }
}
