/**
 * Modul: :feature:agent
 * @author Thomas Schmid
 *
 * Reiter des Agenten-Panels neben dem Chat: Aktivität (Werkzeugaufrufe), Plan (Aufgabenliste), Änderungen (alle Züge)
 * und Kontext (was jeder Nachricht automatisch mitgegeben wird).
 */
package com.codeforge.feature.agent

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Difference
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.libs.agent.AgentContextPart
import com.codeforge.libs.agent.AgentContextSettings
import com.codeforge.libs.agent.PermissionMode
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfGroupDivider
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSwitchRow
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs

/** Reiterleiste mit Zählern. */
@Composable
internal fun AgentTabBar(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val activity = remember(state.items) { state.activity.size }
    val changed = remember(state.items) { state.changes.sumOf { it.files.size } }
    val tabs = listOf(
        CfTab(stringRes(R.string.agent_tab_chat)),
        CfTab(stringRes(R.string.agent_tab_activity), activity.takeIf { it > 0 }),
        CfTab(stringRes(R.string.agent_tab_plan), state.todos.size.takeIf { it > 0 }),
        CfTab(stringRes(R.string.agent_tab_changes), changed.takeIf { it > 0 }),
        CfTab(stringRes(R.string.agent_tab_context), state.contextPreview.size.takeIf { it > 0 }),
    )
    CfTabs(tabs, AgentTab.entries.indexOf(state.tab), { onEvent(AgentUiEvent.SelectTab(AgentTab.entries[it])) }, modifier)
}

/** Alle Werkzeugaufrufe des Chats; Tipp zeigt das Ergebnis. */
@Composable
internal fun ActivityTab(state: AgentUiState, modifier: Modifier = Modifier) {
    val calls = remember(state.items) { state.activity }
    if (calls.isEmpty()) {
        CfEmptyState(stringRes(R.string.agent_activity_empty), modifier, icon = Icons.Filled.History)
        return
    }
    val failed = calls.count { it.status == ToolCallStatus.ERROR || it.status == ToolCallStatus.DENIED }
    LazyColumn(modifier, contentPadding = PaddingValues(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
        item(key = "summary") {
            Text(
                stringRes(R.string.agent_activity_summary, calls.size, failed),
                style = MaterialTheme.typography.labelMedium,
                color = CfColors.textSecondary,
            )
        }
        items(calls, key = { it.id }) { call -> ActivityRow(call) }
    }
}

@Composable
private fun ActivityRow(call: AgentChatItem.ToolCall) {
    var expanded by rememberSaveable(call.id) { mutableStateOf(false) }
    CfCard(contentPadding = PaddingValues(CfSpace.S), onClick = { expanded = !expanded }.takeIf { call.detail.isNotEmpty() }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            StatusMark(call.status)
            Text(
                call.summary,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                color = CfColors.text,
                maxLines = if (expanded) Int.MAX_VALUE else 1,
                modifier = Modifier.weight(1f),
            )
        }
        if (expanded) DetailBox(call.detail, error = call.status != ToolCallStatus.OK)
    }
}

@Composable
private fun StatusMark(status: ToolCallStatus) {
    if (status == ToolCallStatus.RUNNING) {
        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = CfColors.brand)
    } else {
        Text(STATUS_MARKS.getValue(status), color = if (status == ToolCallStatus.OK) CfColors.success else CfColors.error)
    }
}

// Monospace-Text in begrenzter, scrollbarer Fläche (error = rot).
@Composable
private fun DetailBox(text: String, error: Boolean = false) {
    Text(
        text,
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        color = if (error) CfColors.error else CfColors.text,
        modifier = Modifier
            .padding(top = CfSpace.Xs)
            .fillMaxWidth()
            .heightIn(max = DETAIL_MAX_HEIGHT)
            .background(CfColors.canvas, MaterialTheme.shapes.small)
            .padding(CfSpace.S)
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState()),
    )
}

/** Aufgabenliste des Agenten mit Fortschritt; ohne Plan ein Hinweis auf den Plan-Modus. */
@Composable
internal fun PlanTab(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val switchToPlan: (@Composable () -> Unit)? = if (state.mode != PermissionMode.PLAN_ONLY) {
        { CfSecondaryButton(stringRes(R.string.agent_plan_use_mode), { onEvent(AgentUiEvent.ModeChanged(PermissionMode.PLAN_ONLY)) }) }
    } else {
        null
    }
    if (state.todos.isEmpty()) {
        CfEmptyState(stringRes(R.string.agent_plan_empty), modifier, icon = Icons.Filled.Checklist, action = switchToPlan)
        return
    }
    val done = state.todos.count { it.status == "done" }
    LazyColumn(modifier, contentPadding = PaddingValues(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        item(key = "progress") {
            Column(verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
                Text(stringRes(R.string.agent_plan_progress, done, state.todos.size), style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
                LinearProgressIndicator(
                    progress = { done.toFloat() / state.todos.size },
                    color = CfColors.brand,
                    trackColor = CfColors.border,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        items(state.todos) { todo ->
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                Text(TODO_MARKS[todo.status] ?: "☐", color = if (todo.status == "in_progress") CfColors.brand else CfColors.textSecondary)
                Text(
                    todo.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (todo.status == "done") CfColors.textSecondary else CfColors.text,
                )
            }
        }
        switchToPlan?.let { button -> item(key = "mode") { button() } }
    }
}

/** Änderungen aller Züge, neueste zuerst. */
@Composable
internal fun ChangesTab(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val changes = remember(state.items) { state.changes }
    if (changes.isEmpty()) {
        CfEmptyState(stringRes(R.string.agent_changes_empty), modifier, icon = Icons.Filled.Difference)
        return
    }
    val files = changes.flatMap { it.paths }.distinct().size
    LazyColumn(modifier, contentPadding = PaddingValues(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        item(key = "summary") {
            Text(stringRes(R.string.agent_changes_summary, files, changes.size), style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
        }
        items(changes, key = { it.id }) { item -> ChangesCard(item, state.running, onEvent) }
    }
}

/** Schalter für den automatischen Kontext, Vorschau des Mitgeschickten und Liste der Erwähnungen. */
@Composable
internal fun ContextTab(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier, contentPadding = PaddingValues(vertical = CfSpace.S)) {
        item(key = "switches") {
            CfGroup(title = stringRes(R.string.agent_context_auto)) {
                CONTEXT_PARTS.forEachIndexed { index, entry ->
                    if (index > 0) CfGroupDivider()
                    CfSwitchRow(
                        title = stringRes(entry.title),
                        subtitle = stringRes(entry.description),
                        checked = state.contextSettings.isOn(entry.part),
                        onCheckedChange = { onEvent(AgentUiEvent.SetContextPart(entry.part, it)) },
                    )
                }
            }
        }
        item(key = "preview-header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CfSectionHeader(stringRes(R.string.agent_context_preview), Modifier.weight(1f), count = state.contextPreview.size)
                if (state.contextLoading) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = CfColors.brand)
                } else {
                    CfIconButton(Icons.Filled.Refresh, stringRes(R.string.agent_context_refresh), { onEvent(AgentUiEvent.RefreshContextPreview) })
                }
            }
        }
        if (state.contextPreview.isEmpty() && !state.contextLoading) {
            item(key = "preview-empty") {
                Text(
                    stringRes(R.string.agent_context_preview_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(horizontal = CfSpace.L),
                )
            }
        }
        items(state.contextPreview, key = { it.part }) { section -> ContextPreviewRow(section) }
        item(key = "mentions") {
            CfSectionHeader(stringRes(R.string.agent_context_mentions))
            Text(
                stringRes(R.string.agent_mentions_hint),
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.L),
            )
        }
    }
}

@Composable
private fun ContextPreviewRow(section: AgentContextSectionUi) {
    var expanded by rememberSaveable(section.part) { mutableStateOf(false) }
    CfCard(Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.Xs), onClick = { expanded = !expanded }, contentPadding = PaddingValues(CfSpace.M)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                (if (expanded) "▾ " else "▸ ") + section.title,
                style = MaterialTheme.typography.titleSmall,
                color = CfColors.text,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Text(stringRes(R.string.agent_context_tokens, section.approxTokens), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        }
        if (expanded) DetailBox(section.body)
    }
}

private class ContextPartEntry(val part: AgentContextPart, @StringRes val title: Int, @StringRes val description: Int)

private val CONTEXT_PARTS = listOf(
    ContextPartEntry(AgentContextPart.CURRENT_FILE, R.string.agent_context_current_file, R.string.agent_context_current_file_desc),
    ContextPartEntry(AgentContextPart.OPEN_TABS, R.string.agent_context_open_tabs, R.string.agent_context_open_tabs_desc),
    ContextPartEntry(AgentContextPart.RELATED_FILES, R.string.agent_context_related, R.string.agent_context_related_desc),
    ContextPartEntry(AgentContextPart.PROJECT_FILES, R.string.agent_context_project, R.string.agent_context_project_desc),
    ContextPartEntry(AgentContextPart.PROBLEMS, R.string.agent_context_problems, R.string.agent_context_problems_desc),
    ContextPartEntry(AgentContextPart.GIT_STATUS, R.string.agent_context_git, R.string.agent_context_git_desc),
)

private val STATUS_MARKS = mapOf(
    ToolCallStatus.RUNNING to "…",
    ToolCallStatus.OK to "✓",
    ToolCallStatus.DENIED to "⊘",
    ToolCallStatus.ERROR to "✗",
)

private val DETAIL_MAX_HEIGHT = 240.dp

private val TODO_MARKS = mapOf("done" to "☑", "in_progress" to "▶")

private fun AgentContextSettings.isOn(part: AgentContextPart): Boolean = when (part) {
    AgentContextPart.CURRENT_FILE -> currentFile
    AgentContextPart.OPEN_TABS -> openTabs
    AgentContextPart.RELATED_FILES -> relatedFiles
    AgentContextPart.PROJECT_FILES -> projectFiles
    AgentContextPart.PROBLEMS -> problems
    AgentContextPart.GIT_STATUS -> gitStatus
}
