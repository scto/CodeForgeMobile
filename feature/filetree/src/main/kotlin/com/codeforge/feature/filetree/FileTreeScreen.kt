/**
 * Modul: :feature:filetree
 * @author Thomas Schmid
 */
package com.codeforge.feature.filetree

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.codeforge.core.ui.rememberTextClipboard
import com.codeforge.ui3.CfSpace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.NoteAdd
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.designsystem.ThemedFileIcon
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.TooltipIconButton
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import java.io.File
import java.util.Locale
import kotlinx.coroutines.flow.collectLatest
import com.codeforge.ui3.CfListRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Route des Dateibaums. */
@Composable
fun FileTreeRoute(
    modifier: Modifier = Modifier,
    rootPath: String,
    onOpenFile: (path: String) -> Unit,
    onOpenApkAnalyzer: (path: String) -> Unit = {},
    onScanHardcodedStrings: (path: String) -> Unit = {},
    /** `null` blendet „Nach Compose umwandeln“ aus (X2C abgeschaltet). */
    onConvertLayoutToCompose: ((path: String) -> Unit)? = null,
    /** `null` blendet „Öffnen mit …“ aus. */
    onOpenWith: ((path: String) -> Unit)? = null,
    viewModel: FileTreeViewModel = hiltViewModel()
) {
    LaunchedEffect(rootPath) { viewModel.initialize(rootPath) }

    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val textClipboard = rememberTextClipboard()

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                is FileTreeUiEffect.FileOpenedInEditor -> onOpenFile(effect.path)
                is FileTreeUiEffect.OpenApkAnalyzer -> onOpenApkAnalyzer(effect.path)
                is FileTreeUiEffect.ScanHardcodedStrings -> onScanHardcodedStrings(effect.path)
                is FileTreeUiEffect.OpenWith -> onOpenWith?.invoke(effect.path)
                is FileTreeUiEffect.ConvertLayoutToCompose -> onConvertLayoutToCompose?.invoke(effect.path)
                is FileTreeUiEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message)
                is FileTreeUiEffect.CopyText -> textClipboard.copy(effect.text)
            }
        }
    }

    FileTreeScreen(
        modifier = modifier,
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
        canConvertLayout = onConvertLayoutToCompose != null,
        canOpenWith = onOpenWith != null
    )
}

@Composable
private fun FileTreeScreen(
    modifier: Modifier = Modifier,
    uiState: FileTreeUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (FileTreeUiEvent) -> Unit,
    canConvertLayout: Boolean = true,
    canOpenWith: Boolean = false
) {
    Column(modifier = modifier.fillMaxSize()) {
        // UI3-Kopf: Projektname, Neu-Datei/-Ordner/Aktualisieren als Kacheln, Werkzeuge und Optionen als Menüs
        CfPanelHeader(uiState.rootPath.substringAfterLast('/').ifBlank { Res.string(R.string.common_projekt) }) {
            CfIconButton(Icons.AutoMirrored.Filled.NoteAdd, stringRes(R.string.filetree_neue_datei), { onEvent(FileTreeUiEvent.CreateFileClicked) })
            CfIconButton(Icons.Filled.CreateNewFolder, stringRes(R.string.filetree_neuer_ordner), { onEvent(FileTreeUiEvent.CreateDirectoryClicked) })
            CfIconButton(Icons.Filled.Refresh, stringRes(R.string.common_aktualisieren), { onEvent(FileTreeUiEvent.Refresh) })
            FileTreeToolsMenu(tools = uiState.tools, onEvent = onEvent)
            FileTreeOptionsMenu(options = uiState.options, onEvent = onEvent)
        }

        uiState.clipboard?.let { clip -> FileTreeClipboardBar(clip, onEvent) }

        if (uiState.rootPath.isNotBlank()) {
            // Unter horizontalScroll ist die Breite unbegrenzt: ein Kind mit weight(1f) bekommt dort
            // Breite 0 (Text unsichtbar, nur Icons sichtbar). Deshalb: Zeilen ohne weight, mindestens
            // so breit wie der sichtbare Bereich (viewportWidth), längere Namen scrollen horizontal.
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val viewportWidth = maxWidth
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(rememberScrollState())
                ) {
                    items(items = uiState.entries, key = { it.key }) { entry ->
                        FileTreeNodeRow(
                            entry = entry,
                            gitStatus = uiState.gitStatus,
                            onToggle = { onEvent(FileTreeUiEvent.ToggleExpanded(entry.key)) },
                            onOpenFile = { onEvent(FileTreeUiEvent.FileOpened(it)) },
                            onContextMenu = { path, isDir ->
                                onEvent(FileTreeUiEvent.ContextMenuRequested(path, isDir))
                            },
                            modifier = Modifier.widthIn(min = viewportWidth)
                        )
                    }
                }
            }
        }

        SnackbarHost(snackbarHostState)
    }

    uiState.contextTarget?.let { target ->
        FileTreeContextMenuDialog(
            target = target,
            onProperties = { onEvent(FileTreeUiEvent.PropertiesClicked) },
            onRename = { onEvent(FileTreeUiEvent.RenameClicked) },
            onDelete = { onEvent(FileTreeUiEvent.DeleteClicked) },
            onAnalyzeApk = { onEvent(FileTreeUiEvent.AnalyzeApkClicked) },
            onScanHardcodedStrings = { onEvent(FileTreeUiEvent.ScanHardcodedStringsClicked) },
            onConvertLayoutToCompose = if (canConvertLayout) {
                { onEvent(FileTreeUiEvent.ConvertLayoutToComposeClicked) }
            } else {
                null
            },
            onOpenWith = if (canOpenWith && !target.isDirectory) {
                { onEvent(FileTreeUiEvent.OpenWithClicked) }
            } else {
                null
            },
            pluginEntries = uiState.pluginMenuEntries,
            onPluginEntry = { onEvent(FileTreeUiEvent.RunPluginEntry(it.pluginId, it.commandId)) },
            workspaceActions = workspaceActionsFor(target, uiState).map { (label, id) -> label to { onEvent(FileTreeUiEvent.WorkspaceAction(id)) } },
            gitContext = uiState.contextGit,
            onGitAction = { onEvent(FileTreeUiEvent.GitAction(it)) },
            canPaste = uiState.clipboard != null,
            onClip = { onEvent(FileTreeUiEvent.Clip(it)) },
            onDismiss = { onEvent(FileTreeUiEvent.DismissContextMenu) }
        )
    }

    uiState.toolDialog?.let { dialog -> FileTreeToolDialog(dialog = dialog, onEvent = onEvent) }

    uiState.propertiesTarget?.let { properties ->
        FileTreePropertiesDialog(
            properties = properties,
            onDismiss = { onEvent(FileTreeUiEvent.DismissProperties) }
        )
    }

    uiState.deleteConfirmTarget?.let { target ->
        FileTreeDeleteConfirmDialog(
            target = target,
            onConfirm = { onEvent(FileTreeUiEvent.ConfirmDelete) },
            onDismiss = { onEvent(FileTreeUiEvent.CancelDelete) }
        )
    }

    uiState.renamePlan?.let { state ->
        RenamePlanDialog(
            state = state,
            onAdjust = { onEvent(FileTreeUiEvent.ConfirmRenamePlan(adjustReferences = true)) },
            onRenameOnly = { onEvent(FileTreeUiEvent.ConfirmRenamePlan(adjustReferences = false)) },
            onDismiss = { onEvent(FileTreeUiEvent.CancelRenamePlan) }
        )
    }

    if (uiState.isPlanningRename) {
        RenamePlanningDialog()
    }

    uiState.pendingAction?.let { action ->
        FileTreeNameDialog(
            action = action,
            onConfirm = { name -> onEvent(FileTreeUiEvent.ActionConfirmed(name)) },
            onDismiss = { onEvent(FileTreeUiEvent.ActionCancelled) }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
/** Farbe des Namens nach Git-Status: Konflikt rot, geändert amber, neu/hinzugefügt grün; Ordner mit Änderungen amber. */
@Composable
private fun gitNameColor(path: String, isDirectory: Boolean, status: FileTreeGitStatus): Color {
    val status0 = status.files[path]
    return when {
        status0 == com.codeforge.core.domain.model.GitFileStatus.CONFLICTING -> CfColors.error
        status0 == com.codeforge.core.domain.model.GitFileStatus.MODIFIED -> CfColors.rating
        status0 == com.codeforge.core.domain.model.GitFileStatus.ADDED ||
            status0 == com.codeforge.core.domain.model.GitFileStatus.UNTRACKED -> CfColors.success
        isDirectory && path in status.dirsWithChanges -> CfColors.rating
        else -> Color.Unspecified
    }
}

@Composable
private fun FileTreeNodeRow(
    entry: FileTreeEntry,
    gitStatus: FileTreeGitStatus,
    onToggle: () -> Unit,
    onOpenFile: (String) -> Unit,
    onContextMenu: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val file = remember(entry.path) { File(entry.path) }
    val isDirectory = entry.isDirectory
    val isExpandable = entry.expandable
    val isExpanded = entry.expanded
    val outlineVariant = CfColors.border
    val indentWidth = 16.dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {
                    if (isExpandable) onToggle() else onOpenFile(file.absolutePath)
                },
                onLongClick = {
                    if (entry.isReal) onContextMenu(file.absolutePath, isDirectory)
                }
            )
            .heightIn(min = 40.dp)
            .padding(vertical = 2.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Theme-adaptive durchgehende Einrückungslinien
        if (entry.depth > 0) {
            Box(
                modifier = Modifier
                    .width(indentWidth * entry.depth)
                    .height(40.dp)
                    .drawBehind {
                        val strokePx = 1.dp.toPx()
                        val stepPx = indentWidth.toPx()
                        for (i in 0 until entry.depth) {
                            val lineX = (i * stepPx) + (stepPx / 2f)
                            drawLine(
                                color = outlineVariant,
                                start = Offset(lineX, 0f),
                                end = Offset(lineX, size.height),
                                strokeWidth = strokePx
                            )
                        }
                    }
            )
        }

        // Expand/Collapse Chevron für Ordner, Spacer für Dateien
        if (isExpandable) {
            IconButton(
                onClick = onToggle,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Default.KeyboardArrowDown
                    } else {
                        Icons.AutoMirrored.Filled.KeyboardArrowRight
                    },
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = CfColors.textSecondary
                )
            }
        } else {
            Spacer(modifier = Modifier.size(24.dp))
        }

        // Datei- oder Ordner-Icon
        val icon = when {
            isDirectory && isExpanded -> Icons.Default.FolderOpen
            isDirectory -> Icons.Default.Folder
            else -> getFileIcon(file.name)
        }
        val iconTint = if (isDirectory) {
            CfColors.brand
        } else {
            getFileIconTint(file.name, CfColors.textSecondary)
        }

        if (entry.kind == FileTreeEntryKind.MODULE || entry.kind == FileTreeEntryKind.GROUP) {
            Icon(
                imageVector = if (entry.kind == FileTreeEntryKind.MODULE) Icons.Default.Inventory2 else Icons.Default.FolderSpecial,
                contentDescription = null,
                modifier = Modifier.padding(start = 2.dp, end = 8.dp).size(20.dp),
                tint = CfColors.brand
            )
        } else {
            ThemedFileIcon(
                fileName = file.name,
                isDirectory = isDirectory,
                isExpanded = isExpanded,
                modifier = Modifier
                    .padding(start = 2.dp, end = 8.dp)
                    .size(20.dp)
            ) { iconModifier ->
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = iconModifier,
                    tint = iconTint
                )
            }
        }

        // 2-zeilige Dateiinfo: Zeile 1 Name, Zeile 2 Größe & Änderungsdatum
        Column {
            Text(
                text = entry.group?.let { groupLabel(it) } ?: entry.label +
                    (entry.detail?.let { " $it" } ?: ""),
                color = if (entry.isReal) gitNameColor(file.absolutePath, isDirectory, gitStatus) else Color.Unspecified,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isExpandable) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.isReal) {
                Text(
                    text = FileTreeFormatters.formatSubtitle(file, isDirectory),
                    style = MaterialTheme.typography.labelSmall,
                    color = CfColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun groupLabel(group: FileTreeGroup): String = when (group) {
    FileTreeGroup.MANIFESTS -> stringRes(R.string.filetree_gruppe_manifests)
    FileTreeGroup.SOURCES -> stringRes(R.string.filetree_gruppe_quellen)
    FileTreeGroup.RESOURCES -> stringRes(R.string.filetree_gruppe_res)
    FileTreeGroup.ASSETS -> stringRes(R.string.filetree_gruppe_assets)
    FileTreeGroup.OTHER -> stringRes(R.string.filetree_gruppe_weitere)
    FileTreeGroup.GRADLE_SCRIPTS -> stringRes(R.string.filetree_gruppe_gradle)
    FileTreeGroup.PROJECT_FILES -> stringRes(R.string.filetree_gruppe_projektdateien)
}

/** PT-Menü (Plugin-Tools): listet die Werkzeuge aller aktivierten Plugins. */
@Composable
private fun FileTreeToolsMenu(tools: List<FileTreeTool>, onEvent: (FileTreeUiEvent) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(onClick = { open = true }, label = stringRes(R.string.filetree_tools)) {
            Text("PT", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = CfColors.brand)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (tools.isEmpty()) {
                DropdownMenuItem(text = { Text(stringRes(R.string.filetree_tools_leer)) }, enabled = false, onClick = {})
            }
            tools.forEach { item ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(item.tool.label)
                            if (item.tool.description.isNotBlank()) {
                                Text(
                                    item.tool.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CfColors.textSecondary
                                )
                            }
                        }
                    },
                    leadingIcon = { Icon(Icons.Filled.Extension, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    onClick = {
                        open = false
                        onEvent(FileTreeUiEvent.ToolClicked(item.pluginId, item.tool.id))
                    }
                )
            }
        }
    }
}

/** Textfeld oder – bei `options` – Dropdown (plus optionalem Textfeld) für die Eingabe eines PT-Werkzeugs. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ToolPromptFields(prompt: com.codeforge.core.domain.extension.ToolPrompt, input: String, onChange: (String) -> Unit) {
    if (!prompt.hasOptions) {
        OutlinedTextField(
            value = input,
            onValueChange = onChange,
            label = { Text(prompt.label) },
            placeholder = if (prompt.hint.isNotBlank()) ({ Text(prompt.hint) }) else null,
            singleLine = true
        )
        return
    }
    var expanded by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val selected = prompt.optionOf(input)
    val selectedLabel = prompt.options.firstOrNull { it.value == selected }?.label ?: selected
    androidx.compose.material3.ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(prompt.label) },
            trailingIcon = { androidx.compose.material3.ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(androidx.compose.material3.ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            prompt.options.forEach { option ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        expanded = false
                        onChange(prompt.compose(option.value, prompt.textOf(input)))
                    }
                )
            }
        }
    }
    if (prompt.textLabel.isNotBlank()) {
        OutlinedTextField(
            value = prompt.textOf(input),
            onValueChange = { onChange(prompt.compose(selected, it)) },
            label = { Text(prompt.textLabel) },
            placeholder = if (prompt.textHint.isNotBlank()) ({ Text(prompt.textHint) }) else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FileTreeToolDialog(dialog: ToolDialogState, onEvent: (FileTreeUiEvent) -> Unit) {
    val dismiss = { onEvent(FileTreeUiEvent.ToolDialogDismissed) }
    when (dialog) {
        is ToolDialogState.Form -> AlertDialog(
            onDismissRequest = dismiss,
            containerColor = CfColors.panel,
            title = { Text(dialog.item.tool.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    dialog.item.tool.confirm?.let { Text(it) }
                    dialog.item.tool.prompt?.let { prompt ->
                        ToolPromptFields(prompt, dialog.input) { onEvent(FileTreeUiEvent.ToolInputChanged(it)) }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onEvent(FileTreeUiEvent.ToolFormConfirmed) },
                    enabled = dialog.item.tool.prompt == null || dialog.input.isNotBlank()
                ) { Text(stringRes(R.string.filetree_tool_start)) }
            },
            dismissButton = { TextButton(onClick = dismiss) { Text(stringRes(R.string.common_abbrechen)) } }
        )

        is ToolDialogState.Install -> CfDialog(
            title = stringRes(R.string.filetree_tool_installieren_titel),
            confirmLabel = stringRes(R.string.filetree_tool_installieren),
            onConfirm = { onEvent(FileTreeUiEvent.ToolInstallConfirmed) },
            onDismiss = dismiss,
            dismissLabel = stringRes(R.string.common_abbrechen),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringRes(R.string.filetree_tool_installieren_text, dialog.item.tool.label))
                dialog.missing.forEach { r ->
                    Text("• ${r.manager.id}: ${r.name}", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                }
            }
        }

        is ToolDialogState.Running -> {
            val scroll = rememberScrollState()
            LaunchedEffect(dialog.lines.size) { scroll.animateScrollTo(scroll.maxValue) }
            AlertDialog(
                onDismissRequest = {},
                containerColor = CfColors.panel,
                title = { Text(dialog.item.tool.label) },
                text = {
                    Column {
                        Text(
                            text = when {
                                dialog.phase == ToolPhase.INSTALLING -> stringRes(R.string.filetree_tool_installiert)
                                dialog.phase == ToolPhase.RUNNING -> stringRes(R.string.filetree_tool_laeuft)
                                dialog.timedOut -> stringRes(R.string.filetree_tool_timeout)
                                else -> stringRes(R.string.filetree_tool_fertig, dialog.exitCode ?: -1)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (dialog.phase == ToolPhase.DONE && dialog.exitCode != 0) CfColors.error
                            else CfColors.brand,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        Text(
                            text = dialog.lines.joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(scroll)
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = dismiss) {
                        Text(stringRes(if (dialog.phase == ToolPhase.DONE) R.string.common_schliessen else R.string.common_abbrechen))
                    }
                }
            )
        }
    }
}

/** Drei-Punkte-Menü: Sortiermodus, Sortieren nach, Reihenfolge, Ansicht, Versteckte anzeigen. */
@Composable
private fun FileTreeOptionsMenu(options: FileTreeOptions, onEvent: (FileTreeUiEvent) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TooltipIconButton(onClick = { open = true }, label = stringRes(R.string.filetree_einstellungen)) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringRes(R.string.filetree_einstellungen))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MenuSection(R.string.filetree_menu_sortmodus)
            MenuChoice(R.string.filetree_sortmodus_gruppiert, options.sortMode == FileTreeSortMode.GROUPED) {
                onEvent(FileTreeUiEvent.SortModeChanged(FileTreeSortMode.GROUPED))
            }
            MenuChoice(R.string.filetree_sortmodus_gemischt, options.sortMode == FileTreeSortMode.MIXED) {
                onEvent(FileTreeUiEvent.SortModeChanged(FileTreeSortMode.MIXED))
            }
            HorizontalDivider()
            MenuSection(R.string.filetree_menu_sortieren_nach)
            MenuChoice(R.string.filetree_sort_name, options.sortBy == FileTreeSortBy.NAME) { onEvent(FileTreeUiEvent.SortByChanged(FileTreeSortBy.NAME)) }
            MenuChoice(R.string.filetree_sort_typ, options.sortBy == FileTreeSortBy.TYPE) { onEvent(FileTreeUiEvent.SortByChanged(FileTreeSortBy.TYPE)) }
            MenuChoice(R.string.filetree_sort_groesse, options.sortBy == FileTreeSortBy.SIZE) { onEvent(FileTreeUiEvent.SortByChanged(FileTreeSortBy.SIZE)) }
            MenuChoice(R.string.filetree_sort_geaendert, options.sortBy == FileTreeSortBy.MODIFIED) { onEvent(FileTreeUiEvent.SortByChanged(FileTreeSortBy.MODIFIED)) }
            MenuChoice(R.string.filetree_sort_absteigend, options.descending) { onEvent(FileTreeUiEvent.DescendingChanged(!options.descending)) }
            HorizontalDivider()
            MenuSection(R.string.filetree_menu_ansicht)
            MenuChoice(R.string.filetree_ansicht_dateien, options.view == FileTreeView.FILES) { onEvent(FileTreeUiEvent.ViewChanged(FileTreeView.FILES)) }
            MenuChoice(R.string.filetree_ansicht_projekt, options.view == FileTreeView.PROJECT) { onEvent(FileTreeUiEvent.ViewChanged(FileTreeView.PROJECT)) }
            MenuChoice(R.string.filetree_ansicht_modul, options.view == FileTreeView.MODULES) { onEvent(FileTreeUiEvent.ViewChanged(FileTreeView.MODULES)) }
            HorizontalDivider()
            MenuChoice(R.string.filetree_versteckte_anzeigen, options.showHidden) { onEvent(FileTreeUiEvent.ShowHiddenChanged(!options.showHidden)) }
        }
    }
}

@Composable
private fun MenuSection(titleRes: Int) {
    Text(
        text = stringRes(titleRes),
        style = MaterialTheme.typography.labelMedium,
        color = CfColors.brand,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

/** Menüpunkt mit Häkchen bei aktiver Auswahl; das Menü bleibt offen, damit mehrere Optionen änderbar sind. */
@Composable
private fun MenuChoice(labelRes: Int, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringRes(labelRes)) },
        leadingIcon = {
            if (selected) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            else Spacer(Modifier.size(18.dp))
        },
        onClick = onClick
    )
}

private fun getFileIcon(fileName: String): ImageVector {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (ext) {
        "kt", "kts", "java" -> Icons.Default.Code
        "xml", "json", "yaml", "yml", "toml", "properties", "gradle" -> Icons.Default.Settings
        "png", "jpg", "jpeg", "webp", "gif", "svg", "bmp" -> Icons.Default.Image
        "md", "txt", "log" -> Icons.Default.Description
        else -> Icons.AutoMirrored.Filled.InsertDriveFile
    }
}

private fun getFileIconTint(fileName: String, defaultColor: Color): Color {
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return when (ext) {
        "kt", "kts" -> Color(0xFF7F52FF)
        "java" -> Color(0xFFE76F51)
        "xml", "json", "yaml", "yml", "toml" -> Color(0xFF388E3C)
        "png", "jpg", "jpeg", "webp", "gif", "svg", "bmp" -> Color(0xFF00ACC1)
        "gradle" -> Color(0xFF02303A)
        "md", "txt" -> Color(0xFF5C6BC0)
        else -> defaultColor
    }
}

// Git-Einträge des Kontextmenüs (nur in Repositories).
@Composable
private fun GitContextRows(git: FileTreeGitContext, onGitAction: (FileTreeGitAction) -> Unit) {
    val gitIcon: @Composable () -> Unit = { Icon(Icons.AutoMirrored.Filled.CallSplit, contentDescription = null) }
    if (git.changed) CfListRow(stringRes(R.string.filetree_git_vormerken), leading = gitIcon, onClick = { onGitAction(FileTreeGitAction.STAGE) })
    if (git.tracked) CfListRow(stringRes(R.string.filetree_git_nicht_verfolgen), leading = gitIcon, onClick = { onGitAction(FileTreeGitAction.UNTRACK) })
    if (git.tracked && !git.isDirectory) {
        CfListRow(
            stringRes(R.string.filetree_git_ausfuehrbar),
            subtitle = if (git.executable) "+x" else null,
            leading = gitIcon,
            onClick = { onGitAction(FileTreeGitAction.TOGGLE_EXECUTABLE) },
        )
    }
    if (!git.tracked) CfListRow(stringRes(R.string.filetree_git_ignorieren), leading = gitIcon, onClick = { onGitAction(FileTreeGitAction.IGNORE) })
}

@Composable
private fun FileTreeContextMenuDialog(
    target: FileTreeContextTarget,
    onProperties: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onAnalyzeApk: () -> Unit,
    onScanHardcodedStrings: () -> Unit,
    onConvertLayoutToCompose: (() -> Unit)?,
    onOpenWith: (() -> Unit)? = null,
    pluginEntries: List<com.codeforge.core.domain.extension.PluginMenuEntry> = emptyList(),
    onPluginEntry: (com.codeforge.core.domain.extension.PluginMenuEntry) -> Unit = {},
    workspaceActions: List<Pair<Int, () -> Unit>> = emptyList(),
    gitContext: FileTreeGitContext? = null,
    onGitAction: (FileTreeGitAction) -> Unit = {},
    canPaste: Boolean = false,
    onClip: (FileTreeClipAction) -> Unit = {},
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CfColors.panel,
        title = { Text(File(target.path).name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            // Datei-Aktionen immer sichtbar oben; die (lange) Liste darunter scrollt.
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = if (target.isDirectory) stringRes(R.string.common_ordner) else stringRes(R.string.common_datei),
                    style = MaterialTheme.typography.bodySmall,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                FileActionTiles(
                    canPaste = canPaste,
                    onClip = onClip,
                    onRename = onRename,
                    onDelete = onDelete,
                    onProperties = onProperties,
                )
                CfListRow(
                    title = stringRes(R.string.filetree_clip_copy_path),
                    leading = { Icon(Icons.Default.Link, contentDescription = null) },
                    onClick = { onClip(FileTreeClipAction.COPY_PATH) },
                )
                CfListRow(
                    title = stringRes(R.string.filetree_clip_copy_relative_path),
                    leading = { Icon(Icons.Default.Link, contentDescription = null) },
                    onClick = { onClip(FileTreeClipAction.COPY_RELATIVE_PATH) },
                )
                workspaceActions.forEach { (label, action) ->
                    CfListRow(
                        title = stringRes(label),
                        leading = { Icon(Icons.Default.Workspaces, contentDescription = null) },
                        onClick = action,
                    )
                }
                if (!target.isDirectory && target.path.endsWith(".apk", ignoreCase = true)) {
                    CfListRow(
                        title = stringRes(R.string.apk_analyzer_kontextmenue),
                        leading = { Icon(Icons.Default.Analytics, contentDescription = null) },
                        onClick = onAnalyzeApk,
                    )
                }
                val isLayout = !target.isDirectory && target.path.endsWith(".xml", ignoreCase = true) && target.path.contains("/res/layout")
                if (isLayout && onConvertLayoutToCompose != null) {
                    CfListRow(
                        title = stringRes(R.string.x2c_context_convert_layout),
                        leading = { Icon(Icons.Default.Transform, contentDescription = null) },
                        onClick = onConvertLayoutToCompose,
                    )
                }
                onOpenWith?.let { open ->
                    CfListRow(
                        title = stringRes(R.string.filetree_open_with),
                        leading = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) },
                        onClick = open,
                    )
                }
                pluginEntries.forEach { entry ->
                    CfListRow(
                        title = entry.title,
                        leading = { Icon(Icons.Default.Extension, contentDescription = null) },
                        onClick = { onPluginEntry(entry) },
                    )
                }
                gitContext?.let { git -> GitContextRows(git, onGitAction) }
                CfListRow(
                    title = stringRes(R.string.hardcoded_strings_kontextmenue),
                    leading = { Icon(Icons.Default.Translate, contentDescription = null) },
                    onClick = onScanHardcodedStrings,
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringRes(R.string.common_abbrechen)) }
        }
    )
}

@Composable
private fun FileTreePropertiesDialog(
    properties: FilePropertiesData,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CfColors.panel,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = null,
                    tint = CfColors.brand,
                    modifier = Modifier.padding(end = 8.dp)
                )
                Text(stringRes(R.string.filetree_eigenschaften))
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PropertiesContent(properties)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringRes(R.string.common_schliessen)) }
        }
    )
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.brand,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = CfColors.text
        )
    }
}

@Composable
private fun FileTreeDeleteConfirmDialog(
    target: FileTreeContextTarget,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val name = File(target.path).name
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CfColors.panel,
        title = { Text(stringRes(R.string.filetree_loeschen_titel)) },
        text = { Text(stringRes(R.string.filetree_loeschen_nachricht, name)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = CfColors.error)
            ) {
                Text(stringRes(R.string.common_loeschen))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringRes(R.string.common_abbrechen)) }
        }
    )
}

@Composable
private fun FileTreeNameDialog(
    action: FileTreeAction,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember {
        mutableStateOf(
            if (action.type == FileTreeActionType.RENAME) File(action.targetPath).name else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CfColors.panel,
        title = { Text(dialogTitle(action.type)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text) }) { Text(stringRes(R.string.pw_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringRes(R.string.common_abbrechen)) }
        }
    )
}

private fun dialogTitle(type: FileTreeActionType): String = when (type) {
    FileTreeActionType.CREATE_FILE -> Res.string(R.string.filetree_neue_datei)
    FileTreeActionType.CREATE_DIRECTORY -> Res.string(R.string.filetree_neuer_ordner)
    FileTreeActionType.RENAME -> Res.string(R.string.common_umbenennen)
}

// Workspace-Einträge für Ordner: weiteren Wurzelordner hinzufügen bzw. entfernen, Terminal im Ordner öffnen.
private fun workspaceActionsFor(target: FileTreeContextTarget, state: FileTreeUiState): List<Pair<Int, String>> {
    if (!target.isDirectory) return emptyList()
    val path = File(target.path).absoluteFile.normalize().path
    val isRoot = path == File(state.rootPath).absoluteFile.normalize().path
    return buildList {
        add(R.string.filetree_ws_terminal to "cfm.workspace.terminal")
        when {
            path in state.workspaceRoots -> add(R.string.filetree_ws_remove to "cfm.workspace.folder.remove")
            !isRoot -> add(R.string.filetree_ws_add to "cfm.workspace.folder.add")
        }
    }
}

// Kacheln für die häufigsten Datei-Aktionen (Ausschneiden, Kopieren, Einfügen, Umbenennen, Löschen, Eigenschaften).
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FileActionTiles(
    canPaste: Boolean,
    onClip: (FileTreeClipAction) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onProperties: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        verticalArrangement = Arrangement.spacedBy(CfSpace.S),
        maxItemsInEachRow = 3,
        modifier = Modifier.fillMaxWidth().padding(bottom = CfSpace.S),
    ) {
        val tile = Modifier.weight(1f)
        ActionTile(Icons.Default.ContentCut, stringRes(R.string.filetree_clip_cut), tile) { onClip(FileTreeClipAction.CUT) }
        ActionTile(Icons.Default.ContentCopy, stringRes(R.string.filetree_clip_copy), tile) { onClip(FileTreeClipAction.COPY) }
        ActionTile(Icons.Default.ContentPaste, stringRes(R.string.filetree_clip_paste), tile, enabled = canPaste) { onClip(FileTreeClipAction.PASTE) }
        ActionTile(Icons.Default.Edit, stringRes(R.string.common_umbenennen), tile, onClick = onRename)
        ActionTile(Icons.Default.Delete, stringRes(R.string.common_loeschen), tile, tint = CfColors.error, onClick = onDelete)
        ActionTile(Icons.Default.Info, stringRes(R.string.filetree_eigenschaften), tile, onClick = onProperties)
    }
}

@Composable
private fun ActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = CfColors.text,
    onClick: () -> Unit,
) {
    val alpha = if (enabled) 1f else DISABLED_ALPHA
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.small)
            .background(CfColors.elevated)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = CfSpace.S, horizontal = CfSpace.Xs),
    ) {
        Icon(icon, contentDescription = null, tint = tint.copy(alpha = alpha), modifier = Modifier.size(20.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.text.copy(alpha = alpha),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = CfSpace.Xs),
        )
    }
}

private const val DISABLED_ALPHA = 0.38f

// Leiste über dem Baum, solange etwas zum Einfügen vorgemerkt ist.
@Composable
private fun FileTreeClipboardBar(clip: FileTreeClipboard, onEvent: (FileTreeUiEvent) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(CfColors.brand.copy(alpha = 0.10f))
            .padding(start = CfSpace.M, end = CfSpace.Xs),
    ) {
        Icon(
            if (clip.cut) Icons.Default.ContentCut else Icons.Default.ContentCopy,
            contentDescription = null,
            tint = CfColors.brand,
            modifier = Modifier.size(16.dp),
        )
        Text(
            stringRes(if (clip.cut) R.string.filetree_clip_bar_cut else R.string.filetree_clip_bar_copy, File(clip.path).name),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = CfSpace.S),
        )
        TextButton(onClick = { onEvent(FileTreeUiEvent.Clip(FileTreeClipAction.PASTE_ROOT)) }) {
            Text(stringRes(R.string.filetree_clip_paste_root))
        }
        CfIconButton(Icons.Default.Close, stringRes(R.string.common_abbrechen), { onEvent(FileTreeUiEvent.Clip(FileTreeClipAction.CLEAR)) })
    }
}

// Alle Eigenschaften: Grunddaten, Inhalt (Ordner), Zeiten, Rechte, Besitzer, Verknüpfung.
@Composable
private fun PropertiesContent(p: FilePropertiesData) {
    PropertyRow(label = stringRes(R.string.filetree_name), value = p.name)
    PropertyRow(label = stringRes(R.string.filetree_pfad), value = p.path)
    if (p.parent.isNotBlank()) PropertyRow(label = stringRes(R.string.filetree_prop_parent), value = p.parent)
    PropertyRow(label = stringRes(R.string.filetree_typ), value = p.type)
    if (p.mimeType.isNotBlank()) PropertyRow(label = stringRes(R.string.filetree_prop_mime), value = p.mimeType)
    PropertyRow(label = stringRes(R.string.filetree_groesse), value = p.sizeFormatted)
    if (p.contents.isNotBlank()) PropertyRow(label = stringRes(R.string.filetree_prop_contents), value = p.contents)
    PropertyRow(label = stringRes(R.string.filetree_prop_created), value = p.createdFormatted)
    PropertyRow(label = stringRes(R.string.filetree_geaendert), value = p.modifiedFormatted)
    PropertyRow(label = stringRes(R.string.filetree_prop_accessed), value = p.accessedFormatted)
    PropertyRow(label = stringRes(R.string.filetree_berechtigungen), value = p.posixPermissions.ifBlank { p.permissions })
    if (p.owner.isNotBlank()) PropertyRow(label = stringRes(R.string.filetree_prop_owner), value = p.owner)
    if (p.linkTarget.isNotBlank()) PropertyRow(label = stringRes(R.string.filetree_prop_link), value = p.linkTarget)
    PropertyRow(
        label = stringRes(R.string.filetree_prop_hidden),
        value = stringRes(if (p.hidden) R.string.filetree_prop_yes else R.string.filetree_prop_no),
    )
}
