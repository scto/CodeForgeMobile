// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.foundation.layout.Arrangement
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfColors
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.GitResetMode
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes

/** Zeigt den zum Zustand passenden Git-Dialog. */
@Composable
internal fun GitDialogs(state: GitUiState, onEvent: (GitUiEvent) -> Unit) {
    val dismiss = { onEvent(GitUiEvent.DismissDialog) }
    when (val dialog = state.dialog) {
        null -> Unit

        is GitDialog.NewBranch -> {
            var name by remember { mutableStateOf("") }
            var checkout by remember { mutableStateOf(true) }
            AlertDialog(
                onDismissRequest = dismiss,
                containerColor = CfColors.panel,
                title = { Text(stringRes(R.string.git_neuer_branch)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (dialog.startPoint != null) Text(stringRes(R.string.git_ausgangspunkt, dialog.startPoint.take(7)), style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(name, { name = it }, label = { Text(stringRes(R.string.git_name_feature_login)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checkout, { checkout = it })
                            Text(stringRes(R.string.git_sofort_auschecken))
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { onEvent(GitUiEvent.CreateBranch(name, checkout, dialog.startPoint)) }, enabled = name.isNotBlank()) { Text(stringRes(R.string.git_anlegen)) } },
                dismissButton = { TextButton(onClick = dismiss) { Text(stringRes(R.string.common_abbrechen)) } },
            )
        }

        is GitDialog.DeleteBranch -> {
            var force by remember { mutableStateOf(false) }
            CfDialog(
                title = stringRes(R.string.git_branch_loeschen),
                confirmLabel = stringRes(R.string.common_loeschen),
                onConfirm = { onEvent(GitUiEvent.DeleteBranchConfirmed(dialog.name, force)) },
                onDismiss = dismiss,
                dismissLabel = stringRes(R.string.common_abbrechen),
                destructive = true,
            ) {
                Column {
                    Text(stringRes(R.string.git_wirklich_loeschen, dialog.name))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(force, { force = it })
                        Text(stringRes(R.string.git_auch_wenn_nicht_gemergt_erzwingen))
                    }
                }
            }
        }

        is GitDialog.MergeBranch -> CfDialog(
            title = stringRes(R.string.git_merge),
            confirmLabel = stringRes(R.string.git_mergen),
            onConfirm = { onEvent(GitUiEvent.MergeConfirmed(dialog.name)) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.common_abbrechen),
        ) {
            Text(stringRes(R.string.git_in_mergen, dialog.name, state.status?.branch ?: "HEAD"), color = CfColors.textSecondary)
        }

        is GitDialog.Discard -> CfDialog(
            title = stringRes(R.string.git_aenderungen_verwerfen),
            confirmLabel = stringRes(R.string.git_verwerfen),
            onConfirm = { onEvent(GitUiEvent.DiscardConfirmed(dialog.paths)) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) {
            Text(stringRes(R.string.git_aenderungen_an_datei_en_gehen, dialog.paths.size), color = CfColors.textSecondary)
        }

        is GitDialog.Remove -> RemoveDialog(dialog, onEvent, dismiss)
        GitDialog.PushOptions -> PushOptionsDialog(state, onEvent, dismiss)

        GitDialog.ConfirmAbortMerge -> CfDialog(
            title = stringRes(R.string.git_vorgang_abbrechen),
            confirmLabel = stringRes(R.string.git_abbrechen_zuruecksetzen),
            onConfirm = { onEvent(GitUiEvent.AbortMergeConfirmed) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.git_zurueck),
            destructive = true,
        ) {
            Text(stringRes(R.string.git_setzt_arbeitsverzeichnis_und_index_auf), color = CfColors.textSecondary)
        }

        is GitDialog.RenameBranch -> {
            var name by remember { mutableStateOf(dialog.name) }
            AlertDialog(
                onDismissRequest = dismiss,
                containerColor = CfColors.panel,
                title = { Text(stringRes(R.string.git_branch_umbenennen)) },
                text = { OutlinedTextField(name, { name = it }, label = { Text(stringRes(R.string.git_neuer_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                confirmButton = {
                    TextButton(onClick = { onEvent(GitUiEvent.RenameBranchConfirmed(dialog.name, name)) }, enabled = name.isNotBlank() && name != dialog.name) { Text(stringRes(R.string.common_umbenennen)) }
                },
                dismissButton = { TextButton(onClick = dismiss) { Text(stringRes(R.string.common_abbrechen)) } },
            )
        }

        is GitDialog.RebaseOnto -> CfDialog(
            title = stringRes(R.string.git_rebase),
            confirmLabel = stringRes(R.string.git_rebase),
            onConfirm = { onEvent(GitUiEvent.RebaseConfirmed(dialog.name)) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.common_abbrechen),
        ) {
            Text(
                stringRes(R.string.git_auf_rebasen_die_eigenen_commits, state.status?.branch ?: "HEAD", dialog.name)
            )
        }

        is GitDialog.DeleteRemoteBranch -> CfDialog(
            title = stringRes(R.string.git_remote_branch_loeschen),
            confirmLabel = stringRes(R.string.common_loeschen),
            onConfirm = { onEvent(GitUiEvent.DeleteRemoteBranchConfirmed(dialog.name)) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) {
            Text(stringRes(R.string.git_wird_auf_dem_server_geloescht, dialog.name), color = CfColors.textSecondary)
        }

        is GitDialog.RemoveRemote -> CfDialog(
            title = stringRes(R.string.git_remote_entfernen),
            confirmLabel = stringRes(R.string.common_entfernen),
            onConfirm = { onEvent(GitUiEvent.RemoveRemoteConfirmed(dialog.name)) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) {
            Text(stringRes(R.string.git_und_seine_remote_branches_aus, dialog.name), color = CfColors.textSecondary)
        }

        GitDialog.ConfirmAbortRebase -> CfDialog(
            title = stringRes(R.string.git_rebase_abbrechen),
            confirmLabel = stringRes(R.string.git_rebase_abbrechen),
            onConfirm = { onEvent(GitUiEvent.RebaseAbortConfirmed) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.git_zurueck),
        ) {
            Text(stringRes(R.string.git_der_branch_wird_auf_den), color = CfColors.textSecondary)
        }

        GitDialog.StashSave -> {
            var message by remember { mutableStateOf("") }
            var untracked by remember { mutableStateOf(true) }
            AlertDialog(
                onDismissRequest = dismiss,
                containerColor = CfColors.panel,
                title = { Text(stringRes(R.string.git_aenderungen_stashen)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(message, { message = it }, label = { Text(stringRes(R.string.git_nachricht_optional)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(untracked, { untracked = it })
                            Text(stringRes(R.string.git_neue_untracked_dateien_einschliessen))
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { onEvent(GitUiEvent.StashSaveConfirmed(message, untracked)) }) { Text(stringRes(R.string.git_stashen)) } },
                dismissButton = { TextButton(onClick = dismiss) { Text(stringRes(R.string.common_abbrechen)) } },
            )
        }

        is GitDialog.StashDrop -> CfDialog(
            title = stringRes(R.string.git_stash_loeschen),
            confirmLabel = stringRes(R.string.common_loeschen),
            onConfirm = { onEvent(GitUiEvent.StashDropConfirmed(dialog.stash.index)) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) {
            Text(stringRes(R.string.git_unwiderruflich_loeschen, dialog.stash.message.ifBlank { dialog.stash.ref }), color = CfColors.textSecondary)
        }

        is GitDialog.NewTag -> {
            var name by remember { mutableStateOf("") }
            var message by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = dismiss,
                containerColor = CfColors.panel,
                title = { Text(stringRes(R.string.git_neuer_tag)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringRes(R.string.git_auf) + (dialog.target?.take(7) ?: "HEAD"),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(name, { name = it }, label = { Text(stringRes(R.string.git_tag_name_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            message, { message = it },
                            label = { Text(stringRes(R.string.git_nachricht_leer_einfacher_tag)) },
                            supportingText = { Text(stringRes(R.string.git_mit_nachricht_wird_ein_annotierter)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = { TextButton(onClick = { onEvent(GitUiEvent.CreateTag(name, message, dialog.target)) }, enabled = name.isNotBlank()) { Text(stringRes(R.string.git_anlegen)) } },
                dismissButton = { TextButton(onClick = dismiss) { Text(stringRes(R.string.common_abbrechen)) } },
            )
        }

        is GitDialog.DeleteTag -> CfDialog(
            title = stringRes(R.string.git_tag_loeschen),
            confirmLabel = stringRes(R.string.common_loeschen),
            onConfirm = { onEvent(GitUiEvent.DeleteTagConfirmed(dialog.name)) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) {
            Text(stringRes(R.string.git_tag_lokal_loeschen_ein_bereits, dialog.name), color = CfColors.textSecondary)
        }

        is GitDialog.RevertCommit -> CfDialog(
            title = stringRes(R.string.git_commit_zuruecknehmen),
            confirmLabel = stringRes(R.string.git_revert),
            onConfirm = { onEvent(GitUiEvent.RevertConfirmed(dialog.hash)) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.common_abbrechen),
        ) {
            Text(stringRes(R.string.git_erzeugt_einen_neuen_commit_der, dialog.label), color = CfColors.textSecondary)
        }

        is GitDialog.ResetTo -> {
            var mode by remember { mutableStateOf(GitResetMode.MIXED) }
            CfDialog(
                title = stringRes(R.string.git_reset_auf_commit),
                confirmLabel = stringRes(R.string.git_reset),
                onConfirm = { onEvent(GitUiEvent.ResetConfirmed(dialog.hash, mode)) },
                onDismiss = dismiss,
                dismissLabel = stringRes(R.string.common_abbrechen),
                destructive = true,
            ) {
                Column {
                    Text(stringRes(R.string.git_auf_setzen, state.status?.branch ?: "HEAD", dialog.label), style = MaterialTheme.typography.bodyMedium)
                    ResetOption(mode == GitResetMode.SOFT, { mode = GitResetMode.SOFT }, Res.string(R.string.git_soft), Res.string(R.string.git_nur_der_branch_bewegt_sich))
                    ResetOption(mode == GitResetMode.MIXED, { mode = GitResetMode.MIXED }, Res.string(R.string.git_mixed), Res.string(R.string.git_aenderungen_bleiben_im_arbeitsverzeich))
                    ResetOption(mode == GitResetMode.HARD, { mode = GitResetMode.HARD }, Res.string(R.string.git_hard), Res.string(R.string.git_alles_verwerfen_lokale_aenderungen_geh))
                }
            }
        }

        GitDialog.SetRemote -> {
            val existing = state.remotes.firstOrNull()
            var name by remember { mutableStateOf(existing?.name ?: "origin") }
            var url by remember { mutableStateOf(existing?.url.orEmpty()) }
            AlertDialog(
                onDismissRequest = dismiss,
                containerColor = CfColors.panel,
                title = { Text(stringRes(R.string.git_remote)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(name, { name = it }, label = { Text(stringRes(R.string.common_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(url, { url = it }, label = { Text(stringRes(R.string.git_url_https_oder_ssh)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text(stringRes(R.string.git_https_oder_ssh_hinweis), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = { TextButton(onClick = { onEvent(GitUiEvent.SetRemoteConfirmed(name, url)) }, enabled = name.isNotBlank() && url.isNotBlank()) { Text(stringRes(R.string.common_speichern)) } },
                dismissButton = { TextButton(onClick = dismiss) { Text(stringRes(R.string.common_abbrechen)) } },
            )
        }
    }
}

@Composable
private fun ResetOption(selected: Boolean, onSelect: () -> Unit, title: String, description: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        RadioButton(selected, onSelect)
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun RemoveDialog(dialog: GitDialog.Remove, onEvent: (GitUiEvent) -> Unit, dismiss: () -> Unit) {
    CfDialog(
        title = stringRes(if (dialog.cached) R.string.git_nicht_mehr_verfolgen else R.string.git_aus_repo_loeschen),
        confirmLabel = stringRes(if (dialog.cached) R.string.git_nicht_mehr_verfolgen else R.string.common_loeschen),
        onConfirm = { onEvent(GitUiEvent.RemoveConfirmed(dialog.paths, dialog.cached)) },
        onDismiss = dismiss,
        dismissLabel = stringRes(R.string.common_abbrechen),
        destructive = !dialog.cached,
    ) {
        val name = dialog.paths.singleOrNull() ?: dialog.paths.size.toString()
        Text(
            stringRes(if (dialog.cached) R.string.git_untrack_frage else R.string.git_rm_frage, name),
            color = CfColors.textSecondary,
        )
    }
}

@Composable
private fun PushOptionsDialog(state: GitUiState, onEvent: (GitUiEvent) -> Unit, dismiss: () -> Unit) {
    val upstreamRemote = state.status?.upstream?.substringBefore('/')
    var remote by remember { mutableStateOf(upstreamRemote ?: state.remotes.firstOrNull()?.name ?: "origin") }
    var lease by remember { mutableStateOf(false) }
    var tags by remember { mutableStateOf(false) }
    var upstream by remember { mutableStateOf(upstreamRemote == null) }
    CfDialog(
        title = stringRes(R.string.git_push_optionen),
        confirmLabel = stringRes(R.string.git_push),
        onConfirm = {
            onEvent(GitUiEvent.PushWithOptions(com.codeforge.core.domain.model.GitPushOptions(remote, lease, tags, upstream)))
        },
        onDismiss = dismiss,
        dismissLabel = stringRes(R.string.common_abbrechen),
        destructive = lease,
    ) {
        Column {
            Text(stringRes(R.string.git_push_ziel_remote), style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.remotes.forEach { r -> com.codeforge.ui3.CfChip(r.name, selected = r.name == remote, onClick = { remote = r.name }) }
            }
            com.codeforge.ui3.CfSwitchRow(stringRes(R.string.git_force_with_lease), lease, { lease = it }, subtitle = stringRes(R.string.git_force_with_lease_hinweis))
            com.codeforge.ui3.CfSwitchRow(stringRes(R.string.git_tags_mitsenden), tags, { tags = it })
            com.codeforge.ui3.CfSwitchRow(stringRes(R.string.git_upstream_setzen), upstream, { upstream = it })
        }
    }
}
