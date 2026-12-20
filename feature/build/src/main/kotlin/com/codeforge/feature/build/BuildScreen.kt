/**
 * Modul: :feature:build
 * @author Thomas Schmid
 */
package com.codeforge.feature.build

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.domain.model.BuildStatus
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.TooltipIconButton
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfBottomPanelHeader
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import com.codeforge.feature.build.testrunner.TestDetailSheet
import com.codeforge.feature.build.testrunner.TestsTab

/**
 * Build-Knöpfe für die Symbolleiste des Editors (statt eines eigenen Panels):
 * - **Start** (grün): baut die projektweite Variante (`assemble<Variante>`), installiert und startet sie; gedrückt
 *   halten wählt die Variante. Während eines Builds wird daraus „Stoppen“ mit Fortschrittsring.
 * - **Tasks**: Blatt mit durchsuchbarer Mehrfachauswahl der Gradle-Tasks.
 * - **Ausgabe**: öffnet das Build-Blatt; ein Punkt/Zähler zeigt Ergebnis, Fehler und Warnungen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BuildToolbarActions(
    state: BuildUiState,
    onIntent: (BuildUiIntent) -> Unit,
    onOpenOutput: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var variantMenu by remember { mutableStateOf(false) }
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box {
            RunStopButton(
                isBuilding = state.isBuilding,
                variant = state.buildVariant,
                onRun = { onIntent(BuildUiIntent.RunVariant) },
                onStop = { onIntent(BuildUiIntent.CancelBuild) },
                onLongClick = { variantMenu = true }
            )
            VariantMenu(
                expanded = variantMenu,
                variants = state.buildVariants,
                selected = state.buildVariant,
                onSelect = {
                    variantMenu = false
                    onIntent(BuildUiIntent.SetBuildVariant(it))
                },
                onDismiss = { variantMenu = false }
            )
        }
        TooltipIconButton(
            onClick = { onIntent(BuildUiIntent.ShowTaskSelector(true)) },
            label = stringRes(R.string.build_tasks_titel)
        ) {
            Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = stringRes(R.string.build_tasks_titel))
        }
        TooltipIconButton(onClick = onOpenOutput, label = stringRes(R.string.build_ausgabe_oeffnen)) {
            OutputIcon(state)
        }
    }

    if (state.isTaskSelectorVisible) {
        TaskRunnerSheet(
            tasks = state.availableTaskInfos.ifEmpty { state.availableTasks.map { GradleTaskInfo(it) } },
            variants = state.buildVariants,
            selectedVariant = state.buildVariant,
            isLoading = state.isBuilding && state.availableTaskInfos.isEmpty(),
            onVariantSelected = { onIntent(BuildUiIntent.SetBuildVariant(it)) },
            onRun = { onIntent(BuildUiIntent.RunTasks(it)) },
            onDismiss = { onIntent(BuildUiIntent.ShowTaskSelector(false)) },
            modules = state.availableModules,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RunStopButton(
    isBuilding: Boolean,
    variant: String,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = if (isBuilding) {
        stringRes(R.string.build_stoppen)
    } else {
        stringRes(R.string.build_starten_variante, variant)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClick = if (isBuilding) onStop else onRun,
                onLongClick = onLongClick
            )
            .semantics { contentDescription = label }
    ) {
        if (isBuilding) {
            CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 2.dp)
            Icon(Icons.Filled.Stop, contentDescription = null, tint = CfColors.error, modifier = Modifier.size(18.dp))
        } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = CfColors.success, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun VariantMenu(
    expanded: Boolean,
    variants: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Text(
            text = stringRes(R.string.build_variante),
            style = MaterialTheme.typography.labelLarge,
            color = CfColors.brand,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        variants.forEach { variant ->
            DropdownMenuItem(
                text = { Text(variant) },
                leadingIcon = { RadioButton(selected = variant == selected, onClick = null) },
                onClick = { onSelect(variant) }
            )
        }
        HorizontalDivider()
        Text(
            text = stringRes(R.string.build_variante_hinweis),
            style = MaterialTheme.typography.bodySmall,
            color = CfColors.textSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

// Ausgabe-Symbol mit Zustand: Fehler (rot, Anzahl), Warnungen (orange), Erfolg (grüner Punkt).
@Composable
private fun OutputIcon(state: BuildUiState) {
    val status = state.currentSession?.status
    val description = stringRes(R.string.build_ausgabe_oeffnen)
    when {
        state.errorCount > 0 || status == BuildStatus.FAILED -> BadgedBox(badge = {
            Badge(containerColor = CfColors.error) {
                if (state.errorCount > 0) Text("${state.errorCount}")
            }
        }) { Icon(Icons.Filled.Terminal, contentDescription = description) }
        state.warningCount > 0 -> BadgedBox(badge = {
            Badge(containerColor = CfColors.rating) { Text("${state.warningCount}") }
        }) { Icon(Icons.Filled.Terminal, contentDescription = description) }
        status == BuildStatus.SUCCEEDED -> BadgedBox(badge = { Badge(containerColor = CfColors.success) }) {
            Icon(Icons.Filled.Terminal, contentDescription = description)
        }
        else -> Icon(Icons.Filled.Terminal, contentDescription = description)
    }
}

/**
 * Schmale Leiste am unteren Rand des Arbeitsbereichs: öffnet per Tippen das Blatt mit Build-Ausgabe, Logcat und
 * Problemen; zeigt Status und Fehler-/Warnungszahl.
 */
@Composable
fun BuildPanelHandle(state: BuildUiState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    // UI3: eingeklapptes unteres Panel = Kopf (40 dp) mit Griff, Titel, Status und Zählern.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(CfColors.panel)
            .clickable(role = Role.Button, onClick = onOpen)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(color = CfColors.border)
        Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 32.dp, height = 4.dp).background(CfColors.border, RoundedCornerShape(2.dp)))
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(36.dp).padding(start = CfSpace.L, end = CfSpace.S),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        ) {
            StatusIcon(state)
            Text(
                stringRes(R.string.build_leiste_titel),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
            )
            StatusLabel(state = state, modifier = Modifier.weight(1f), showIcon = false)
            if (state.errorCount > 0) CfBadge("${state.errorCount}", CfColors.error)
            if (state.warningCount > 0) CfBadge("${state.warningCount}", CfColors.rating)
            Icon(
                Icons.Filled.KeyboardArrowUp,
                contentDescription = stringRes(R.string.build_ausgabe_oeffnen),
                tint = CfColors.textSecondary,
            )
        }
    }
}

/** Zusätzlicher Reiter des unteren Panels (Plugin-Ansicht, API 9); [id] ist eindeutig, [title] die Beschriftung. */
@androidx.compose.runtime.Immutable
data class BuildExtraTab(val id: String, val title: String)

/** Bottom Sheet mit dem Build-Panel: öffnet halb hoch, nach oben ziehen zeigt mehr. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BuildViewModel = hiltViewModel(),
    extraTabs: List<BuildExtraTab> = emptyList(),
    extraContent: @Composable (String, Modifier) -> Unit = { _, _ -> },
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val state by viewModel.uiState.collectAsState()
    // Effekte (Kopieren, Teilen, Speichern, Snackbar, Intents) verarbeitet der Host an genau einer Stelle:
    // `effects` ist ein Channel, zwei Sammler würden sich die Effekte gegenseitig wegnehmen.

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier
    ) {
        BuildPanel(
            state = state,
            onIntent = viewModel::handleIntent,
            onClose = onDismissRequest,
            extraTabs = extraTabs,
            extraContent = extraContent,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                // Restscroll der Logs (Listenanfang/-ende) darf das Sheet nicht verschieben;
                // geschlossen wird über Schließen-Taste, Zurück, Griff oder Tippen neben das Sheet.
                .nestedScroll(ConsumeRemainingScroll)
        )
    }
}

private val ConsumeRemainingScroll = object : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

/**
 * Build-Panel: eine Kopfzeile (Status, Start/Stopp, Sync, Tasks, Mehr, Schließen), schmale Reiter für Ausgabe,
 * Probleme, Logcat und Tests, darunter der Inhalt. Kopieren/Teilen/Speichern liegen im Menü „Mehr“.
 */
@Composable
fun BuildPanel(
    state: BuildUiState,
    onIntent: (BuildUiIntent) -> Unit,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
    extraTabs: List<BuildExtraTab> = emptyList(),
    extraContent: @Composable (String, Modifier) -> Unit = { _, _ -> },
) {
    // Gewählter Zusatzreiter (Plugin-Ansicht); `null` = eingebauter Reiter aus dem Zustand.
    var extra by rememberSaveable { mutableStateOf<String?>(null) }
    val activeExtra = extra?.takeIf { id -> extraTabs.any { it.id == id } }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CfColors.canvas)
    ) {
        BuildHeader(state = state, onIntent = onIntent, onClose = onClose)
        ApkInstallSection(state = state, onIntent = onIntent)
        BuildTabs(state = state, onIntent = onIntent, extraTabs = extraTabs, activeExtra = activeExtra, onSelectExtra = { extra = it })
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (activeExtra != null) {
                extraContent(activeExtra, Modifier.fillMaxSize())
            } else {
                when (state.activeTab) {
                    BuildTab.OUTPUT -> OutputTab(state = state, onIntent = onIntent)
                    BuildTab.PROBLEMS -> ProblemsTab(state = state, onIntent = onIntent)
                    BuildTab.LOGCAT -> LogcatTab(state = state, onIntent = onIntent)
                    BuildTab.TESTS -> TestsTab(state = state, onIntent = onIntent)
                }
            }
        }
    }

    state.selectedTestCase?.let { testCase ->
        TestDetailSheet(
            testCase = testCase,
            onDismiss = { onIntent(BuildUiIntent.SelectTestCase(null)) },
            onStackFrameClick = { onIntent(BuildUiIntent.ClickTestStackFrame(it)) }
        )
    }
}

@Composable
private fun BuildHeader(
    state: BuildUiState,
    onIntent: (BuildUiIntent) -> Unit,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    CfBottomPanelHeader(title = stringRes(R.string.build_leiste_titel), modifier = modifier) {
        StatusLabel(state = state, modifier = Modifier.weight(1f).padding(start = CfSpace.S))
        if (state.isBuilding) {
            CfIconButton(Icons.Filled.Stop, stringRes(R.string.build_stoppen), { onIntent(BuildUiIntent.CancelBuild) }, active = true)
        } else {
            CfIconButton(Icons.Filled.PlayArrow, stringRes(R.string.build_bauen), { onIntent(BuildUiIntent.StartBuild(state.selectedTask)) })
            CfIconButton(Icons.Filled.Sync, stringRes(R.string.build_gradle_sync), { onIntent(BuildUiIntent.SyncGradle) })
        }
        CfIconButton(Icons.AutoMirrored.Filled.PlaylistPlay, stringRes(R.string.build_tasks_titel), { onIntent(BuildUiIntent.ShowTaskSelector(true)) })
        MoreMenu(state = state, onIntent = onIntent)
        if (onClose != null) CfIconButton(Icons.Filled.Close, stringRes(R.string.build_sheet_schliessen), onClose)
    }
}

// Status in einer Zeile: Symbol + Task bzw. Ergebnis mit Dauer, gekürzt statt umbrochen.
@Composable
private fun StatusLabel(state: BuildUiState, modifier: Modifier = Modifier, showIcon: Boolean = true) {
    val session = state.currentSession
    val (text, color) = when {
        state.isBuilding -> {
            stringRes(R.string.build_laeuft, state.selectedTask) to CfColors.text
        }
        session?.status == BuildStatus.SUCCEEDED -> {
            val seconds = (session.durationMillis / 1000).toInt()
            "${state.selectedTask} · ${stringRes(R.string.build_dauer, seconds)}" to CfColors.success
        }
        session?.status == BuildStatus.FAILED -> {
            stringRes(R.string.build_fehlgeschlagen) to CfColors.error
        }
        session?.status == BuildStatus.CANCELLED -> {
            stringRes(R.string.build_abgebrochen) to CfColors.textSecondary
        }
        else -> {
            stringRes(R.string.build_variante_aktiv, state.buildVariant) to CfColors.textSecondary
        }
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showIcon) StatusIcon(state)
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = if (showIcon) CfSpace.S else 0.dp)
        )
    }
}

@Composable
private fun StatusIcon(state: BuildUiState) {
    val icon: ImageVector? = when (state.currentSession?.status) {
        BuildStatus.SUCCEEDED -> Icons.Filled.CheckCircle
        BuildStatus.FAILED -> Icons.Filled.Error
        BuildStatus.CANCELLED -> Icons.Filled.Cancel
        else -> null
    }
    val tint = when (state.currentSession?.status) {
        BuildStatus.SUCCEEDED -> CfColors.success
        BuildStatus.FAILED -> CfColors.error
        else -> CfColors.textSecondary
    }
    when {
        state.isBuilding -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = CfColors.brand)
        icon != null -> Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        else -> Icon(Icons.Filled.Terminal, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun MoreMenu(state: BuildUiState, onIntent: (BuildUiIntent) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val hasContent = state.textFor(state.activeTab).isNotBlank()
    Box {
        CfIconButton(Icons.Filled.MoreVert, stringRes(R.string.build_mehr), { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CfColors.panel) {
            val pick: (BuildUiIntent) -> Unit = {
                open = false
                onIntent(it)
            }
            if (!state.isBuilding) {
                MenuEntry(R.string.build_bauen_und_starten, Icons.AutoMirrored.Filled.Launch) {
                    pick(BuildUiIntent.StartBuildAndRun(state.selectedTask))
                }
            }
            MenuEntry(R.string.build_tab_kopieren, Icons.Filled.ContentCopy, hasContent) { pick(BuildUiIntent.CopyTab(state.activeTab)) }
            MenuEntry(R.string.build_tab_teilen, Icons.Filled.Share, hasContent) { pick(BuildUiIntent.ShareTab(state.activeTab)) }
            MenuEntry(R.string.build_tab_speichern, Icons.Filled.Save, hasContent) { pick(BuildUiIntent.SaveTab(state.activeTab)) }
            // Jeder Reiter (Ausgabe, Probleme, Logcat, Tests) lässt sich leeren.
            MenuEntry(R.string.build_tab_leeren, Icons.Filled.DeleteSweep, hasContent) { pick(BuildUiIntent.ClearTab(state.activeTab)) }
        }
    }
}

@Composable
private fun MenuEntry(label: Int, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringRes(label)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        enabled = enabled,
        onClick = onClick
    )
}

// Reiter im UI3-Stil (CfTabs) mit Zählern: Probleme (Fehler + Warnungen), Logcat-Abstürze, fehlgeschlagene Tests.
@Composable
private fun BuildTabs(
    state: BuildUiState,
    onIntent: (BuildUiIntent) -> Unit,
    extraTabs: List<BuildExtraTab> = emptyList(),
    activeExtra: String? = null,
    onSelectExtra: (String?) -> Unit = {},
) {
    val tabs = listOf(
        BuildTab.OUTPUT to CfTab(stringRes(R.string.build_ausgabe)),
        BuildTab.PROBLEMS to CfTab(stringRes(R.string.build_probleme), (state.errorCount + state.warningCount).takeIf { it > 0 }),
        BuildTab.LOGCAT to CfTab(stringRes(R.string.logcat_titel), state.crashCount.takeIf { it > 0 }),
        BuildTab.TESTS to CfTab(stringRes(R.string.test_runner_tab_titel), state.testFailedCount.takeIf { it > 0 }),
    )
    val extraIndex = extraTabs.indexOfFirst { it.id == activeExtra }
    CfTabs(
        tabs = tabs.map { it.second } + extraTabs.map { CfTab(it.title) },
        selected = if (extraIndex >= 0) tabs.size + extraIndex else tabs.indexOfFirst { it.first == state.activeTab }.coerceAtLeast(0),
        onSelect = { index ->
            if (index < tabs.size) {
                onSelectExtra(null)
                onIntent(BuildUiIntent.SelectTab(tabs[index].first))
            } else {
                onSelectExtra(extraTabs[index - tabs.size].id)
            }
        },
    )
}

