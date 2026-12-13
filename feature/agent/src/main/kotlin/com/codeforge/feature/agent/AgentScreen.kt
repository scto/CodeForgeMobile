/**
 * Modul: :feature:agent
 * @author Thomas Schmid
 *
 * Panel des Agenten für den Drawer: Reiter Chat, Aktivität, Plan, Änderungen und Kontext, Berechtigungsmodus,
 * Freigabe-Karte und Eingabezeile.
 */
package com.codeforge.feature.agent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.domain.agent.AgentAttachment
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.libs.agent.PermissionMode
import com.codeforge.libs.agent.ToolRule
import com.codeforge.libs.mcp.McpStatus
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSegmentedControl
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/** Einstieg des Panels; [rootPath] ist der Projektstamm. */
@Composable
fun AgentRoute(
    rootPath: String,
    modifier: Modifier = Modifier,
    attachment: AgentAttachment? = null,
    onAttachmentConsumed: () -> Unit = {},
    viewModel: AgentViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    LaunchedEffect(viewModel) { viewModel.openUrl.collect { url -> runCatching { uriHandler.openUri(url) } } }
    LaunchedEffect(rootPath) { viewModel.onEvent(AgentUiEvent.Initialize(rootPath)) }
    LaunchedEffect(attachment) {
        if (attachment != null) {
            viewModel.onEvent(AgentUiEvent.Attach(attachment))
            onAttachmentConsumed()
        }
    }
    AgentScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}

/** Zustandsloses Panel (für Previews und Tests). */
@Composable
fun AgentScreen(
    state: AgentUiState,
    onEvent: (AgentUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // Beim Streamen mitscrollen: Länge der Liste und Textlänge des letzten Eintrags.
    val lastLength = (state.items.lastOrNull() as? AgentChatItem.Assistant)?.text?.length ?: 0
    LaunchedEffect(state.items.size, lastLength) {
        if (state.items.isNotEmpty()) listState.animateScrollToItem(state.items.lastIndex)
    }

    Column(modifier = modifier.fillMaxSize().background(CfColors.panel)) {
        Header(state, onEvent)
        state.keySetup?.let { setup ->
            AgentKeySetupView(setup, onEvent, Modifier.weight(1f))
            return@Column
        }
        AgentTabBar(state, onEvent)
        val body = Modifier.weight(1f).fillMaxWidth()
        when (state.tab) {
            AgentTab.CHAT -> ChatBody(state, onEvent, listState, body)
            AgentTab.ACTIVITY -> ActivityTab(state, body)
            AgentTab.PLAN -> PlanTab(state, onEvent, body)
            AgentTab.CHANGES -> ChangesTab(state, onEvent, body)
            AgentTab.CONTEXT -> ContextTab(state, onEvent, body)
        }
        state.untrustedContext?.let { summary ->
            CfCard(Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs)) {
                Text(stringRes(R.string.agent_context_untrusted, summary), style = MaterialTheme.typography.bodySmall, color = CfColors.text)
                CfSecondaryButton(stringRes(R.string.agent_context_trust), { onEvent(AgentUiEvent.TrustContext) }, Modifier.align(Alignment.End))
            }
        }
        state.pacingSeconds?.let { sec ->
            Text(
                stringRes(R.string.agent_pacing, sec),
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.M, vertical = 2.dp),
            )
        }
        state.pendingQuestion?.let { QuestionCard(it, onEvent) }
        state.pendingApproval?.let { ApprovalCard(it, onEvent) }
        if (state.tab == AgentTab.CHAT) {
            InputRow(state, onEvent)
            AgentInputFooter(state, onEvent)
        }
    }
    if (state.showConnections) ConnectionsDialog(state, onEvent)
    if (state.showTools) ToolsDialog(state, onEvent)
    state.skills?.let { AgentSkillsDialog(it, onEvent) }
}

@Composable
private fun ChatBody(
    state: AgentUiState,
    onEvent: (AgentUiEvent) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        if (state.items.isEmpty()) {
            AgentWelcome(state, onEvent, Modifier.weight(1f).fillMaxWidth())
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.items, key = { it.id }) { item -> ChatItem(item, running = state.running, onEvent = onEvent) }
            }
        }
        if (state.todos.isNotEmpty()) TodoStrip(state.todos)
    }
}

@Composable
private fun Header(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit) {
    CfPanelHeader(stringRes(R.string.agent_title)) {
        CfIconButton(
            Icons.Filled.Key,
            stringRes(R.string.agent_keys_title),
            { onEvent(AgentKeySetupEvent.Show(state.keySetup == null)) },
            active = state.keySetup != null,
        )
        CfIconButton(Icons.Filled.AutoAwesome, stringRes(R.string.agent_skills_title), { onEvent(AgentSkillsEvent.Show(true)) })
        CfIconButton(Icons.Filled.Tune, stringRes(R.string.agent_tools_title), { onEvent(AgentUiEvent.ShowTools(true)) })
        CfIconButton(Icons.Filled.Extension, stringRes(R.string.agent_connections_title), { onEvent(AgentUiEvent.ShowConnections(true)) })
        CfIconButton(Icons.Filled.Add, stringRes(R.string.agent_new_chat), { onEvent(AgentUiEvent.NewChat) }, enabled = !state.running)
    }
    CfSegmentedControl(
        options = listOf(
            stringRes(R.string.agent_mode_ask),
            stringRes(R.string.agent_mode_auto),
            stringRes(R.string.agent_mode_plan),
        ),
        selected = MODES.indexOf(state.mode).coerceAtLeast(0),
        onSelect = { onEvent(AgentUiEvent.ModeChanged(MODES[it])) },
        fillWidth = true,
        modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.S),
    )
}

private val MODES = listOf(PermissionMode.ASK_EACH, PermissionMode.AUTO_ACCEPT, PermissionMode.PLAN_ONLY)

@Composable
private fun ChatItem(item: AgentChatItem, running: Boolean, onEvent: (AgentUiEvent) -> Unit) {
    when (item) {
        is AgentChatItem.User -> Text(
            item.text,
            style = MaterialTheme.typography.bodyMedium,
            color = CfColors.text,
            modifier = Modifier
                .fillMaxWidth()
                .background(CfColors.brand.copy(alpha = USER_BUBBLE_ALPHA), MaterialTheme.shapes.medium)
                .padding(CfSpace.M),
        )

        is AgentChatItem.Assistant -> Text(item.text, style = MaterialTheme.typography.bodyMedium, color = CfColors.text, modifier = Modifier.fillMaxWidth())

        is AgentChatItem.ToolCall -> CfCard(contentPadding = PaddingValues(CfSpace.M)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.status == ToolCallStatus.RUNNING) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = CfColors.brand)
                    } else {
                        Text(
                            when (item.status) {
                                ToolCallStatus.OK -> "✓"
                                ToolCallStatus.DENIED -> "⊘"
                                else -> "✗"
                            },
                            color = if (item.status == ToolCallStatus.OK) CfColors.success else CfColors.error,
                        )
                    }
                    Text(item.summary, style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = CfColors.text)
                }
                if (item.status == ToolCallStatus.ERROR || item.status == ToolCallStatus.DENIED) {
                    Text(item.detail, style = MaterialTheme.typography.bodySmall, color = CfColors.error)
                }
            }
        }

        is AgentChatItem.Notice -> Text(
            item.text,
            style = MaterialTheme.typography.bodySmall,
            color = if (item.isError) CfColors.error else CfColors.textSecondary,
        )

        is AgentChatItem.Changes -> ChangesCard(item, running, onEvent, maxFiles = MAX_LISTED_PATHS)
    }
}

/** Dateiänderungen eines Zuges mit Diffs, Sprung in den Editor und „Rückgängig“; [maxFiles] begrenzt die Liste. */
@Composable
internal fun ChangesCard(
    item: AgentChatItem.Changes,
    running: Boolean,
    onEvent: (AgentUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    maxFiles: Int = Int.MAX_VALUE,
) {
    CfCard(modifier, contentPadding = PaddingValues(CfSpace.M)) {
        Column {
            Text(stringRes(R.string.agent_changes_title, item.paths.size), style = MaterialTheme.typography.titleSmall, color = CfColors.text)
            item.files.take(maxFiles).forEach { file -> ChangedFileRow(file, onOpen = { onEvent(AgentUiEvent.OpenFile(file.path)) }) }
            if (item.files.size > maxFiles) Text("… +${item.files.size - maxFiles}", style = MaterialTheme.typography.bodySmall)
            if (item.reverted) {
                CfBadge(stringRes(R.string.agent_reverted), CfColors.success, Modifier.padding(top = CfSpace.S))
            } else {
                CfSecondaryButton(stringRes(R.string.agent_revert), { onEvent(AgentUiEvent.Revert(item.turnId)) }, Modifier.padding(top = CfSpace.S), enabled = !running)
            }
        }
    }
}

@Composable
private fun ChangedFileRow(file: ChangedFile, onOpen: () -> Unit) {
    var expanded by rememberSaveable(file.path) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                (if (expanded) "▾ " else "▸ ") + file.path,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f).clickable(enabled = file.diff.isNotEmpty()) { expanded = !expanded }.padding(vertical = 2.dp),
            )
            CfIconButton(Icons.AutoMirrored.Filled.OpenInNew, stringRes(R.string.agent_open_file), onOpen)
        }
        if (expanded) DiffView(file.diff)
    }
}

/** Unified-Diff mit farbigen Plus-/Minus-Zeilen, waagerecht scrollbar und in der Höhe begrenzt. */
@Composable
internal fun DiffView(diff: String, modifier: Modifier = Modifier) {
    val added = CfColors.success
    val removed = CfColors.error
    val hunk = CfColors.blueprint
    val text = remember(diff, added, removed, hunk) {
        buildAnnotatedString {
            diff.lines().forEachIndexed { i, line ->
                if (i > 0) append('\n')
                val color = when {
                    line.startsWith("@@") -> hunk
                    line.startsWith("+") -> added
                    line.startsWith("-") -> removed
                    else -> null
                }
                if (color != null) withStyle(SpanStyle(color = color)) { append(line) } else append(line)
            }
        }
    }
    Text(
        text,
        fontFamily = FontFamily.Monospace,
        fontSize = 11.sp,
        softWrap = false,
        color = CfColors.text,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .background(CfColors.canvas, MaterialTheme.shapes.small)
            .padding(CfSpace.S)
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState()),
    )
}

@Composable
private fun TodoStrip(todos: List<AgentTodo>) {
    Column(Modifier.fillMaxWidth().padding(horizontal = CfSpace.M, vertical = CfSpace.Xs)) {
        todos.forEach {
            val mark = when (it.status) {
                "done" -> "☑"
                "in_progress" -> "▶"
                else -> "☐"
            }
            Text("$mark ${it.content}", style = MaterialTheme.typography.bodySmall, color = if (it.status == "done") CfColors.textSecondary else CfColors.text)
        }
    }
}

@Composable
private fun ApprovalCard(approval: PendingApproval, onEvent: (AgentUiEvent) -> Unit) {
    CfCard(Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs)) {
        Text(stringRes(R.string.agent_approval_title), style = MaterialTheme.typography.titleSmall, color = CfColors.rating)
        Text(approval.summary, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = CfColors.text)
        approval.preview?.let { DiffView(it, Modifier.padding(top = 6.dp)) }
        Row(
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S, Alignment.End),
            modifier = Modifier.fillMaxWidth().padding(top = CfSpace.S),
        ) {
            CfSecondaryButton(stringRes(R.string.agent_deny), { onEvent(AgentUiEvent.Decide(false)) })
            CfPrimaryButton(stringRes(R.string.agent_approve), { onEvent(AgentUiEvent.Decide(true)) })
        }
        TextButton(onClick = { onEvent(AgentUiEvent.Decide(allow = true, always = true)) }, modifier = Modifier.align(Alignment.End)) {
            Text(stringRes(R.string.agent_approve_always), style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
        }
    }
}

@Composable
private fun QuestionCard(question: PendingQuestion, onEvent: (AgentUiEvent) -> Unit) {
    var own by rememberSaveable(question) { mutableStateOf("") }
    CfCard(Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(question.question, style = MaterialTheme.typography.bodyMedium, color = CfColors.text)
            question.options.forEach { option ->
                CfSecondaryButton(option, { onEvent(AgentUiEvent.AnswerQuestion(option)) }, Modifier.fillMaxWidth())
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = own,
                    onValueChange = { own = it },
                    placeholder = { Text(stringRes(R.string.agent_question_own)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f),
                )
                CfIconButton(Icons.Filled.Send, stringRes(R.string.agent_send), { onEvent(AgentUiEvent.AnswerQuestion(own)) }, enabled = own.isNotBlank())
            }
            TextButton(onClick = { onEvent(AgentUiEvent.AnswerQuestion(null)) }, modifier = Modifier.align(Alignment.End)) {
                Text(stringRes(R.string.agent_question_skip))
            }
        }
    }
}

@Composable
private fun InputRow(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit) {
    if (state.attachments.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            state.attachments.forEachIndexed { index, att ->
                androidx.compose.material3.InputChip(
                    selected = false,
                    onClick = { onEvent(AgentUiEvent.RemoveAttachment(index)) },
                    label = { Text(att.label, maxLines = 1) },
                    trailingIcon = {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringRes(R.string.agent_attachment_remove),
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }
    }
    if (state.mentionSuggestions.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.M),
            horizontalArrangement = Arrangement.spacedBy(CfSpace.Xs),
        ) {
            state.mentionSuggestions.forEach { mention ->
                CfChip(mention, selected = false, onClick = { onEvent(AgentUiEvent.PickMention(mention)) })
            }
        }
    }
    HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    Row(
        modifier = Modifier.fillMaxWidth().imePadding().padding(horizontal = CfSpace.M, vertical = CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CfSpace.Xs),
    ) {
        OutlinedTextField(
            value = state.input,
            onValueChange = { onEvent(AgentUiEvent.InputChanged(it)) },
            placeholder = { Text(stringRes(R.string.agent_input_hint)) },
            enabled = !state.running,
            maxLines = 5,
            shape = MaterialTheme.shapes.small,
            textStyle = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (state.running) {
            CfIconButton(Icons.Filled.Stop, stringRes(R.string.agent_stop), { onEvent(AgentUiEvent.Stop) }, active = true)
        } else {
            CfIconButton(Icons.Filled.Send, stringRes(R.string.agent_send), { onEvent(AgentUiEvent.Send) }, enabled = state.input.isNotBlank(), active = state.input.isNotBlank())
        }
    }
}

private val RULES = listOf(null, ToolRule.ALLOW, ToolRule.ASK, ToolRule.DENY)

@Composable
private fun ToolsDialog(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit) {
    CfDialog(
        title = stringRes(R.string.agent_tools_title),
        confirmLabel = stringRes(R.string.agent_close),
        onConfirm = { onEvent(AgentUiEvent.ShowTools(false)) },
        onDismiss = { onEvent(AgentUiEvent.ShowTools(false)) },
    ) {
        val labels = listOf(
            stringRes(R.string.agent_tool_rule_default),
            stringRes(R.string.agent_tool_rule_allow),
            stringRes(R.string.agent_tool_rule_ask),
            stringRes(R.string.agent_tool_rule_deny),
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            item(key = "scope") { AgentScopeCards(state, onEvent) }
            item {
                Text(stringRes(R.string.agent_tools_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                Text(
                    stringRes(R.string.agent_mentions_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(top = CfSpace.Xs),
                )
            }
            if (state.tools.isEmpty()) {
                item { Text(stringRes(R.string.agent_tools_empty), style = MaterialTheme.typography.bodySmall, color = CfColors.text) }
            }
            state.tools.groupBy { it.changes }.forEach { (changes, tools) ->
                item(key = "h-$changes") {
                    Text(
                        stringRes(if (changes) R.string.agent_tools_section_change else R.string.agent_tools_section_read).uppercase() +
                            "  ·  " + tools.size,
                        style = MaterialTheme.typography.labelSmall,
                        color = CfColors.textSecondary,
                        modifier = Modifier.padding(top = CfSpace.S),
                    )
                }
                items(tools, key = { it.name }) { tool -> ToolRuleRow(tool, state.toolRules[tool.name], labels, state.mode, onEvent) }
            }
        }
    }
}

@Composable
private fun ToolRuleRow(tool: AgentToolUi, rule: ToolRule?, labels: List<String>, mode: PermissionMode, onEvent: (AgentUiEvent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                tool.name,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = FontFamily.Monospace,
                color = CfColors.text,
                modifier = Modifier.weight(1f),
            )
            EffectiveRuleBadge(tool, mode, rule)
        }
        Text(tool.description, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, maxLines = 2)
        CfSegmentedControl(
            options = labels,
            selected = RULES.indexOf(rule).coerceAtLeast(0),
            onSelect = { onEvent(AgentUiEvent.SetToolRule(tool.name, RULES[it])) },
            fillWidth = true,
        )
    }
}

private const val MAX_LISTED_PATHS = 8
private const val USER_BUBBLE_ALPHA = 0.14f

@Composable
private fun ConnectionsDialog(state: AgentUiState, onEvent: (AgentUiEvent) -> Unit) {
    var target by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var token by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { onEvent(AgentUiEvent.ShowConnections(false)) },
        containerColor = CfColors.panel,
        title = { Text(stringRes(R.string.agent_connections_title)) },
        confirmButton = { TextButton(onClick = { onEvent(AgentUiEvent.ShowConnections(false)) }) { Text(stringRes(R.string.agent_close)) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringRes(R.string.agent_connections_hint), style = MaterialTheme.typography.bodySmall)
                if (state.mcpServers.isEmpty()) {
                    Text(stringRes(R.string.agent_connections_empty), style = MaterialTheme.typography.bodySmall)
                }
                state.mcpServers.forEach { server -> McpServerRow(server, onEvent) }
                McpHostCard(state.mcpHost, onEvent)
                Text(stringRes(R.string.agent_connections_add), style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(target, { target = it }, label = { Text(stringRes(R.string.agent_connections_target)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(name, { name = it }, label = { Text(stringRes(R.string.agent_connections_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(token, { token = it }, label = { Text(stringRes(R.string.agent_connections_token)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(
                    enabled = target.isNotBlank(),
                    onClick = {
                        onEvent(AgentUiEvent.AddMcpServer(target, name, token))
                        target = ""
                        name = ""
                        token = ""
                    },
                ) { Text(stringRes(R.string.agent_connections_add_button)) }
            }
        },
    )
}

@Composable
private fun McpServerRow(server: McpServerUi, onEvent: (AgentUiEvent) -> Unit) {
    CfCard(contentPadding = PaddingValues(CfSpace.M)) {
        Column {
            Text(server.name + if (server.fromProject) " · .mcp.json" else "", style = MaterialTheme.typography.labelLarge)
            Text(server.target, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            val status = when (server.status) {
                McpStatus.READY -> stringRes(R.string.agent_mcp_ready, server.toolCount)
                McpStatus.CONNECTING -> stringRes(R.string.agent_mcp_connecting)
                McpStatus.DISABLED -> stringRes(R.string.agent_mcp_disabled)
                McpStatus.NEEDS_TRUST -> stringRes(R.string.agent_mcp_needs_trust)
                McpStatus.NEEDS_AUTH -> stringRes(R.string.agent_mcp_needs_auth)
                McpStatus.FAILED -> stringRes(R.string.agent_mcp_failed, server.message.orEmpty())
            }
            Text(
                status,
                style = MaterialTheme.typography.bodySmall,
                color = if (server.status == McpStatus.FAILED) CfColors.error else CfColors.textSecondary,
            )
            Row {
                if (server.status == McpStatus.NEEDS_TRUST) {
                    TextButton(onClick = { onEvent(AgentUiEvent.TrustMcpServer(server.name)) }) { Text(stringRes(R.string.agent_mcp_trust)) }
                }
                if (server.status == McpStatus.FAILED) {
                    TextButton(onClick = { onEvent(AgentUiEvent.ReconnectMcpServer(server.name)) }) { Text(stringRes(R.string.agent_mcp_reconnect)) }
                }
                if (server.needsAuth) {
                    TextButton(onClick = { onEvent(AgentUiEvent.SignInMcpServer(server.name)) }) { Text(stringRes(R.string.agent_mcp_sign_in)) }
                }
                if (server.signedIn) {
                    TextButton(onClick = { onEvent(AgentUiEvent.SignOutMcpServer(server.name)) }) { Text(stringRes(R.string.agent_mcp_sign_out)) }
                }
                if (!server.fromProject) {
                    TextButton(onClick = { onEvent(AgentUiEvent.ToggleMcpServer(server.name)) }) {
                        Text(stringRes(if (server.status == McpStatus.DISABLED) R.string.agent_mcp_enable else R.string.agent_mcp_disable))
                    }
                    TextButton(onClick = { onEvent(AgentUiEvent.RemoveMcpServer(server.name)) }) { Text(stringRes(R.string.agent_mcp_remove)) }
                }
            }
        }
    }
}

@Composable
private fun McpHostCard(host: McpHostUi, onEvent: (AgentUiEvent) -> Unit) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    CfCard(contentPadding = PaddingValues(CfSpace.M)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringRes(R.string.agent_host_title), style = MaterialTheme.typography.labelLarge)
                    Text(stringRes(R.string.agent_host_desc), style = MaterialTheme.typography.bodySmall)
                }
                androidx.compose.material3.Switch(checked = host.enabled, onCheckedChange = { onEvent(AgentUiEvent.ToggleMcpHost(it)) })
            }
            host.error?.let { Text(stringRes(R.string.agent_host_error, it), style = MaterialTheme.typography.bodySmall, color = CfColors.error) }
            if (host.running) {
                val config = McpHostConfig.json(host.url, host.token)
                Text(host.url, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                Text(stringRes(R.string.agent_host_approval_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(config)) }) {
                    Text(stringRes(R.string.agent_host_copy_config))
                }
            }
        }
    }
}

/** Konfiguration für externe Agenten (Format der `.mcp.json` von Claude Code/Cursor). */
internal object McpHostConfig {
    /** JSON-Schnipsel mit [url] und [token]. */
    fun json(url: String, token: String): String =
        "{\n  \"mcpServers\": {\n    \"codeforge\": {\n      \"type\": \"http\",\n      \"url\": \"$url\",\n" +
            "      \"headers\": { \"Authorization\": \"Bearer $token\" }\n    }\n  }\n}"
}
