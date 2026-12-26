// Modul: :feature:welcome
package com.codeforge.feature.welcome

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfSpace

/** Dialoge des Startbildschirms (Projekt löschen, Absturzbericht, Details, Migration) im UI3-Stil. */
@Composable
internal fun WelcomeDialogs(uiState: WelcomeUiState, onEvent: (WelcomeUiEvent) -> Unit) {
    uiState.pendingDelete?.let { project ->
        CfDialog(
            title = stringRes(R.string.welcome_projekt_loeschen_titel, project.name),
            confirmLabel = stringRes(R.string.welcome_projekt_loeschen),
            onConfirm = { onEvent(WelcomeUiEvent.DeleteProjectConfirmed) },
            onDismiss = { onEvent(WelcomeUiEvent.DeleteProjectDismissed) },
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) {
            val text = if (WelcomeWorkspaces.isWorkspace(project)) R.string.welcome_ws_delete_text else R.string.welcome_projekt_loeschen_text
            Text(stringRes(text, project.path), style = MaterialTheme.typography.bodyMedium)
        }
    }
    uiState.pendingName?.let { ProjectNameDialog(it, onEvent) }
    WorkspaceDialogs(uiState, onEvent)
    uiState.pendingCrashLog?.let { log -> CrashLogDialog(log.name, onEvent) }
    if (uiState.showCrashDetails) {
        CfDialog(
            title = stringRes(R.string.crash_report_details_title),
            confirmLabel = stringRes(R.string.crash_report_dismiss),
            onConfirm = { onEvent(WelcomeUiEvent.DismissCrashDetails) },
            onDismiss = { onEvent(WelcomeUiEvent.DismissCrashDetails) },
        ) {
            Box(Modifier.fillMaxWidth().heightIn(max = DETAILS_MAX_HEIGHT.dp).verticalScroll(rememberScrollState())) {
                Text(uiState.crashDetailsText, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (uiState.showMigrationDialog) {
        CfDialog(
            title = stringRes(R.string.migration_dialog_title),
            confirmLabel = stringRes(R.string.migration_confirm),
            onConfirm = { onEvent(WelcomeUiEvent.ConfirmMigrationClicked) },
            onDismiss = { onEvent(WelcomeUiEvent.DeclineMigrationClicked) },
            dismissLabel = stringRes(R.string.migration_decline),
        ) {
            Text(stringRes(R.string.migration_dialog_message, uiState.legacyProjectsCount), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// Namensdialog für Umbenennen und Duplizieren eines Workspace.
@Composable
private fun ProjectNameDialog(action: ProjectNameAction, onEvent: (WelcomeUiEvent) -> Unit) {
    var name by rememberSaveable(action.project.id, action.kind) { mutableStateOf(action.suggestedName) }
    val rename = action.kind == ProjectNameKind.RENAME
    CfDialog(
        title = stringRes(if (rename) R.string.welcome_workspace_umbenennen_titel else R.string.welcome_workspace_duplizieren_titel, action.project.name),
        confirmLabel = stringRes(if (rename) R.string.welcome_workspace_umbenennen else R.string.welcome_workspace_duplizieren),
        onConfirm = { onEvent(WelcomeUiEvent.ProjectNameConfirmed(name.trim())) },
        onDismiss = { onEvent(WelcomeUiEvent.ProjectNameDismissed) },
        dismissLabel = stringRes(R.string.common_abbrechen),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringRes(R.string.welcome_workspace_name)) },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!rename) {
                Text(stringRes(R.string.welcome_workspace_duplizieren_hinweis), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            }
        }
    }
}

// Absturzbericht: Ansehen (bestätigen), dazu Teilen und Löschen im Inhalt, Schließen als Abbrechen.
@Composable
private fun CrashLogDialog(fileName: String, onEvent: (WelcomeUiEvent) -> Unit) {
    CfDialog(
        title = stringRes(R.string.crash_report_dialog_title),
        confirmLabel = stringRes(R.string.crash_report_view),
        onConfirm = { onEvent(WelcomeUiEvent.ViewCrashLogClicked) },
        onDismiss = { onEvent(WelcomeUiEvent.DismissCrashLogClicked) },
        dismissLabel = stringRes(R.string.crash_report_dismiss),
    ) {
        Column {
            Text(stringRes(R.string.crash_report_dialog_message), style = MaterialTheme.typography.bodyMedium)
            Text(
                fileName,
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(top = CfSpace.S),
            )
            Row(Modifier.padding(top = CfSpace.S)) {
                TextButton(onClick = { onEvent(WelcomeUiEvent.ShareCrashLogClicked) }) {
                    Text(stringRes(R.string.crash_report_share), color = CfColors.brand)
                }
                TextButton(onClick = { onEvent(WelcomeUiEvent.DeleteCrashLogClicked) }) {
                    Text(stringRes(R.string.crash_report_delete), color = CfColors.error)
                }
            }
        }
    }
}

private const val DETAILS_MAX_HEIGHT = 360
