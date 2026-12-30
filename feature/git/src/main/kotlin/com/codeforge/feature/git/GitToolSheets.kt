// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfSwitchRow

/** Vollbild-Ansicht des offenen Git-Werkzeugs. */
@Composable
internal fun GitToolSheet(tool: GitToolState, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    val close = { onAction(GitToolAction.Close) }
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = CfColors.panel) {
            Column(Modifier.fillMaxSize()) {
                CfPanelHeader(toolTitle(tool)) { CfIconButton(Icons.Filled.Close, stringRes(R.string.common_schliessen), close) }
                when {
                    tool.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    tool.error != null -> Text(tool.error.orEmpty(), color = CfColors.error, modifier = Modifier.padding(CfSpace.L))
                    else -> ToolBody(tool, busy, onAction)
                }
            }
        }
    }
}

@Composable
private fun toolTitle(tool: GitToolState): String = when (tool) {
    is GitToolState.Clean -> stringRes(R.string.git_aufraeumen_titel)
    is GitToolState.SshKey -> stringRes(R.string.git_ssh_schluessel)
}

@Composable
private fun ColumnScope.ToolBody(tool: GitToolState, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    when (tool) {
        is GitToolState.Clean -> CleanBody(tool, busy, onAction)
        is GitToolState.SshKey -> SshKeyBody(tool, busy, onAction)
    }
}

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

@Composable
private fun SshKeyBody(tool: GitToolState.SshKey, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    val clipboard = com.codeforge.core.ui.rememberTextClipboard()
    var comment by androidx.compose.runtime.saveable.rememberSaveable(tool.defaultComment) { androidx.compose.runtime.mutableStateOf(tool.defaultComment) }
    var confirmReplace by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(CfSpace.L), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(CfSpace.M)) {
        Text(stringRes(R.string.git_ssh_ordner, tool.directory), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        val key = tool.publicKey
        if (key == null) {
            Text(stringRes(R.string.git_ssh_kein_schluessel), style = MaterialTheme.typography.titleSmall)
            Text(stringRes(R.string.git_ssh_kein_schluessel_text), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        } else {
            Text(stringRes(R.string.git_ssh_oeffentlich), style = MaterialTheme.typography.titleSmall)
            Surface(color = CfColors.canvas, shape = MaterialTheme.shapes.small) {
                Text(key, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(CfSpace.M))
            }
            CfPrimaryButton(stringRes(R.string.git_kopieren), { clipboard.copy(key) })
        }
        androidx.compose.material3.OutlinedTextField(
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
        com.codeforge.ui3.CfDialog(
            title = stringRes(R.string.git_ssh_neu_erzeugen),
            confirmLabel = stringRes(R.string.git_ssh_neu_erzeugen),
            onConfirm = { confirmReplace = false; onAction(GitToolAction.SshGenerate(comment, overwrite = true)) },
            onDismiss = { confirmReplace = false },
            dismissLabel = stringRes(R.string.common_abbrechen),
            destructive = true,
        ) { Text(stringRes(R.string.git_ssh_neu_erzeugen_hinweis), color = CfColors.textSecondary) }
    }
}
