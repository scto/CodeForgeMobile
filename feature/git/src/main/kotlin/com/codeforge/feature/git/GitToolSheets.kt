// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codeforge.core.domain.model.GitCommitInfo
import com.codeforge.core.domain.model.GitLogQuery
import com.codeforge.core.domain.model.GitRebaseAction
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.rememberTextClipboard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow
import java.text.DateFormat
import java.util.Date

private const val SEP = " · "

/** Vollbild-Ansicht des offenen Git-Werkzeugs. */
@Composable
internal fun GitToolSheet(tool: GitToolState, busy: Boolean, onEvent: (GitUiEvent) -> Unit) {
    val onAction: (GitToolAction) -> Unit = { onEvent(GitUiEvent.Tool(it)) }
    val close = { onAction(GitToolAction.Close) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = CfColors.panel) {
            Column(Modifier.fillMaxSize()) {
                CfPanelHeader(toolTitle(tool)) { CfIconButton(Icons.Filled.Close, stringRes(R.string.common_schliessen), close) }
                when {
                    tool.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    tool.error != null && tool !is GitToolState.Search && tool !is GitToolState.Compare ->
                        Text(tool.error.orEmpty(), color = CfColors.error, modifier = Modifier.padding(CfSpace.L))
                    else -> ToolBody(tool, busy, onEvent)
                }
            }
        }
    }
    (tool as? GitToolState.Compare)?.fileDiff?.let { diff ->
        DiffViewerDialog(diff = diff, onClose = { onAction(GitToolAction.CompareFile(null)) })
    }
}

@Composable
private fun toolTitle(tool: GitToolState): String = when (tool) {
    is GitToolState.Clean -> stringRes(R.string.git_aufraeumen_titel)
    is GitToolState.SshKey -> stringRes(R.string.git_ssh_schluessel)
    is GitToolState.Reflog -> stringRes(R.string.git_reflog)
    is GitToolState.Search -> stringRes(R.string.git_commits_suchen)
    is GitToolState.Compare -> stringRes(R.string.git_vergleichen)
    is GitToolState.InteractiveRebase -> stringRes(R.string.git_rebase_interaktiv_titel, tool.baseLabel)
    is GitToolState.PatchView -> stringRes(R.string.git_patch)
    is GitToolState.ApplyPatch -> stringRes(R.string.git_patch_anwenden)
    is GitSubmodulesTool -> stringRes(R.string.git_submodule)
    is GitBisectTool -> stringRes(R.string.git_bisect)
}

@Composable
private fun ColumnScope.ToolBody(tool: GitToolState, busy: Boolean, onEvent: (GitUiEvent) -> Unit) {
    val onAction: (GitToolAction) -> Unit = { onEvent(GitUiEvent.Tool(it)) }
    when (tool) {
        is GitToolState.Clean -> CleanBody(tool, busy, onAction)
        is GitToolState.SshKey -> SshKeyBody(tool, busy, onAction)
        is GitToolState.Reflog -> ReflogBody(tool, busy, onEvent)
        is GitToolState.Search -> SearchBody(tool, onEvent)
        is GitToolState.Compare -> CompareBody(tool, onEvent)
        is GitToolState.InteractiveRebase -> RebaseBody(tool, busy, onAction)
        is GitToolState.PatchView -> PatchBody(tool, busy, onAction)
        is GitToolState.ApplyPatch -> ApplyPatchBody(tool, busy, onAction)
        is GitSubmodulesTool -> SubmodulesBody(tool, busy, onAction)
        is GitBisectTool -> BisectBody(tool, busy, onEvent)
    }
}

// ---------------------------------------------------------------- Aufräumen

@Composable
private fun ColumnScope.CleanBody(tool: GitToolState.Clean, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    CfSwitchRow(
        title = stringRes(R.string.git_aufraeumen_ordner),
        checked = tool.directories,
        onCheckedChange = { onAction(GitToolAction.CleanOptions(it, tool.ignored)) },
    )
    CfSwitchRow(
        title = stringRes(R.string.git_aufraeumen_ignorierte),
        checked = tool.ignored,
        onCheckedChange = { onAction(GitToolAction.CleanOptions(tool.directories, it)) },
    )
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    if (tool.entries.isEmpty()) {
        CfEmptyState(stringRes(R.string.git_aufraeumen_leer))
        return
    }
    Text(
        stringRes(R.string.git_aufraeumen_hinweis),
        style = MaterialTheme.typography.labelSmall,
        color = CfColors.rating,
        modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
    )
    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
        items(tool.entries, key = { it }) { path ->
            CheckRow(path, path in tool.selected) { onAction(GitToolAction.CleanToggle(path)) }
        }
    }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    Row(Modifier.fillMaxWidth().padding(CfSpace.M), verticalAlignment = Alignment.CenterVertically) {
        val all = tool.selected.size == tool.entries.size
        CfSecondaryButton(stringRes(R.string.git_alle_waehlen), { onAction(GitToolAction.CleanSelectAll(!all)) })
        Box(Modifier.weight(1f))
        CfPrimaryButton(
            stringRes(R.string.git_aufraeumen_loeschen, tool.selected.size),
            { onAction(GitToolAction.CleanConfirm) },
            enabled = !busy && tool.selected.isNotEmpty(),
        )
    }
}

/** Zeile mit Kontrollkästchen und Pfad (Monospace). */
@Composable
internal fun CheckRow(path: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Checkbox, onClick = onToggle).padding(end = CfSpace.L),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null, modifier = Modifier.padding(horizontal = CfSpace.M))
        Text(path, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------- Reflog, Suche, Vergleich

@Composable
private fun ColumnScope.ReflogBody(tool: GitToolState.Reflog, busy: Boolean, onEvent: (GitUiEvent) -> Unit) {
    Text(
        stringRes(R.string.git_reflog_hinweis),
        style = MaterialTheme.typography.labelSmall,
        color = CfColors.textSecondary,
        modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
    )
    if (tool.entries.isEmpty()) {
        CfEmptyState(stringRes(R.string.git_reflog_leer))
        return
    }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
        items(tool.entries, key = { it.index }) { e ->
            var menu by remember { mutableStateOf(false) }
            Box {
                ToolRow(
                    title = e.message,
                    subtitle = "HEAD@{${e.index}}$SEP${e.shortHash}$SEP${dateFormat.format(Date(e.timestampEpochMillis))}",
                    onClick = { menu = true },
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    val label = "HEAD@{${e.index}}"
                    DropdownMenuItem(
                        text = { Text(stringRes(R.string.git_branch_hier)) },
                        enabled = !busy,
                        onClick = { menu = false; onEvent(GitUiEvent.NewBranchRequested(e.hash)) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringRes(R.string.git_reset_hierhin)) },
                        enabled = !busy,
                        onClick = { menu = false; onEvent(GitUiEvent.ResetRequested(e.hash, label)) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringRes(R.string.git_auschecken)) },
                        enabled = !busy,
                        onClick = { menu = false; onEvent(GitUiEvent.CheckoutCommit(e.hash)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SearchBody(tool: GitToolState.Search, onEvent: (GitUiEvent) -> Unit) {
    var text by rememberSaveable { mutableStateOf(tool.query.text) }
    var author by rememberSaveable { mutableStateOf(tool.query.author) }
    var path by rememberSaveable { mutableStateOf(tool.query.path) }
    val search = { onEvent(GitUiEvent.Tool(GitToolAction.RunSearch(GitLogQuery(text, author, path)))) }
    Column(Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SearchField(text, { text = it }, stringRes(R.string.git_suche_text))
        SearchField(author, { author = it }, stringRes(R.string.git_suche_autor))
        SearchField(path, { path = it }, stringRes(R.string.git_suche_pfad))
        CfPrimaryButton(stringRes(R.string.git_suchen), search, enabled = !tool.isLoading)
    }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    tool.error?.let { Text(it, color = CfColors.error, modifier = Modifier.padding(CfSpace.L)) }
    val results = tool.results ?: return
    if (results.isEmpty()) {
        CfEmptyState(stringRes(R.string.git_keine_treffer))
        return
    }
    Text(
        stringRes(R.string.git_treffer, results.size),
        style = MaterialTheme.typography.labelMedium,
        color = CfColors.textSecondary,
        modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
    )
    CommitList(results, onEvent, Modifier.weight(1f))
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, label: String) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        textStyle = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CommitList(commits: List<GitCommitInfo>, onEvent: (GitUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
    LazyColumn(modifier.fillMaxWidth()) {
        items(commits, key = { it.hash }) { c ->
            ToolRow(
                title = c.message,
                subtitle = c.subtitle(dateFormat),
                onClick = { onEvent(GitUiEvent.OpenCommit(c.hash, readOnly = false)) },
            )
        }
    }
}

@Composable
private fun ColumnScope.CompareBody(tool: GitToolState.Compare, onEvent: (GitUiEvent) -> Unit) {
    val onAction: (GitToolAction) -> Unit = { onEvent(GitUiEvent.Tool(it)) }
    RefPicker(stringRes(R.string.git_vergleich_basis), tool.refs, tool.base) { onAction(GitToolAction.CompareRefs(it, tool.target)) }
    RefPicker(stringRes(R.string.git_vergleich_ziel), tool.refs, tool.target) { onAction(GitToolAction.CompareRefs(tool.base, it)) }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    tool.error?.let { Text(it, color = CfColors.error, modifier = Modifier.padding(CfSpace.L)) }
    val result = tool.result ?: return
    if (result.ahead.isEmpty() && result.behind.isEmpty() && result.files.isEmpty()) {
        CfEmptyState(stringRes(R.string.git_vergleich_gleich))
        return
    }
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.SHORT) }
    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
        item(key = "h-ahead") { GitSectionHeader(stringRes(R.string.git_vergleich_ahead, result.target, result.ahead.size), result.ahead.size) }
        items(result.ahead, key = { "a-" + it.hash }) { c ->
            ToolRow(c.message, c.subtitle(dateFormat)) {
                onEvent(GitUiEvent.OpenCommit(c.hash, readOnly = false))
            }
        }
        item(key = "h-behind") { GitSectionHeader(stringRes(R.string.git_vergleich_ahead, result.base, result.behind.size), result.behind.size) }
        items(result.behind, key = { "b-" + it.hash }) { c ->
            ToolRow(c.message, c.subtitle(dateFormat)) {
                onEvent(GitUiEvent.OpenCommit(c.hash, readOnly = false))
            }
        }
        item(key = "h-files") { GitSectionHeader(stringRes(R.string.git_vergleich_dateien, result.files.size), result.files.size) }
        items(result.files, key = { "f-" + it.path }) { f ->
            ToolRow(f.path, f.oldPath?.let { "← $it" } ?: f.kind.name.lowercase()) { onAction(GitToolAction.CompareFile(f.path)) }
        }
    }
}

@Composable
private fun RefPicker(label: String, refs: List<String>, selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.padding(horizontal = CfSpace.L, vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            refs.forEach { r -> CfChip(r, selected = r == selected, onClick = { onSelect(r) }) }
        }
    }
}

/** Zweizeilige Listenzeile (Titel, gedämpfte Zusatzzeile). */
@Composable
internal fun ToolRow(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick).padding(horizontal = CfSpace.L, vertical = 6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------- Interaktiver Rebase

@Composable
private fun ColumnScope.RebaseBody(tool: GitToolState.InteractiveRebase, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    if (tool.rows.isEmpty()) {
        CfEmptyState(stringRes(R.string.git_rebase_keine_commits))
        return
    }
    Text(
        stringRes(R.string.git_rebase_interaktiv_hinweis),
        style = MaterialTheme.typography.labelSmall,
        color = CfColors.textSecondary,
        modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
    )
    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
        itemsIndexed(tool.rows, key = { _, r -> r.commit.hash }) { i, row ->
            RebaseRowView(i, row, isLast = i == tool.rows.lastIndex, onAction = onAction)
            HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
        }
    }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    val firstMerges = tool.rows.firstOrNull { it.action != GitRebaseAction.DROP }?.action.let {
        it == GitRebaseAction.SQUASH || it == GitRebaseAction.FIXUP
    }
    Row(Modifier.fillMaxWidth().padding(CfSpace.M)) {
        Box(Modifier.weight(1f))
        CfPrimaryButton(stringRes(R.string.git_rebase_starten), { onAction(GitToolAction.RebaseStart) }, enabled = !busy && !firstMerges)
    }
}

@Composable
private fun RebaseRowView(index: Int, row: RebaseRow, isLast: Boolean, onAction: (GitToolAction) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = CfSpace.M, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(row.commit.message, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(row.commit.shortHash, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CfColors.textSecondary)
            }
            CfIconButton(Icons.Filled.ArrowUpward, stringRes(R.string.git_rebase_nach_oben), { onAction(GitToolAction.RebaseMove(index, -1)) }, enabled = index > 0)
            CfIconButton(Icons.Filled.ArrowDownward, stringRes(R.string.git_rebase_nach_unten), { onAction(GitToolAction.RebaseMove(index, 1)) }, enabled = !isLast)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GitRebaseAction.entries.forEach { a ->
                CfChip(stringRes(a.labelRes), selected = a == row.action, onClick = { onAction(GitToolAction.RebaseSetAction(index, a)) })
            }
        }
        if (row.action == GitRebaseAction.REWORD || row.action == GitRebaseAction.SQUASH) {
            OutlinedTextField(
                value = row.message ?: row.commit.message,
                onValueChange = { onAction(GitToolAction.RebaseSetMessage(index, it)) },
                label = { Text(stringRes(R.string.git_rebase_nachricht)) },
                shape = MaterialTheme.shapes.small,
                textStyle = MaterialTheme.typography.bodyMedium,
                minLines = 1,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }
}

// ---------------------------------------------------------------- Patches

@Composable
private fun ColumnScope.PatchBody(tool: GitToolState.PatchView, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    val clipboard = rememberTextClipboard()
    Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
        SelectionContainer {
            Text(
                tool.text,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(CfSpace.M),
            )
        }
    }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    Row(Modifier.fillMaxWidth().padding(CfSpace.M), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        CfSecondaryButton(stringRes(R.string.git_kopieren), { clipboard.copy(tool.text) })
        Box(Modifier.weight(1f))
        CfPrimaryButton(stringRes(R.string.git_patch_speichern), { onAction(GitToolAction.SavePatch) }, enabled = !busy && tool.text.isNotEmpty())
    }
}

@Composable
private fun ColumnScope.ApplyPatchBody(tool: GitToolState.ApplyPatch, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    val clipboard = rememberTextClipboard()
    Text(
        stringRes(R.string.git_patch_einfuegen),
        style = MaterialTheme.typography.labelSmall,
        color = CfColors.textSecondary,
        modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
    )
    OutlinedTextField(
        value = tool.text,
        onValueChange = { onAction(GitToolAction.ApplyPatchText(it)) },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = CfSpace.L),
    )
    Row(Modifier.fillMaxWidth().padding(CfSpace.M), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        CfSecondaryButton(stringRes(R.string.git_patch_aus_zwischenablage), { clipboard.paste { onAction(GitToolAction.ApplyPatchText(it)) } })
        Box(Modifier.weight(1f))
        CfPrimaryButton(stringRes(R.string.git_anwenden), { onAction(GitToolAction.ApplyPatchConfirm) }, enabled = !busy && tool.text.isNotBlank())
    }
}

// ---------------------------------------------------------------- SSH-Schlüssel

@Composable
private fun SshKeyBody(tool: GitToolState.SshKey, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    val clipboard = rememberTextClipboard()
    var comment by rememberSaveable(tool.defaultComment) { mutableStateOf(tool.defaultComment) }
    var confirmReplace by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
        Text(stringRes(R.string.git_ssh_ordner, tool.directory), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        val key = tool.publicKey
        if (key == null) {
            Text(stringRes(R.string.git_ssh_kein_schluessel), style = MaterialTheme.typography.titleSmall)
            Text(stringRes(R.string.git_ssh_kein_schluessel_text), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        } else {
            Text(stringRes(R.string.git_ssh_oeffentlich), style = MaterialTheme.typography.titleSmall)
            Surface(color = CfColors.canvas, shape = MaterialTheme.shapes.small) {
                SelectionContainer {
                    Text(key, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(CfSpace.M))
                }
            }
            CfPrimaryButton(stringRes(R.string.git_kopieren), { clipboard.copy(key) })
        }
        OutlinedTextField(
            value = comment,
            onValueChange = { comment = it },
            label = { Text(stringRes(R.string.git_ssh_kommentar)) },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )
        if (key == null) {
            CfPrimaryButton(stringRes(R.string.git_ssh_erzeugen), { onAction(GitToolAction.SshGenerate(comment, overwrite = false)) }, enabled = !busy)
        } else {
            CfSecondaryButton(stringRes(R.string.git_ssh_neu_erzeugen), { confirmReplace = true }, enabled = !busy)
        }
    }
    if (confirmReplace) {
        CfDialog(
            title = stringRes(R.string.git_ssh_neu_erzeugen),
            confirmLabel = stringRes(R.string.git_ssh_neu_erzeugen),
            onConfirm = { confirmReplace = false; onAction(GitToolAction.SshGenerate(comment, overwrite = true)) },
            onDismiss = { confirmReplace = false },
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) { Text(stringRes(R.string.git_ssh_neu_erzeugen_hinweis), color = CfColors.textSecondary) }
    }
}

private fun GitCommitInfo.subtitle(format: DateFormat): String =
    listOf(shortHash, authorName, format.format(Date(timestampEpochMillis))).joinToString(SEP)
