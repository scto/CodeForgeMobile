/**
 * Modul: :feature:settings
 * @author Thomas Schmid
 */
package com.codeforge.feature.settings

import androidx.compose.foundation.layout.Arrangement
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.activity.compose.BackHandler
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.SettingsScaffold
import com.codeforge.core.ui.SettingsDivider
import com.codeforge.core.ui.SettingsGroup
import com.codeforge.core.ui.SettingsHint
import com.codeforge.core.ui.SettingsSectionLabel
import com.codeforge.core.ui.SettingsSwitchRow

/** Route der Git-Einstellungen. */
@Composable
fun GitSettingsRoute(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenGitHub: () -> Unit = {},
    viewModel: GitSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is GitSettingsUiEffect.ShowSnackbar -> snackbar.showSnackbar(effect.message)
            }
        }
    }
    GitSettingsScreen(
        state = state,
        snackbar = snackbar,
        onBack = onBack,
        onEvent = viewModel::onEvent,
        onOpenGitHub = onOpenGitHub,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GitSettingsScreen(
    state: GitSettingsUiState,
    snackbar: SnackbarHostState,
    onBack: () -> Unit = {},
    onEvent: (GitSettingsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenGitHub: () -> Unit = {},
) {
    BackHandler(enabled = state.credentialDialog != null) {
        onEvent(GitSettingsUiEvent.DialogDismiss)
    }

    SettingsScaffold(
        title = stringRes(R.string.common_git),
        onBack = onBack,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        ) {
            SettingsSectionLabel(stringRes(R.string.github_title))
            SettingsGroup {
                com.codeforge.ui3.CfListRow(
                    title = stringRes(R.string.github_open_manager),
                    subtitle = stringRes(R.string.github_open_manager_summary),
                    onClick = onOpenGitHub,
                )
            }
            SettingsSectionLabel(stringRes(R.string.settings_identitaet))
            IdentityCard(state, onEvent)
            SettingsSectionLabel(stringRes(R.string.settings_git_section_editor))
            SettingsGroup {
                SettingsSwitchRow(
                    title = stringRes(R.string.settings_git_file_colors),
                    summary = stringRes(R.string.settings_git_file_colors_desc),
                    checked = state.fileNameColorsEnabled,
                    onCheckedChange = { onEvent(GitSettingsUiEvent.FileNameColorsToggled) },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = stringRes(R.string.settings_git_gutter_markers),
                    summary = stringRes(R.string.settings_git_gutter_markers_desc),
                    checked = state.gutterMarkersEnabled,
                    onCheckedChange = { onEvent(GitSettingsUiEvent.GutterMarkersToggled) },
                )
                SettingsDivider()
                SettingsSwitchRow(
                    title = stringRes(R.string.settings_git_conflict_detection),
                    summary = stringRes(R.string.settings_git_conflict_detection_desc),
                    checked = state.conflictDetectionEnabled,
                    onCheckedChange = { onEvent(GitSettingsUiEvent.ConflictDetectionToggled) },
                )
            }
            SettingsSectionLabel(stringRes(R.string.settings_zugangsdaten_https))
            CredentialsCard(state, onEvent)
            SettingsHint(stringRes(R.string.settings_tokens_werden_verschluesselt_im_androi), Modifier.padding(horizontal = 4.dp))
        }
    }

    state.credentialDialog?.let { CredentialDialog(it, onEvent) }
    state.credentialToDelete?.let { target ->
        CfDialog(
            title = stringRes(R.string.settings_zugang_entfernen),
            confirmLabel = stringRes(R.string.common_entfernen),
            onConfirm = { onEvent(GitSettingsUiEvent.DeleteCredentialConfirmed) },
            onDismiss = { onEvent(GitSettingsUiEvent.DeleteCredentialDismissed) },
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) {
            Text(stringRes(R.string.settings_gespeicherten_token_fuer_loeschen, target.host, target.username), color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun IdentityCard(state: GitSettingsUiState, onEvent: (GitSettingsUiEvent) -> Unit) {
    SettingsGroup {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringRes(R.string.settings_wird_als_autor_in_jedem), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
            OutlinedTextField(
                value = state.name,
                onValueChange = { onEvent(GitSettingsUiEvent.NameChanged(it)) },
                label = { Text(stringRes(R.string.common_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.email,
                onValueChange = { onEvent(GitSettingsUiEvent.EmailChanged(it)) },
                label = { Text(stringRes(R.string.settings_mail)) },
                singleLine = true,
                isError = !state.emailValid,
                supportingText = if (!state.emailValid) ({ Text(stringRes(R.string.settings_ungueltige_mail_adresse)) }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onEvent(GitSettingsUiEvent.SaveIdentity) },
                enabled = state.canSaveIdentity,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringRes(R.string.common_speichern)) }
        }
    }
}

@Composable
private fun CredentialsCard(state: GitSettingsUiState, onEvent: (GitSettingsUiEvent) -> Unit) {
    SettingsGroup {
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringRes(R.string.settings_personal_access_token_pro_host),
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (state.credentials.isEmpty()) {
                Text(stringRes(R.string.settings_noch_keine_zugaenge_gespeichert), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
            }
            state.credentials.forEach { c ->
                ListItem(
                    headlineContent = { Text(c.host) },
                    supportingContent = { Text(stringRes(R.string.settings_token_gespeichert, c.username)) },
                    trailingContent = {
                        IconButton(onClick = { onEvent(GitSettingsUiEvent.DeleteCredentialRequested(c)) }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringRes(R.string.settings_zugang_entfernen))
                        }
                    },
                )
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onEvent(GitSettingsUiEvent.AddCredentialRequested()) }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(stringRes(R.string.settings_zugang_hinzufuegen), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun CredentialDialog(dialog: CredentialDialogState, onEvent: (GitSettingsUiEvent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onEvent(GitSettingsUiEvent.DialogDismiss) },
        containerColor = CfColors.panel,
        title = { Text(stringRes(R.string.settings_zugang_hinzufuegen)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("github.com", "gitlab.com", "bitbucket.org").forEach { host ->
                        AssistChip(onClick = { onEvent(GitSettingsUiEvent.DialogHostChanged(host)) }, label = { Text(host) })
                    }
                }
                OutlinedTextField(
                    value = dialog.host,
                    onValueChange = { onEvent(GitSettingsUiEvent.DialogHostChanged(it)) },
                    label = { Text(stringRes(R.string.settings_host)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dialog.username,
                    onValueChange = { onEvent(GitSettingsUiEvent.DialogUserChanged(it)) },
                    label = { Text(stringRes(R.string.settings_benutzername)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dialog.token,
                    onValueChange = { onEvent(GitSettingsUiEvent.DialogTokenChanged(it)) },
                    label = { Text(stringRes(R.string.settings_token_passwort)) },
                    singleLine = true,
                    visualTransformation = if (dialog.tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { onEvent(GitSettingsUiEvent.DialogToggleTokenVisible) }) {
                            Icon(
                                if (dialog.tokenVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (dialog.tokenVisible) stringRes(R.string.settings_token_verbergen) else stringRes(R.string.settings_token_anzeigen),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                dialog.error?.let { Text(it, color = CfColors.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = { onEvent(GitSettingsUiEvent.DialogConfirm) }) { Text(stringRes(R.string.common_speichern)) } },
        dismissButton = { TextButton(onClick = { onEvent(GitSettingsUiEvent.DialogDismiss) }) { Text(stringRes(R.string.common_abbrechen)) } },
    )
}
