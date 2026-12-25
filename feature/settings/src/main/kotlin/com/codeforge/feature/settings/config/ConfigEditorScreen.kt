/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 *
 * Grafischer Editor für settings.json, lsp.json und workspace.json – wie die Einstellungsoberfläche von VS Code: Reiter
 * je Datei, Suche, Abschnitte (Editor, Werkzeuge, Plugins, Sprachserver), je Einstellung ein Bedienelement, geänderte
 * Werte markiert und einzeln zurücksetzbar. „Als JSON öffnen“ zeigt die Datei im Editor.
 */
package com.codeforge.feature.settings.config

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.codeforge.core.domain.config.ConfigGroupKind
import com.codeforge.core.domain.config.ConfigSchema
import com.codeforge.core.domain.config.ConfigSettingDef
import com.codeforge.core.domain.config.ConfigValueType
import com.codeforge.core.domain.config.IdeConfigFileKind
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfGroupDivider
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfRadioOption
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/** Einstieg mit ViewModel. */
@Composable
fun ConfigEditorRoute(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: ConfigEditorViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.effect.collect { e -> if (e is ConfigEditorUiEffect.Message) snackbar.showSnackbar(e.text) }
    }
    ConfigEditorScreen(state = state, onEvent = viewModel::onEvent, onBack = onBack, modifier = modifier, snackbar = snackbar)
}

/** Zustandsloser Bildschirm. */
@Composable
fun ConfigEditorScreen(
    state: ConfigEditorUiState,
    onEvent: (ConfigEditorUiEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var editing by remember { mutableStateOf<ConfigRow?>(null) }
    SettingsScaffold(
        title = stringRes(R.string.config_editor_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
        actions = {
            CfIconButton(Icons.Filled.Refresh, stringRes(R.string.config_editor_reload), { onEvent(ConfigEditorUiEvent.Reload) })
            CfIconButton(Icons.Filled.Code, stringRes(R.string.config_editor_open_json), { onEvent(ConfigEditorUiEvent.OpenJson) })
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            FileTabs(state, onEvent)
            Column(Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfSearchField(
                    query = state.query,
                    onQuery = { onEvent(ConfigEditorUiEvent.Query(it)) },
                    placeholder = stringRes(R.string.config_editor_search),
                    leadingIcon = Icons.Filled.Search,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
                    CfChip(
                        label = stringRes(R.string.config_editor_only_modified),
                        selected = state.onlyModified,
                        onClick = { onEvent(ConfigEditorUiEvent.OnlyModified(!state.onlyModified)) },
                    )
                    Text(
                        state.path,
                        style = MaterialTheme.typography.labelSmall,
                        color = CfColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
            }
            when {
                state.invalid -> CfEmptyState(
                    title = stringRes(R.string.config_editor_invalid_title),
                    message = stringRes(R.string.config_editor_invalid_message),
                    action = { com.codeforge.ui3.CfPrimaryButton(stringRes(R.string.config_editor_open_json), { onEvent(ConfigEditorUiEvent.OpenJson) }) },
                )
                state.sections.isEmpty() && !state.loading -> CfEmptyState(title = stringRes(R.string.config_editor_empty))
                else -> SectionList(state.sections, onEdit = { editing = it }, onEvent = onEvent)
            }
        }
    }
    editing?.let { row ->
        EditDialog(row, onDismiss = { editing = null }, onSave = { value ->
            onEvent(ConfigEditorUiEvent.SetValue(row.def, value))
            editing = null
        })
    }
}

@Composable
private fun FileTabs(state: ConfigEditorUiState, onEvent: (ConfigEditorUiEvent) -> Unit) {
    val files = buildList {
        add(IdeConfigFileKind.SETTINGS)
        add(IdeConfigFileKind.LSP)
        if (state.projectOpen) add(IdeConfigFileKind.WORKSPACE)
        if (state.folders.isNotEmpty()) add(IdeConfigFileKind.FOLDER)
    }
    val labels = mapOf(
        IdeConfigFileKind.SETTINGS to stringRes(R.string.config_editor_tab_settings),
        IdeConfigFileKind.LSP to stringRes(R.string.config_editor_tab_lsp),
        IdeConfigFileKind.WORKSPACE to (state.workspaceName ?: stringRes(R.string.config_editor_tab_workspace)),
        IdeConfigFileKind.FOLDER to stringRes(R.string.config_editor_tab_folder),
    )
    CfTabs(
        tabs = files.map { CfTab(labels.getValue(it)) },
        selected = files.indexOf(state.file).coerceAtLeast(0),
        onSelect = { onEvent(ConfigEditorUiEvent.SelectFile(files[it])) },
    )
    if (state.file == IdeConfigFileKind.FOLDER) FolderChips(state, onEvent)
}

// Ordner-Ebene: welcher Wurzelordner bearbeitet wird (seine `.codeforge/workspace.json` überschreibt den Workspace).
@Composable
private fun FolderChips(state: ConfigEditorUiState, onEvent: (ConfigEditorUiEvent) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        state.folders.forEach { f ->
            CfChip(label = f.label, selected = f.path == state.folder, onClick = { onEvent(ConfigEditorUiEvent.SelectFolder(f.path)) })
        }
    }
}

@Composable
private fun SectionList(sections: List<ConfigSection>, onEdit: (ConfigRow) -> Unit, onEvent: (ConfigEditorUiEvent) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(start = CfSpace.L, end = CfSpace.L, bottom = CfSpace.Xl),
        verticalArrangement = Arrangement.spacedBy(CfSpace.M),
    ) {
        items(sections, key = { "${it.group.kind}/${it.group.id}" }) { section ->
            Column(verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
                CfSectionHeader(groupTitle(section), count = section.modifiedCount.takeIf { it > 0 })
                CfCard(contentPadding = PaddingValues(0.dp)) {
                    section.rows.forEachIndexed { i, row ->
                        if (i > 0) CfGroupDivider()
                        SettingRow(row, onEdit = { onEdit(row) }, onEvent = onEvent)
                    }
                }
            }
        }
    }
}

@Composable
private fun groupTitle(section: ConfigSection): String = when (section.group.kind) {
    ConfigGroupKind.EDITOR -> stringRes(R.string.config_editor_group_editor)
    ConfigGroupKind.TOOLS -> stringRes(R.string.config_editor_group_tools)
    ConfigGroupKind.PLUGIN, ConfigGroupKind.SERVER -> section.group.title.ifBlank { section.group.id }
}

@Composable
private fun rowTitle(def: ConfigSettingDef): String = when (def.group.kind) {
    ConfigGroupKind.EDITOR, ConfigGroupKind.TOOLS -> knownTitle(def.localKey) ?: ConfigEditorRules.title(def)
    else -> ConfigEditorRules.title(def)
}

@Composable
private fun knownTitle(key: String): String? = when (key) {
    "fontSize" -> stringRes(R.string.config_key_font_size)
    "tabSize" -> stringRes(R.string.config_key_tab_size)
    "fontFamily" -> stringRes(R.string.config_key_font_family)
    "wordWrap" -> stringRes(R.string.config_key_word_wrap)
    "lineNumbers" -> stringRes(R.string.config_key_line_numbers)
    "minimap" -> stringRes(R.string.config_key_minimap)
    "stickyScroll" -> stringRes(R.string.config_key_sticky_scroll)
    "formatOnSave" -> stringRes(R.string.config_key_format_on_save)
    "paths" -> stringRes(R.string.config_key_tool_paths)
    "env" -> stringRes(R.string.config_key_tool_env)
    "path" -> stringRes(R.string.config_key_tool_path)
    else -> null
}

@Composable
private fun SettingRow(row: ConfigRow, onEdit: () -> Unit, onEvent: (ConfigEditorUiEvent) -> Unit) {
    val def = row.def
    val isBool = def.type == ConfigValueType.BOOLEAN
    val checked = ConfigSchema.bool(row.value, fallback = false)
    val toggle = { value: Boolean -> onEvent(ConfigEditorUiEvent.SetValue(def, JsonPrimitive(value))) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = if (isBool) Role.Switch else Role.Button) { if (isBool) toggle(!checked) else onEdit() }
            .padding(horizontal = CfSpace.L, vertical = CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        SettingTexts(row, showValue = !isBool, modifier = Modifier.weight(1f))
        if (row.modified) {
            CfIconButton(Icons.AutoMirrored.Filled.Undo, stringRes(R.string.config_editor_reset), { onEvent(ConfigEditorUiEvent.Reset(def)) })
        }
        if (isBool) Switch(checked = checked, onCheckedChange = toggle)
    }
}

@Composable
private fun SettingTexts(row: ConfigRow, showValue: Boolean, modifier: Modifier = Modifier) {
    val def = row.def
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
            Text(
                rowTitle(def),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (row.modified) CfBadge(stringRes(R.string.config_editor_modified), CfColors.brand)
        }
        if (def.description.isNotBlank()) {
            Text(def.description, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, maxLines = 3,
                overflow = TextOverflow.Ellipsis)
        }
        if (showValue) {
            Text(
                valueLabel(row),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = if (row.modified) CfColors.text else CfColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun valueLabel(row: ConfigRow): String {
    val shown = ConfigSchema.display(row.value)
    val option = row.def.options.firstOrNull { it.value == shown }?.label
    return option ?: shown.ifBlank { stringRes(R.string.config_editor_empty_value) }
}

@Composable
private fun EditDialog(row: ConfigRow, onDismiss: () -> Unit, onSave: (JsonElement) -> Unit) {
    if (row.def.type == ConfigValueType.CHOICE) ChoiceDialog(row, onDismiss, onSave) else TextDialog(row, onDismiss, onSave)
}

@Composable
private fun ChoiceDialog(row: ConfigRow, onDismiss: () -> Unit, onSave: (JsonElement) -> Unit) {
    var selected by remember(row) { mutableStateOf(ConfigSchema.display(row.value)) }
    CfDialog(
        title = rowTitle(row.def),
        confirmLabel = stringRes(R.string.common_speichern),
        onConfirm = { onSave(JsonPrimitive(selected)) },
        onDismiss = onDismiss,
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        Column {
            row.def.options.forEach { o ->
                CfRadioOption(title = o.label, description = o.value, selected = o.value == selected, onClick = { selected = o.value })
            }
        }
    }
}

@Composable
private fun TextDialog(row: ConfigRow, onDismiss: () -> Unit, onSave: (JsonElement) -> Unit) {
    val def = row.def
    val json = def.type == ConfigValueType.JSON
    var text by remember(row) { mutableStateOf(ConfigSchema.display(row.value)) }
    val valid = ConfigEditorRules.isValid(def, text)
    CfDialog(
        title = rowTitle(def),
        confirmLabel = stringRes(R.string.common_speichern),
        onConfirm = { ConfigEditorRules.parse(def, text)?.let(onSave) },
        onDismiss = onDismiss,
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            if (def.description.isNotBlank()) Text(def.description, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = !json,
                minLines = if (json) JSON_LINES else 1,
                isError = !valid,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                keyboardOptions = KeyboardOptions(keyboardType = keyboardFor(def.type)),
                supportingText = { Text(stringRes(if (valid) R.string.config_editor_hint else R.string.config_editor_invalid_value)) },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun keyboardFor(type: ConfigValueType): KeyboardType = if (type == ConfigValueType.NUMBER) KeyboardType.Number else KeyboardType.Text

private const val JSON_LINES = 4
