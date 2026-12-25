// Modul: :feature:welcome
package com.codeforge.feature.welcome

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.RecentProject
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfSpace

/** Dialoge „Neuer Workspace“ und „Workspace öffnen“. */
@Composable
internal fun WorkspaceDialogs(uiState: WelcomeUiState, onEvent: (WelcomeUiEvent) -> Unit) {
    val folders = remember(uiState.recentProjects) { uiState.recentProjects.filterNot(WelcomeWorkspaces::isWorkspace) }
    val workspaces = remember(uiState.recentProjects) { uiState.recentProjects.filter(WelcomeWorkspaces::isWorkspace) }
    when (uiState.workspaceDialog) {
        WorkspaceDialogMode.CREATE -> CreateWorkspaceDialog(folders, uiState.workspaceDirectory, onEvent)
        WorkspaceDialogMode.OPEN -> OpenWorkspaceDialog(workspaces, onEvent)
        null -> Unit
    }
}

@Composable
private fun CreateWorkspaceDialog(folders: List<RecentProject>, directory: String, onEvent: (WelcomeUiEvent) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var extra by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable { mutableStateOf(listOf<String>()) }
    val all = chosen + listOfNotNull(extra.trim().takeIf { it.isNotEmpty() })
    CfDialog(
        title = stringRes(R.string.welcome_ws_new_title),
        confirmLabel = stringRes(R.string.welcome_ws_create),
        onConfirm = { if (name.isNotBlank() && all.isNotEmpty()) onEvent(WelcomeUiEvent.CreateWorkspaceConfirmed(name, all)) },
        onDismiss = { onEvent(WelcomeUiEvent.WorkspaceDialogDismissed) },
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        Column(Modifier.heightIn(max = DIALOG_MAX_HEIGHT.dp).verticalScroll(rememberScrollState())) {
            CfField(label = stringRes(R.string.welcome_ws_name), supporting = stringRes(R.string.welcome_ws_location, directory)) {
                OutlinedTextField(name, { name = it }, singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
            }
            Text(
                stringRes(R.string.welcome_ws_folders_hint),
                style = MaterialTheme.typography.labelMedium,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
            )
            folders.forEach { p ->
                val checked = p.path in chosen
                ChoiceRow(p.name, p.path, selectedIndex = chosen.indexOf(p.path).takeIf { it >= 0 }) {
                    chosen = if (checked) chosen - p.path else chosen + p.path
                }
            }
            CfField(label = stringRes(R.string.welcome_ws_extra_folder)) {
                OutlinedTextField(extra, { extra = it }, singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun OpenWorkspaceDialog(workspaces: List<RecentProject>, onEvent: (WelcomeUiEvent) -> Unit) {
    var path by rememberSaveable { mutableStateOf(workspaces.firstOrNull()?.path.orEmpty()) }
    CfDialog(
        title = stringRes(R.string.welcome_ws_open_title),
        confirmLabel = stringRes(R.string.welcome_oeffnen),
        onConfirm = { if (path.isNotBlank()) onEvent(WelcomeUiEvent.OpenWorkspaceConfirmed(path)) },
        onDismiss = { onEvent(WelcomeUiEvent.WorkspaceDialogDismissed) },
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        Column(Modifier.heightIn(max = DIALOG_MAX_HEIGHT.dp).verticalScroll(rememberScrollState())) {
            workspaces.forEach { w ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { path = w.path }.padding(horizontal = CfSpace.S),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = path == w.path, onClick = { path = w.path })
                    Column(Modifier.weight(1f)) {
                        Text(w.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(
                            stringRes(R.string.welcome_ws_folder_count, w.moduleCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = CfColors.textSecondary,
                        )
                    }
                }
            }
            CfField(label = stringRes(R.string.welcome_ws_path), supporting = stringRes(R.string.welcome_ws_path_hint)) {
                OutlinedTextField(path, { path = it }, singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

// Ordnerzeile mit Kontrollkästchen; [selectedIndex] 0 = Hauptordner.
@Composable
private fun ChoiceRow(title: String, path: String, selectedIndex: Int?, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Checkbox, onClick = onToggle).padding(horizontal = CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = selectedIndex != null, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(path, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 1, overflow = TextOverflow.StartEllipsis)
        }
        if (selectedIndex == 0) Text(stringRes(R.string.welcome_ws_primary), style = MaterialTheme.typography.labelSmall, color = CfColors.brand)
    }
}

private const val DIALOG_MAX_HEIGHT = 420
