// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.domain.model.GitRepoState
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs
import kotlinx.coroutines.flow.collectLatest

/** Vollbild-Variante (Route `git/{repoPath}`), z. B. aus Deep-Links. Im Workspace wird [GitPanel] im Drawer genutzt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitRoute(
    repoPath: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
) {
    // Vollbild: GitPanel bringt den UI3-Kopf mit; Zurück nur, wenn es eine Rücknavigation gibt.
    Scaffold(modifier = modifier, containerColor = CfColors.panel) { padding ->
        GitPanel(repoPath = repoPath, onOpenSettings = onOpenSettings, onBack = onBack, modifier = Modifier.padding(padding))
    }
}

/**
 * Git-Panel für den Workspace-Drawer (UI3): Kopf mit Fetch/Pull/Push, Branch-Zeile, Tabs Änderungen/Graph/Branches/Stash. Eigenständig (eigener ViewModel,
 * eigene Snackbar), damit es in jeden Container passt.
 */
@Composable
fun GitPanel(
    repoPath: String,
    modifier: Modifier = Modifier,
    onFileOpened: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    viewModel: GitViewModel = hiltViewModel(),
) {
    LaunchedEffect(repoPath) { viewModel.initialize(repoPath) }
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collectLatest { effect ->
            when (effect) {
                is GitUiEffect.ShowSnackbar -> snackbar.showSnackbar(effect.message)
                GitUiEffect.FileOpened -> onFileOpened()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(CfColors.panel)) {
            GitTopBar(state, viewModel::onEvent, onOpenSettings, onBack)
            GitContent(state = state, onEvent = viewModel::onEvent, onOpenSettings = onOpenSettings, modifier = Modifier.fillMaxSize())
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    // Reihenfolge = Z-Reihenfolge: spätere Dialoge liegen oben (Commit-Details über Verlauf/Blame, Bestätigungen ganz oben)
    state.diff?.let { diff ->
        DiffViewerDialog(
            diff = diff,
            onClose = { viewModel.onEvent(GitUiEvent.CloseDiff) },
            onHunkAction = { index, action -> viewModel.onEvent(GitUiEvent.HunkAction(diff.path, diff.staged, index, action)) },
        )
    }
    state.conflict?.let { ConflictEditorDialog(it, busy = state.busy != null, onEvent = viewModel::onEvent) }
    // Werkzeuge unter Commit-Details und Bestätigungen: Suchtreffer öffnen Commits, das Reflog fragt vor Reset nach.
    state.tool?.let { tool -> GitToolSheet(tool, state.busy != null, viewModel::onEvent) }
    state.history?.let { FileHistoryDialog(it, onEvent = viewModel::onEvent) }
    state.blame?.let { BlameDialog(it, onEvent = viewModel::onEvent) }
    state.commitDetail?.let { CommitDetailDialog(it, busy = state.busy != null, onEvent = viewModel::onEvent) }
    GitDialogs(state = state, onEvent = viewModel::onEvent)
}

@Composable
private fun GitContent(
    state: GitUiState,
    onEvent: (GitUiEvent) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        if (state.repositories.size > 1) RepositoryChips(state, onEvent)
        GitBody(state, onEvent, onOpenSettings, Modifier.weight(1f).fillMaxWidth())
    }
}

// Repository-Auswahl bei mehreren Workspace-Ordnern mit Git.
@Composable
private fun RepositoryChips(state: GitUiState, onEvent: (GitUiEvent) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        state.repositories.forEach { r ->
            CfChip(label = r.label, selected = r.path == state.repoPath, onClick = { onEvent(GitUiEvent.SelectRepository(r.path)) })
        }
    }
}

@Composable
private fun GitBody(
    state: GitUiState,
    onEvent: (GitUiEvent) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state.isRepository) {
        null -> Box(modifier, contentAlignment = Alignment.Center) { LinearProgressIndicator(Modifier.fillMaxWidth().padding(24.dp)) }
        false -> NotARepository(state, onEvent, modifier)
        true -> Column(modifier) {
            BranchRow(state)
            if (state.busy != null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(state.busy, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, modifier = Modifier.padding(horizontal = CfSpace.L, vertical = 2.dp))
            }
            OperationBanner(state, onEvent)
            if (state.identityMissing) IdentityBanner(onOpenSettings)
            CfTabs(
                tabs = listOf(
                    CfTab(stringRes(R.string.git_aenderungen), state.status?.entries?.size?.takeIf { it > 0 }),
                    CfTab(stringRes(R.string.git_graph)),
                    CfTab(stringRes(R.string.git_branches)),
                    CfTab(stringRes(R.string.git_stash), state.stashes.size.takeIf { it > 0 }),
                ),
                selected = state.tab.ordinal,
                onSelect = { onEvent(GitUiEvent.TabSelected(GitTab.entries[it])) },
            )
            when (state.tab) {
                GitTab.CHANGES -> ChangesTab(state, onEvent, Modifier.fillMaxSize())
                GitTab.GRAPH -> GraphTab(state, onEvent, Modifier.fillMaxSize())
                GitTab.BRANCHES -> BranchesTab(state, onEvent, Modifier.fillMaxSize())
                GitTab.STASH -> StashTab(state, onEvent, Modifier.fillMaxSize())
            }
        }
    }
}

// UI3-Kopf: Titel „Git“, Fetch/Pull/Push als Kacheln, Aktualisieren und Einstellungen im Menü.
@Composable
private fun GitTopBar(state: GitUiState, onEvent: (GitUiEvent) -> Unit, onOpenSettings: () -> Unit, onBack: (() -> Unit)?) {
    val enabled = state.busy == null && state.isRepository == true
    var menu by remember { mutableStateOf(false) }
    CfPanelHeader(stringRes(R.string.common_git)) {
        if (onBack != null) {
            CfIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringRes(R.string.git_zurueck), onBack)
        }
        CfIconButton(Icons.Filled.Sync, stringRes(R.string.git_fetch), { onEvent(GitUiEvent.FetchClicked) }, enabled = enabled)
        CfIconButton(Icons.Filled.CloudDownload, stringRes(R.string.git_pull), { onEvent(GitUiEvent.PullClicked) }, enabled = enabled)
        CfIconButton(Icons.Filled.CloudUpload, stringRes(R.string.git_push), { onEvent(GitUiEvent.PushClicked) }, enabled = enabled)
        Box {
            CfIconButton(Icons.Filled.MoreVert, stringRes(R.string.git_mehr), { menu = true })
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.common_aktualisieren)) },
                    leadingIcon = { Icon(Icons.Filled.Refresh, null) },
                    onClick = { menu = false; onEvent(GitUiEvent.Refresh) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_push_optionen)) },
                    leadingIcon = { Icon(Icons.Filled.CloudUpload, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.PushOptionsRequested) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_alle_remotes_holen)) },
                    leadingIcon = { Icon(Icons.Filled.Sync, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.FetchAllClicked) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_ssh_schluessel)) },
                    leadingIcon = { Icon(Icons.Filled.Key, null) },
                    onClick = { menu = false; onEvent(GitUiEvent.Tool(GitToolAction.OpenSshKey)) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_commits_suchen)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.Tool(GitToolAction.OpenSearch)) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_vergleichen)) },
                    leadingIcon = { Icon(Icons.Filled.CompareArrows, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.Tool(GitToolAction.OpenCompare)) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_reflog)) },
                    leadingIcon = { Icon(Icons.Filled.History, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.Tool(GitToolAction.OpenReflog)) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_bisect)) },
                    leadingIcon = { Icon(Icons.Filled.BugReport, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.Tool(GitToolAction.OpenBisect)) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_submodule)) },
                    leadingIcon = { Icon(Icons.Filled.AccountTree, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.Tool(GitToolAction.OpenSubmodules)) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_lfs_laden)) },
                    leadingIcon = { Icon(Icons.Filled.CloudDownload, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.Tool(GitToolAction.FetchLfs)) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_patch_anwenden)) },
                    leadingIcon = { Icon(Icons.Filled.Description, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.Tool(GitToolAction.OpenApplyPatch)) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_aufraeumen)) },
                    leadingIcon = { Icon(Icons.Filled.CleaningServices, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.Tool(GitToolAction.OpenClean)) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_ausfuehrrechte_wiederherstellen)) },
                    leadingIcon = { Icon(Icons.Filled.Terminal, null) },
                    enabled = enabled,
                    onClick = { menu = false; onEvent(GitUiEvent.RestoreExecutableBits) },
                )
                DropdownMenuItem(
                    text = { Text(stringRes(R.string.git_einstellungen)) },
                    leadingIcon = { Icon(Icons.Filled.Settings, null) },
                    onClick = { menu = false; onOpenSettings() },
                )
            }
        }
    }
}

// Branch-Zeile (48 dp): Branch, Upstream-Badge, voraus/zurück.
@Composable
private fun BranchRow(state: GitUiState) {
    val status = state.status
    Column(Modifier.fillMaxWidth().background(CfColors.panel)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = CfSpace.M),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.CallSplit, null, Modifier.size(18.dp), tint = CfColors.blueprint)
            Text(
                text = status?.branch ?: if (status?.detachedHead == true) stringRes(R.string.git_head_losgeloest) else stringRes(R.string.git_noch_kein_commit),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = CfSpace.S).weight(1f, fill = false),
            )
            CfBadge(status?.upstream ?: stringRes(R.string.git_kein_upstream), CfColors.textSecondary)
            Spacer(Modifier.weight(1f))
            if (status != null && status.upstream != null) {
                Text(
                    "↑${status.ahead} ↓${status.behind}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (status.ahead > 0 || status.behind > 0) CfColors.brand else CfColors.textSecondary,
                )
            }
        }
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    }
}

/** Hinweis auf eine laufende Mehrschritt-Operation (Merge, Rebase, Cherry-Pick, Revert) mit passenden Aktionen. */
@Composable
private fun OperationBanner(state: GitUiState, onEvent: (GitUiEvent) -> Unit) {
    val status = state.status ?: return
    val operation = status.state
    if (operation == GitRepoState.NORMAL) return
    val conflicts = status.conflicts.size
    val enabled = state.busy == null
    val (title, hint) = when (operation) {
        GitRepoState.MERGING -> Res.string(R.string.git_merge_laeuft) to
            if (conflicts > 0) Res.string(R.string.git_konflikt_loesen_vormerken_committen, conflicts) else Res.string(R.string.git_alle_konflikte_geloest_merge_commit)
        GitRepoState.REBASING -> {
            val cur = status.rebaseCurrentStep
            val total = status.rebaseTotalSteps
            val titleText = if (cur != null && total != null) {
                Res.string(R.string.git_rebase_schritt_n_von_m, cur, total)
            } else {
                Res.string(R.string.git_rebase_laeuft)
            }
            titleText to (if (conflicts > 0) Res.string(R.string.git_konflikt_loesen_und_vormerken_dann, conflicts) else Res.string(R.string.git_konflikte_geloest_fortsetzen_oder_comm))
        }
        GitRepoState.CHERRY_PICKING -> Res.string(R.string.git_cherry_pick_laeuft) to
            if (conflicts > 0) Res.string(R.string.git_konflikt_loesen_vormerken_committen, conflicts) else Res.string(R.string.git_konflikte_geloest_commit_erstellen)
        GitRepoState.REVERTING -> Res.string(R.string.git_revert_laeuft) to
            if (conflicts > 0) Res.string(R.string.git_konflikt_loesen_vormerken_committen, conflicts) else Res.string(R.string.git_konflikte_geloest_commit_erstellen)
        else -> Res.string(R.string.git_git_vorgang_laeuft) to Res.string(R.string.git_zustand_wird_von_der_app)
    }
    CfCard(modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs), contentPadding = PaddingValues(CfSpace.M)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, null, tint = CfColors.rating)
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(hint, style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (operation == GitRepoState.REBASING) {
                    CfSecondaryButton(stringRes(R.string.common_ueberspringen), { onEvent(GitUiEvent.RebaseSkip) }, enabled = enabled)
                    CfPrimaryButton(stringRes(R.string.git_fortsetzen), { onEvent(GitUiEvent.RebaseContinue) }, enabled = enabled && conflicts == 0, modifier = Modifier.padding(horizontal = 6.dp))
                    CfSecondaryButton(stringRes(R.string.common_abbrechen), { onEvent(GitUiEvent.RebaseAbortRequested) }, enabled = enabled)
                } else {
                    CfSecondaryButton(stringRes(R.string.common_abbrechen), { onEvent(GitUiEvent.AbortMergeRequested) }, enabled = enabled)
                }
            }
        }
    }
}

@Composable
private fun IdentityBanner(onOpenSettings: () -> Unit) {
    CfCard(modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs), contentPadding = PaddingValues(CfSpace.M)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, null, tint = CfColors.error, modifier = Modifier.size(18.dp))
            Text(
                stringRes(R.string.git_name_und_mail_fuer_commits),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f).padding(horizontal = CfSpace.S),
            )
            CfSecondaryButton(stringRes(R.string.git_einstellen), onOpenSettings)
        }
    }
}

@Composable
private fun NotARepository(state: GitUiState, onEvent: (GitUiEvent) -> Unit, modifier: Modifier) {
    Column(modifier) {
        CfEmptyState(
            title = stringRes(R.string.git_kein_git_repository),
            message = stringRes(R.string.git_dieses_projekt_wird_noch_nicht),
            icon = Icons.AutoMirrored.Filled.CallSplit,
            action = {
                CfPrimaryButton(stringRes(R.string.git_repository_initialisieren), { onEvent(GitUiEvent.InitRepository) }, enabled = state.busy == null)
            },
        )
        if (state.busy != null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = CfSpace.L))
    }
}
