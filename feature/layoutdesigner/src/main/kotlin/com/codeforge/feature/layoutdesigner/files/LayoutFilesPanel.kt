/**
 * Modul: :feature:layoutdesigner
 * @author Thomas Schmid
 *
 * Drawer-Panel: listet die Layout-Dateien des Projekts und legt neue an. Öffnet den Designer
 * über [onOpenDesigner] (Navigation liegt in :app).
 */
package com.codeforge.feature.layoutdesigner.files

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.layoutdesigner.model.LayoutTemplate
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

/** Panel mit der Liste der Layout-Dateien des Projekts. */
@Composable
fun LayoutFilesPanel(
    rootPath: String,
    onOpenDesigner: (path: String) -> Unit,
    modifier: Modifier = Modifier,
    /** `null` blendet den Umwandeln-Knopf aus (X2C abgeschaltet). */
    onConvertLayoutsToCompose: (() -> Unit)? = null,
    viewModel: LayoutFilesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(rootPath) { viewModel.onEvent(LayoutFilesUiEvent.Initialize(rootPath)) }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LayoutFilesUiEffect.OpenDesigner -> onOpenDesigner(effect.path)
            }
        }
    }

    LayoutFilesContent(
        modifier = modifier,
        state = state,
        onEvent = viewModel::onEvent,
        onConvertLayoutsToCompose = onConvertLayoutsToCompose
    )
}

@Composable
private fun LayoutFilesContent(
    state: LayoutFilesUiState,
    onEvent: (LayoutFilesUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    onConvertLayoutsToCompose: (() -> Unit)? = null,
) {
    Column(modifier.fillMaxSize().background(CfColors.panel)) {
        CfPanelHeader(stringRes(R.string.layout_files_title)) {
            if (onConvertLayoutsToCompose != null) {
                CfIconButton(Icons.Filled.Transform, stringRes(R.string.x2c_menu_convert_layouts), onConvertLayoutsToCompose)
            }
            CfIconButton(Icons.Filled.Refresh, stringRes(R.string.common_aktualisieren), { onEvent(LayoutFilesUiEvent.Refresh) })
            CfIconButton(Icons.Filled.Add, stringRes(R.string.layout_new), { onEvent(LayoutFilesUiEvent.ShowCreate) })
        }
        if (state.isScanning) LinearProgressIndicator(Modifier.fillMaxWidth(), color = CfColors.brand, trackColor = CfColors.elevated)
        state.error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = CfColors.error, modifier = Modifier.padding(CfSpace.L))
        }
        if (!state.isScanning && state.files.isEmpty() && state.error == null) {
            CfEmptyState(
                title = stringRes(R.string.layout_files_empty),
                icon = Icons.Filled.GridView,
                action = { CfPrimaryButton(stringRes(R.string.layout_new), { onEvent(LayoutFilesUiEvent.ShowCreate) }) },
            )
        } else {
            if (state.files.isNotEmpty()) CfSectionHeader(stringRes(R.string.layout_files_title), count = state.files.size)
            LazyColumn(Modifier.fillMaxSize()) {
                items(state.files, key = { it.path }) { file ->
                    CfListRow(
                        title = file.path.substringAfterLast('/'),
                        subtitle = file.relativePath,
                        leading = { CfIconTile(Icons.Filled.GridView) },
                        onClick = { onEvent(LayoutFilesUiEvent.Open(file.path)) },
                    )
                }
            }
        }
    }

    if (state.showCreate) CreateLayoutDialog(state, onEvent)
}

@Composable
private fun CreateLayoutDialog(state: LayoutFilesUiState, onEvent: (LayoutFilesUiEvent) -> Unit) {
    CfDialog(
        title = stringRes(R.string.layout_new),
        confirmLabel = stringRes(R.string.layout_create),
        dismissLabel = stringRes(R.string.common_abbrechen),
        onConfirm = { onEvent(LayoutFilesUiEvent.ConfirmCreate) },
        onDismiss = { onEvent(LayoutFilesUiEvent.DismissCreate) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            OutlinedTextField(
                value = state.newName,
                onValueChange = { onEvent(LayoutFilesUiEvent.NameChanged(it)) },
                label = { Text(stringRes(R.string.layout_new_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                isError = state.createError != null,
                supportingText = state.createError?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
            )
            DialogLabel(stringRes(R.string.layout_new_module))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap), verticalArrangement = Arrangement.spacedBy(CfSpace.ChipGap)) {
                state.resDirs.forEach { dir ->
                    CfChip(dir.substringAfterLast('/').ifEmpty { dir }, dir == state.selectedResDir, { onEvent(LayoutFilesUiEvent.ResDirSelected(dir)) })
                }
            }
            DialogLabel(stringRes(R.string.layout_template))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(CfSpace.ChipGap), verticalArrangement = Arrangement.spacedBy(CfSpace.ChipGap)) {
                LayoutTemplate.entries.forEach { tpl ->
                    CfChip(tpl.displayName, tpl == state.selectedTemplate, { onEvent(LayoutFilesUiEvent.TemplateSelected(tpl)) })
                }
            }
        }
    }
}

@Composable
private fun DialogLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
}
