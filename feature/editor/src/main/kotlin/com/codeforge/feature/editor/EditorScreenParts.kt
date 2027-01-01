// Modul: :feature:editor
package com.codeforge.feature.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.KeyboardCommandKey
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.LspServerCapabilities
import com.codeforge.core.domain.model.LspServerState
import com.codeforge.core.domain.model.LspSessionInfo
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.TooltipIconButton
import com.codeforge.feature.editor.ui.isImageFilePath
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSize

// Bausteine des Editor-Bildschirms: Werkzeugleiste, Plugin-Menü, Gehe-zu-Zeile, LSP-Status und -Sitzungen, Leerzustand.


/** Menüeinträge für den Editor zuerst, danach alle übrigen registrierten Befehle (jeder Befehl bleibt erreichbar). */
internal fun buildPluginToolbarItems(
    commands: List<com.codeforge.core.domain.extension.PluginCommandInfo>,
    entries: List<com.codeforge.core.domain.extension.PluginMenuEntry>
): List<PluginToolbarItem> {
    val fromMenu = entries
        .filter { it.target == com.codeforge.core.domain.extension.PluginMenuTarget.EDITOR_MENU }
        .map { PluginToolbarItem(it.pluginId, it.commandId, it.title) }
    val shown = fromMenu.mapTo(HashSet()) { it.pluginId to it.commandId }
    val rest = commands.filter { (it.pluginId to it.commandId) !in shown }
        .map { PluginToolbarItem(it.pluginId, it.commandId, it.title) }
    return fromMenu + rest
}

@Composable
internal fun EditorToolbar(
    showBar: Boolean,
    actionsOpen: Boolean,
    onActionsOpenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    controller: EditorController?,
    activePath: String?,
    isLspConnected: Boolean,
    lspServerState: LspServerState,
    capabilities: LspServerCapabilities?,
    hasDiagnostics: Boolean,
    tabSize: Int,
    onFormat: () -> Unit,
    onGoToLine: () -> Unit,
    onSave: () -> Unit,
    onToggleSearch: () -> Unit,
    onShare: () -> Unit,
    onQuickFix: () -> Unit,
    onRefactor: () -> Unit,
    onOpenPalette: () -> Unit,
    onRename: () -> Unit,
    onOutline: () -> Unit,
    onDefinition: () -> Unit,
    onReferences: () -> Unit,
    onHover: () -> Unit,
    onTypeDefinition: () -> Unit,
    onImplementation: () -> Unit,
    onCallHierarchy: () -> Unit,
    onSignatureHelp: () -> Unit,
    onToggleLspSessions: () -> Unit,
    hasBreakpoints: Boolean,
    onBreakpoints: (() -> Unit)?,
    onOpenAiAssistant: () -> Unit,
    onOpenAiQuickActions: () -> Unit,
    pluginItems: List<PluginToolbarItem> = emptyList(),
    onPluginCommand: (PluginToolbarItem) -> Unit = {}
) {
    val isImage = activePath?.let { isImageFilePath(it) } == true
    val showLightbulb = EditorToolbarPolicy.showLightbulb(isLspConnected, capabilities?.codeActionProvider, hasDiagnostics, isImage)
    val pins = rememberToolbarPins()
    val inputs = EditorActionInputs(
        controller = controller, activePath = activePath, isLspConnected = isLspConnected, capabilities = capabilities,
        tabSize = tabSize, hasBreakpoints = hasBreakpoints, pluginItems = pluginItems,
        onFormat = onFormat, onGoToLine = onGoToLine, onSave = onSave, onToggleSearch = onToggleSearch, onShare = onShare,
        onQuickFix = onQuickFix, onRefactor = onRefactor, onRename = onRename, onOutline = onOutline,
        onDefinition = onDefinition, onReferences = onReferences, onHover = onHover, onTypeDefinition = onTypeDefinition,
        onImplementation = onImplementation, onCallHierarchy = onCallHierarchy, onSignatureHelp = onSignatureHelp,
        onBreakpoints = onBreakpoints,
        onOpenAiQuickActions = onOpenAiQuickActions, onPluginCommand = onPluginCommand,
    )
    val groups = editorActionGroups(inputs)
    // Selbst angeheftete Aktionen (lange drücken im Blatt) stehen zusätzlich fest in der Leiste.
    val pinnedActions = groups.flatMap { it.actions }.filter { it.id in pins.pinned }
    if (showBar) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Fest: Befehlspalette, Build-Stand, KI, Glühbirne (nur bei Meldungen), Sprachserver-Zustand.
            TooltipIconButton(onClick = onOpenPalette, label = stringRes(R.string.palette_open)) {
                Icon(Icons.Filled.KeyboardCommandKey, contentDescription = stringRes(R.string.palette_open))
            }
            com.codeforge.feature.editor.ui.BuildStatusIndicator()
            TooltipIconButton(onClick = onOpenAiAssistant, label = stringRes(R.string.ai_assistant_title)) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = stringRes(R.string.ai_assistant_title), tint = CfColors.brand)
            }
            if (showLightbulb) {
                TooltipIconButton(onClick = onQuickFix, label = stringRes(R.string.lsp_quick_fix)) {
                    Icon(Icons.Default.Lightbulb, contentDescription = stringRes(R.string.lsp_quick_fix), tint = CfColors.blueprint)
                }
            }
            LspStatusBadge(state = lspServerState, modifier = Modifier.padding(start = 8.dp, end = 4.dp), onClick = onToggleLspSessions)
            pinnedActions.forEach { action ->
                TooltipIconButton(onClick = action.onClick, enabled = action.enabled, label = action.label) {
                    Icon(action.icon, contentDescription = action.label, tint = action.tint ?: CfColors.textSecondary)
                }
            }
            Spacer(Modifier.weight(1f))
            TooltipIconButton(onClick = { controller?.undo() }, enabled = !isImage && (controller?.canUndoState ?: false), label = stringRes(R.string.editor_rueckgaengig)) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringRes(R.string.editor_rueckgaengig))
            }
            TooltipIconButton(onClick = { controller?.redo() }, enabled = !isImage && (controller?.canRedoState ?: false), label = stringRes(R.string.editor_wiederholen)) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringRes(R.string.editor_wiederholen))
            }
            TooltipIconButton(onClick = { onActionsOpenChange(true) }, label = stringRes(R.string.editor_more_actions)) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringRes(R.string.editor_more_actions))
            }
        }
    }
    if (actionsOpen) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val limit = stringRes(R.string.tools_pin_limit, EditorToolbarPolicy.MAX_PINNED)
        com.codeforge.feature.editor.ui.EditorActionsSheet(
            groups = groups,
            onDismiss = { onActionsOpenChange(false) },
            pinned = pins.pinned,
            pinHint = stringRes(R.string.editor_pin_hint, EditorToolbarPolicy.MAX_PINNED),
            onTogglePin = { id -> if (!pins.toggle(id)) android.widget.Toast.makeText(context, limit, android.widget.Toast.LENGTH_SHORT).show() },
        )
    }
}

internal const val DOUBLE_SHIFT_WINDOW_MS = 400L
internal const val TEXT_ACTION_COMMENT = "comment"
internal const val TEXT_ACTION_QUICK_FIX = "quick-fix"
internal const val TEXT_ACTION_FORMAT = "format"
internal const val TEXT_ACTION_RENAME = "rename"
internal const val TEXT_ACTION_DEFINITION = "definition"
internal const val TEXT_ACTION_MORE = "more"
internal const val TEXT_ACTION_AI = "ai"
internal const val TEXT_ACTION_BOOKMARK = "bookmark"

// Zusätzliche Schaltflächen im Kontextmenü des Editors (Long-Click/Auswahl). Häufige Aktionen als eigene
// Schaltfläche, seltenere gesammelt in der Gruppe „Code“ (Menü), damit die Leiste auf dem Telefon schmal bleibt.
@Composable
internal fun editorTextActions(hasComment: Boolean): List<EditorTextAction> {
    val comment = stringRes(R.string.editor_kommentar_umschalten)
    val quickFix = stringRes(R.string.lsp_quick_fix)
    val format = stringRes(R.string.editor_ta_format)
    val rename = stringRes(R.string.lsp_rename)
    val definition = stringRes(R.string.lsp_definition)
    val more = stringRes(R.string.editor_ta_more)
    val ai = stringRes(R.string.editor_ta_ai)
    val bookmark = stringRes(R.string.editor_bookmark_toggle)
    val code = stringRes(R.string.editor_ta_group_code)
    return remember(hasComment, comment, quickFix, format, rename, definition, more, ai, bookmark, code) {
        listOfNotNull(
            EditorTextAction(TEXT_ACTION_COMMENT, comment, com.codeforge.feature.editor.R.drawable.cf_ta_comment, needsEditable = true)
                .takeIf { hasComment },
            EditorTextAction(TEXT_ACTION_QUICK_FIX, quickFix, com.codeforge.feature.editor.R.drawable.cf_ta_quick_fix, needsEditable = true),
            EditorTextAction(TEXT_ACTION_DEFINITION, definition, com.codeforge.feature.editor.R.drawable.cf_ta_definition),
            EditorTextAction(TEXT_ACTION_AI, ai, com.codeforge.feature.editor.R.drawable.cf_ta_ai),
            EditorTextAction(TEXT_ACTION_MORE, more, com.codeforge.feature.editor.R.drawable.cf_ta_more),
            EditorTextAction(TEXT_ACTION_FORMAT, format, com.codeforge.feature.editor.R.drawable.cf_ta_format, needsEditable = true, group = code),
            EditorTextAction(TEXT_ACTION_RENAME, rename, com.codeforge.feature.editor.R.drawable.cf_ta_rename, needsEditable = true, group = code),
            EditorTextAction(TEXT_ACTION_BOOKMARK, bookmark, com.codeforge.feature.editor.R.drawable.cf_ta_bookmark, group = code),
        )
    }
}

@Composable
internal fun GoToLineDialog(lineCount: Int, onDismiss: () -> Unit, onGo: (line: Int) -> Unit) {
    var input by remember { mutableStateOf("") }
    val line = input.toIntOrNull()?.takeIf { it in 1..lineCount }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CfColors.panel,
        title = { Text(stringRes(R.string.editor_gehe_zu_zeile)) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.filter(Char::isDigit).take(7) },
                singleLine = true,
                label = { Text("1 – $lineCount") },
                isError = input.isNotEmpty() && line == null
            )
        },
        confirmButton = { TextButton(onClick = { line?.let(onGo) }, enabled = line != null) { Text(stringRes(R.string.editor_los)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringRes(R.string.common_abbrechen)) } }
    )
}

@Composable
internal fun LspStatusBadge(
    state: LspServerState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    if (state == LspServerState.STOPPED) return

    val (bgColor, textColor, textRes) = when (state) {
        LspServerState.RUNNING -> Triple(
            CfColors.brand.copy(alpha = 0.12f),
            CfColors.text,
            R.string.editor_lsp_status_running
        )
        LspServerState.STARTING -> Triple(
            CfColors.blueprint.copy(alpha = 0.12f),
            CfColors.blueprint,
            R.string.editor_lsp_status_starting
        )
        LspServerState.FAILED, LspServerState.ERROR -> Triple(
            CfColors.error.copy(alpha = 0.12f),
            CfColors.error,
            R.string.editor_lsp_status_failed
        )
        LspServerState.STOPPED -> Triple(
            CfColors.elevated,
            CfColors.textSecondary,
            R.string.editor_lsp_status_stopped
        )
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    ) {
        Text(
            text = stringRes(textRes),
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun LspSessionsDialog(
    sessions: List<LspSessionInfo>,
    onRestart: (String) -> Unit,
    onStop: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        // Volle Breite: Der Standard-Dialog ist zu schmal, Badges und Buttons brachen zeichenweise um.
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = onDismiss,
        title = { Text(stringRes(R.string.editor_lsp_sessions_title)) },
        text = {
            if (sessions.isEmpty()) {
                Text(stringRes(R.string.editor_lsp_no_sessions))
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(sessions, key = { it.sessionId }) { session ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = CfColors.panel),
                            border = BorderStroke(CfSize.Hairline, CfColors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = session.serverId,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LspStatusBadge(state = session.state)
                                if (session.isHeavyweight) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = CfColors.blueprint.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = stringRes(R.string.editor_lsp_heavyweight_tag),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CfColors.blueprint,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringRes(R.string.editor_lsp_open_docs_count, session.openDocumentCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CfColors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                                ) {
                                    TextButton(onClick = { onRestart(session.sessionId) }) {
                                        Text(stringRes(R.string.editor_lsp_restart), maxLines = 1, softWrap = false)
                                    }
                                    TextButton(onClick = { onStop(session.sessionId) }) {
                                        Text(stringRes(R.string.editor_lsp_stop), maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringRes(R.string.common_schliessen))
            }
        }
    )
}

@Composable
internal fun EditorEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Description,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = CfColors.textSecondary.copy(alpha = 0.5f)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringRes(R.string.editor_keine_datei_geoeffnet),
            style = MaterialTheme.typography.titleMedium,
            color = CfColors.text
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringRes(R.string.editor_hinweis_datei_oeffnen),
            style = MaterialTheme.typography.bodyMedium,
            color = CfColors.textSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
