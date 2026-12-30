// Modul: :feature:git
package com.codeforge.feature.git

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.GitBisectMark
import com.codeforge.core.domain.model.GitCommitInfo
import com.codeforge.core.domain.model.GitSubmodule
import com.codeforge.core.domain.model.GitSubmoduleState
import com.codeforge.core.domain.model.stepsLeft
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

private const val SHORT_HASH = 7

// ---------------------------------------------------------------- Submodule

/** Liste der Submodule mit „Initialisieren & aktualisieren“ und „Sync“. */
@Composable
internal fun ColumnScope.SubmodulesBody(tool: GitSubmodulesTool, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    if (tool.items.isEmpty()) {
        CfEmptyState(stringRes(R.string.git_submodule_keine))
        return
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
        items(tool.items, key = { it.path }) { sub -> SubmoduleRow(sub, busy, onAction) }
    }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    Row(Modifier.fillMaxWidth().padding(CfSpace.M), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        CfSecondaryButton(stringRes(R.string.git_submodule_sync), { onAction(GitToolAction.SubmodulesSync) }, enabled = !busy)
        Box(Modifier.weight(1f))
        CfPrimaryButton(stringRes(R.string.git_submodule_aktualisieren), { onAction(GitToolAction.SubmodulesUpdate()) }, enabled = !busy)
    }
}

@Composable
private fun SubmoduleRow(sub: GitSubmodule, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    val (label, color) = when (sub.state) {
        GitSubmoduleState.UP_TO_DATE -> stringRes(R.string.git_submodule_aktuell) to CfColors.success
        GitSubmoduleState.REVISION_CHANGED -> stringRes(R.string.git_submodule_abweichend) to CfColors.rating
        GitSubmoduleState.UNINITIALIZED -> stringRes(R.string.git_submodule_nicht_initialisiert) to CfColors.textSecondary
        GitSubmoduleState.MISSING -> stringRes(R.string.git_submodule_fehlt) to CfColors.error
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(enabled = !busy) { onAction(GitToolAction.SubmodulesUpdate(listOf(sub.path))) }
            .padding(horizontal = CfSpace.L, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(sub.path, style = MaterialTheme.typography.titleSmall, fontFamily = FontFamily.Monospace)
            Text(
                sub.url.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                color = CfColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            sub.expected?.let {
                Text(it.take(SHORT_HASH), style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CfColors.textSecondary)
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

// ---------------------------------------------------------------- Bisect

/** Fehlersuche: guten Commit wählen und starten bzw. Prüf-Commits markieren. */
@Composable
internal fun ColumnScope.BisectBody(tool: GitBisectTool, busy: Boolean, onEvent: (GitUiEvent) -> Unit) {
    val onAction: (GitToolAction) -> Unit = { onEvent(GitUiEvent.Tool(it)) }
    val state = tool.state
    if (!state.running) {
        BisectSetup(tool, busy, onAction)
        return
    }
    Column(Modifier.weight(1f).fillMaxWidth().padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
        val culprit = state.culprit
        if (culprit != null) {
            Text(stringRes(R.string.git_bisect_gefunden), style = MaterialTheme.typography.titleSmall, color = CfColors.error)
            BisectCommit(culprit) { onEvent(GitUiEvent.OpenCommit(culprit.hash, readOnly = false)) }
        } else {
            Text(stringRes(R.string.git_bisect_pruefen), style = MaterialTheme.typography.titleSmall)
            state.current?.let { c -> BisectCommit(c) { onEvent(GitUiEvent.OpenCommit(c.hash, readOnly = false)) } }
            Text(
                stringRes(R.string.git_bisect_rest, state.remaining, state.stepsLeft),
                style = MaterialTheme.typography.labelMedium,
                color = CfColors.textSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfPrimaryButton(stringRes(R.string.git_bisect_gut), { onAction(GitToolAction.BisectMarkAs(GitBisectMark.GOOD)) }, enabled = !busy)
                CfPrimaryButton(stringRes(R.string.git_bisect_schlecht), { onAction(GitToolAction.BisectMarkAs(GitBisectMark.BAD)) }, enabled = !busy)
                CfSecondaryButton(stringRes(R.string.git_bisect_ueberspringen), { onAction(GitToolAction.BisectMarkAs(GitBisectMark.SKIP)) }, enabled = !busy)
            }
        }
    }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    Row(Modifier.fillMaxWidth().padding(CfSpace.M)) {
        Box(Modifier.weight(1f))
        CfSecondaryButton(stringRes(R.string.git_bisect_beenden), { onAction(GitToolAction.BisectReset) }, enabled = !busy)
    }
}

@Composable
private fun ColumnScope.BisectSetup(tool: GitBisectTool, busy: Boolean, onAction: (GitToolAction) -> Unit) {
    Text(
        stringRes(R.string.git_bisect_hinweis),
        style = MaterialTheme.typography.labelSmall,
        color = CfColors.textSecondary,
        modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
    )
    if (tool.recent.size < 2) {
        CfEmptyState(stringRes(R.string.git_bisect_zu_wenig))
        return
    }
    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
        items(tool.recent.drop(1), key = { it.hash }) { c ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .clickable(role = Role.RadioButton) { onAction(GitToolAction.BisectPickGood(c.hash)) }
                    .padding(end = CfSpace.L),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = c.hash == tool.good, onClick = null, modifier = Modifier.padding(horizontal = CfSpace.M))
                Column(Modifier.weight(1f)) {
                    Text(c.message, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(c.shortHash, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = CfColors.textSecondary)
                }
            }
        }
    }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    Row(Modifier.fillMaxWidth().padding(CfSpace.M)) {
        Box(Modifier.weight(1f))
        CfPrimaryButton(stringRes(R.string.git_bisect_starten), { onAction(GitToolAction.BisectStart) }, enabled = !busy && tool.good != null)
    }
}

@Composable
private fun BisectCommit(commit: GitCommitInfo, onClick: () -> Unit) {
    ToolRow(title = commit.message, subtitle = "${commit.shortHash} · ${commit.authorName}", onClick = onClick)
}
