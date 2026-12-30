// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.designsystem.OptionalThemedFileIcon
import com.codeforge.core.domain.model.GitConflictSide
import com.codeforge.core.domain.model.GitFileStatus
import com.codeforge.core.domain.model.GitRepoState
import com.codeforge.core.domain.model.GitStatusEntry
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/** Tab „Änderungen“: vorgemerkte, nicht vorgemerkte und konfliktbehaftete Dateien samt Commit-Feld. */
@Composable
internal fun ChangesTab(state: GitUiState, onEvent: (GitUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val status = state.status
    val staged = status?.staged.orEmpty()
    val unstaged = status?.unstaged.orEmpty()
    val conflicts = status?.conflicts.orEmpty()

    // UI3: Liste oben, Commit-Bereich unten fixiert (Daumen-Reichweite), über der Tastatur.
    Column(modifier) {
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp)) {
            if (conflicts.isNotEmpty()) {
                item(key = "h-conflicts") { GitSectionHeader(Res.string(R.string.git_konflikte), conflicts.size, color = CfColors.error) }
                items(conflicts, key = { "c-" + it.path }) { entry ->
                    ChangeRow(entry, state, onEvent, actions = {
                        RowAction(Icons.Filled.Add, Res.string(R.string.git_als_geloest_vormerken)) { onEvent(GitUiEvent.Stage(listOf(entry.path))) }
                        FileMenu(entry, state, onEvent)
                    })
                }
            }

            item(key = "h-staged") {
                GitSectionHeader(Res.string(R.string.git_vorgemerkt), staged.size) {
                    if (staged.isNotEmpty()) TextButton(onClick = { onEvent(GitUiEvent.UnstageAll) }) { Text(stringRes(R.string.git_alle_zurueck), style = MaterialTheme.typography.labelMedium) }
                }
            }
            if (staged.isEmpty()) item(key = "e-staged") { GitEmptyHint(Res.string(R.string.git_nichts_vorgemerkt)) }
            items(staged, key = { "s-" + it.path }) { entry ->
                ChangeRow(entry, state, onEvent, actions = {
                    RowAction(Icons.Filled.Remove, Res.string(R.string.git_zuruecknehmen)) { onEvent(GitUiEvent.Unstage(listOf(entry.path))) }
                    FileMenu(entry, state, onEvent)
                })
            }

            item(key = "h-unstaged") {
                GitSectionHeader(Res.string(R.string.git_aenderungen), unstaged.size) {
                    if (unstaged.isNotEmpty()) TextButton(onClick = { onEvent(GitUiEvent.StageAll) }) { Text(stringRes(R.string.git_alle_vormerken), style = MaterialTheme.typography.labelMedium) }
                }
            }
            if (unstaged.isEmpty()) item(key = "e-unstaged") { GitEmptyHint(if (staged.isEmpty() && conflicts.isEmpty()) Res.string(R.string.git_arbeitsverzeichnis_sauber) else Res.string(R.string.git_keine_weiteren_aenderungen)) }
            items(unstaged, key = { "u-" + it.path }) { entry ->
                ChangeRow(entry, state, onEvent, actions = {
                    RowAction(Icons.AutoMirrored.Filled.Undo, Res.string(R.string.git_aenderungen_verwerfen)) { onEvent(GitUiEvent.DiscardRequested(listOf(entry.path))) }
                    RowAction(Icons.Filled.Add, Res.string(R.string.git_vormerken)) { onEvent(GitUiEvent.Stage(listOf(entry.path))) }
                    FileMenu(entry, state, onEvent)
                })
            }
        }
        if (!state.rebasing) CommitBox(state, staged.size, onEvent)
    }
}

@Composable
private fun CommitBox(state: GitUiState, stagedCount: Int, onEvent: (GitUiEvent) -> Unit) {
    val operation = state.status?.state ?: GitRepoState.NORMAL
    val inOperation = operation.completesWithCommit
    val label = when (operation) {
        GitRepoState.MERGING -> stringRes(R.string.git_merge_nachricht)
        GitRepoState.CHERRY_PICKING -> stringRes(R.string.git_cherry_pick_nachricht)
        GitRepoState.REVERTING -> stringRes(R.string.git_revert_nachricht)
        else -> if (state.amend) stringRes(R.string.git_neue_nachricht_amend) else stringRes(R.string.git_commit_nachricht)
    }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    Column(
        Modifier.fillMaxWidth().background(CfColors.panel).imePadding().padding(CfSpace.M),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        OutlinedTextField(
            value = state.commitMessage,
            onValueChange = { onEvent(GitUiEvent.CommitMessageChanged(it)) },
            placeholder = { Text(label, style = MaterialTheme.typography.bodyMedium) },
            textStyle = MaterialTheme.typography.bodyMedium,
            shape = MaterialTheme.shapes.small,
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!inOperation && state.status?.hasCommits == true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(state.amend, { onEvent(GitUiEvent.AmendChanged(it)) }, enabled = state.busy == null)
                Column {
                    Text(stringRes(R.string.git_letzten_commit_aendern_amend), style = MaterialTheme.typography.bodyMedium)
                    val status = state.status
                    if (state.amend && status.upstream != null && status.ahead == 0) {
                        Text(
                            stringRes(R.string.git_achtung_dieser_commit_ist_vermutlich),
                            style = MaterialTheme.typography.labelSmall,
                            color = CfColors.error,
                        )
                    }
                }
            }
        }
        Button(
            onClick = { onEvent(GitUiEvent.CommitClicked) },
            enabled = state.canCommit,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
        ) {
            Icon(Icons.Filled.DoneAll, null, Modifier.size(18.dp))
            Text(
                text = when {
                    inOperation -> Res.string(R.string.git_abschliessen_commit)
                    state.amend -> Res.string(R.string.git_commit_aendern_datei_neu, stagedCount, if (stagedCount == 1) "" else "en")
                    else -> Res.string(R.string.git_commit_datei, stagedCount, if (stagedCount == 1) "" else "en")
                },
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}

@Composable
private fun ChangeRow(entry: GitStatusEntry, state: GitUiState, onEvent: (GitUiEvent) -> Unit, actions: @Composable () -> Unit) {
    val name = entry.path.substringAfterLast('/')
    val dir = entry.path.substringBeforeLast('/', "")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                // Konflikte im Konflikt-Editor lösen, alles andere als Diff ansehen
                if (entry.status == GitFileStatus.CONFLICTING) onEvent(GitUiEvent.OpenConflict(entry.path))
                else onEvent(GitUiEvent.OpenDiff(entry.path, entry.staged))
            }
            .heightIn(min = 48.dp)
            .padding(start = CfSpace.L, end = 0.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatusBadge(entry.status)
        OptionalThemedFileIcon(name, Modifier.padding(start = 8.dp).size(18.dp))
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (state.status?.executablePaths?.contains(entry.path) == true) ExecutableBadge()
            }
            if (dir.isNotEmpty()) Text(dir, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

@Composable
private fun RowAction(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) { Icon(icon, description, Modifier.size(18.dp), tint = CfColors.textSecondary) }
}

/** Überlauf-Menü je Datei: Öffnen, Verlauf, Blame, Ignorieren; bei Konflikten die Seitenwahl für die ganze Datei. */
@Composable
private fun FileMenu(entry: GitStatusEntry, state: GitUiState, onEvent: (GitUiEvent) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val rebase = state.status?.state == GitRepoState.REBASING
    val conflict = entry.status == GitFileStatus.CONFLICTING
    val untracked = entry.status == GitFileStatus.UNTRACKED
    val deleted = entry.status == GitFileStatus.DELETED
    Box {
        RowAction(Icons.Filled.MoreVert, Res.string(R.string.git_mehr)) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            @Composable
            fun item(text: String, enabled: Boolean = true, event: GitUiEvent) =
                DropdownMenuItem(text = { Text(text) }, enabled = enabled, onClick = { open = false; onEvent(event) })
            if (conflict) {
                // Beim Rebase sind die Seiten vertauscht: „ours“ = Ziel-Branch, „theirs“ = der eigene Commit
                val ours = if (rebase) stringRes(R.string.git_ziel_branch_version) else stringRes(R.string.git_aktuelle_version_head)
                val theirs = if (rebase) Res.string(R.string.git_eigene_version_commit) else Res.string(R.string.git_eingehende_version)
                item(ours, event = GitUiEvent.ResolveConflictFile(entry.path, GitConflictSide.OURS))
                item(theirs, event = GitUiEvent.ResolveConflictFile(entry.path, GitConflictSide.THEIRS))
                item(stringRes(R.string.common_im_editor_oeffnen), event = GitUiEvent.OpenFile(entry.path))
            } else {
                item(stringRes(R.string.common_im_editor_oeffnen), enabled = !deleted, event = GitUiEvent.OpenFile(entry.path))
            }
            if (!untracked) {
                item(Res.string(R.string.git_verlauf), event = GitUiEvent.OpenHistory(entry.path))
                item(Res.string(R.string.git_blame), enabled = !deleted && entry.status != GitFileStatus.ADDED, event = GitUiEvent.OpenBlame(entry.path))
            }
            if (untracked) item(Res.string(R.string.git_zu_gitignore_hinzufuegen), event = GitUiEvent.AddToGitignore(entry.path, untracked = true))
            if (!untracked && !conflict) {
                IndexMenuItems(entry, state.status?.executablePaths?.contains(entry.path) == true) { open = false; onEvent(it) }
            }
        }
    }
}

// Index-Aktionen einer versionierten Datei: nicht mehr verfolgen, `git rm`, Ausführrecht.
@Composable
private fun IndexMenuItems(entry: GitStatusEntry, executable: Boolean, onEvent: (GitUiEvent) -> Unit) {
    val deleted = entry.status == GitFileStatus.DELETED
    val paths = listOf(entry.path)
    DropdownMenuItem(text = { Text(Res.string(R.string.git_nicht_mehr_verfolgen)) }, onClick = { onEvent(GitUiEvent.RemoveRequested(paths, cached = true)) })
    if (deleted) return
    DropdownMenuItem(text = { Text(Res.string(R.string.git_aus_repo_loeschen)) }, onClick = { onEvent(GitUiEvent.RemoveRequested(paths, cached = false)) })
    DropdownMenuItem(
        text = { Text(Res.string(if (executable) R.string.git_ausfuehrbarkeit_entfernen else R.string.git_als_ausfuehrbar_markieren)) },
        onClick = { onEvent(GitUiEvent.SetExecutable(paths, !executable)) },
    )
}

/** Kennzeichen „+x“ für Dateien, die im Index als ausführbar stehen. */
@Composable
internal fun ExecutableBadge(modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(CfRadius.Chip), color = CfColors.success.copy(alpha = 0.14f), modifier = modifier.padding(start = 6.dp)) {
        Text(
            "+x",
            color = CfColors.success,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/** Kleines Kennzeichen für den Dateistatus. */
@Composable
internal fun StatusBadge(status: GitFileStatus) {
    val (letter, color) = when (status) {
        GitFileStatus.ADDED -> "A" to CfColors.success
        GitFileStatus.MODIFIED -> "M" to CfColors.rating
        GitFileStatus.DELETED -> "D" to CfColors.error
        GitFileStatus.UNTRACKED -> "U" to CfColors.brand
        GitFileStatus.CONFLICTING -> "!" to CfColors.error
    }
    Surface(shape = RoundedCornerShape(CfRadius.Chip), color = color.copy(alpha = 0.14f), modifier = Modifier.size(22.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(letter, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}
