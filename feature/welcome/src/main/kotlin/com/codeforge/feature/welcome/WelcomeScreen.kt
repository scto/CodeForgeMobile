// Modul: :feature:welcome
package com.codeforge.feature.welcome

import androidx.compose.material3.LinearProgressIndicator
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.codeforge.core.common.fileprovider.CfmFileProvider
import com.codeforge.core.designsystem.BastiSprite
import com.codeforge.core.designsystem.R as DesignSystemR
import com.codeforge.core.domain.model.RecentProject
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private data class WelcomeAction(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val tint: @Composable () -> Color,
    val onClick: (WelcomeViewModel) -> Unit
)

// Aktionen als UI3-Gruppe mit farbigen Kacheln (Neu, Importieren, Klonen, Terminal, Einstellungen).
private val actions = listOf(
    WelcomeAction(R.string.welcome_action_new_project, Icons.Filled.Add, { CfColors.brand }) { it.onEvent(WelcomeUiEvent.CreateProjectClicked) },
    WelcomeAction(R.string.welcome_action_import, Icons.Filled.FolderOpen, { CfColors.success }) { it.onEvent(WelcomeUiEvent.ImportProjectClicked) },
    WelcomeAction(R.string.welcome_action_clone, Icons.Filled.CloudDownload, { CfColors.blueprint }) { it.onEvent(WelcomeUiEvent.CloneProjectClicked) },
    WelcomeAction(R.string.welcome_action_new_workspace, Icons.Filled.Workspaces, { CfColors.brand }) { it.onEvent(WelcomeUiEvent.NewWorkspaceClicked) },
    WelcomeAction(R.string.welcome_action_open_workspace, Icons.Filled.FileOpen, { CfColors.success }) { it.onEvent(WelcomeUiEvent.OpenWorkspaceClicked) },
    WelcomeAction(R.string.settings_hub_terminal, Icons.Filled.Terminal, { CfColors.rating }) { it.onEvent(WelcomeUiEvent.TerminalClicked) },
    WelcomeAction(R.string.settings_hub_title, Icons.Filled.Settings, { CfColors.textSecondary }) { it.onEvent(WelcomeUiEvent.SettingsClicked) },
)

/** Route des Startbildschirms. */
@Composable
fun WelcomeRoute(
    modifier: Modifier = Modifier,
    onNavigateToProjectWizard: () -> Unit,
    onNavigateToImportPicker: () -> Unit,
    onNavigateToCloneDialog: () -> Unit,
    onNavigateToTerminal: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onOpenProject: (path: String) -> Unit,
    onOpenProjectSettings: (path: String) -> Unit = {},
    viewModel: WelcomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Beim Zurückkehren (z. B. nach Projekt-Wizard, Clone, Import) den Projektstamm neu einlesen.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onEvent(WelcomeUiEvent.RefreshProjects)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collectLatest { effect ->
            when (effect) {
                WelcomeUiEffect.NavigateToProjectWizard -> onNavigateToProjectWizard()
                WelcomeUiEffect.NavigateToImportPicker -> onNavigateToImportPicker()
                WelcomeUiEffect.NavigateToCloneDialog -> onNavigateToCloneDialog()
                WelcomeUiEffect.NavigateToTerminal -> onNavigateToTerminal()
                WelcomeUiEffect.NavigateToSettings -> onNavigateToSettings()
                is WelcomeUiEffect.NavigateToEditor -> onOpenProject(effect.projectPath)
                is WelcomeUiEffect.NavigateToProjectSettings -> onOpenProjectSettings(effect.projectPath)
                is WelcomeUiEffect.ShowSnackbar -> { /* an lokalen SnackbarHostState weiterreichen */ }
                is WelcomeUiEffect.ShareCrashFile -> {
                    context.startActivity(CfmFileProvider.buildShareIntent(context, effect.file))
                }
            }
        }
    }

    WelcomeScreen(
        modifier = modifier,
        uiState = uiState,
        onActionClick = { action -> action.onClick(viewModel) },
        onEvent = viewModel::onEvent
    )
}

/**
 * Nutzt NavigableListDetailPaneScaffold (Material 3 Adaptive): auf Phones wird nur die Liste
 * (Grid + Recent-Projects) gezeigt; auf Tablet/Foldable erscheint das Detail-Pane
 * (Projekt-Metadaten, Module, letzte Änderung) parallel neben der Liste.
 */
/**
 * Zustandsbasierte Darstellung des Willkommensbildschirms ohne ViewModel; Aktionen sind wirkungslos.
 * Für Screenshots und Vorschauen.
 *
 * @param uiState anzuzeigender Zustand.
 * @param modifier Modifier des Wurzel-Layouts.
 */
@Composable
fun WelcomeContent(
    uiState: WelcomeUiState,
    modifier: Modifier = Modifier
) {
    WelcomeScreen(modifier = modifier, uiState = uiState, onActionClick = {}, onEvent = {})
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun WelcomeScreen(
    modifier: Modifier = Modifier,
    uiState: WelcomeUiState,
    onActionClick: (WelcomeAction) -> Unit,
    onEvent: (WelcomeUiEvent) -> Unit
) {
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val scope = rememberCoroutineScope()

    NavigableListDetailPaneScaffold(
        modifier = modifier.fillMaxSize().background(CfColors.canvas),
        navigator = navigator,
        listPane = {
            AnimatedPane {
                WelcomeListContent(
                    uiState = uiState,
                    onActionClick = onActionClick,
                    onProjectEvent = { project, event ->
                        if (event == null) {
                            onEvent(WelcomeUiEvent.RecentProjectSelected(project.id))
                            scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, project.id) }
                        } else {
                            onEvent(event)
                        }
                    },
                )
            }
        },
        detailPane = {
            AnimatedPane {
                val selectedId = navigator.currentDestination?.contentKey
                val selectedProject = uiState.recentProjects.find { it.id == selectedId }
                if (selectedProject != null) {
                    val autoListed = ProjectDiscovery.normalize(selectedProject.path) in uiState.autoListedPaths
                    RecentProjectDetailPane(
                        project = selectedProject,
                        canRemove = !autoListed,
                        canDelete = autoListed,
                        onEvent = { event ->
                            onEvent(event)
                            if (event is WelcomeUiEvent.RecentProjectRemoved) scope.launch { navigator.navigateBack() }
                        },
                    )
                }
            }
        }
    )

    WelcomeDialogs(uiState, onEvent)
}

/** Tatsächliche App-Version (`versionName` aus dem Paket), z. B. „v3.0.0“; leer, falls nicht lesbar. */
@Composable
private fun appVersionLabel(context: android.content.Context): String = remember(context) {
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
        .getOrNull()?.takeIf { it.isNotBlank() }?.let { "v$it" }.orEmpty()
}

// Liste: Kopf, Aktionen, zuletzt geöffnete Projekte (ab 600 dp zweispaltig).
@Composable
private fun WelcomeListContent(
    uiState: WelcomeUiState,
    onActionClick: (WelcomeAction) -> Unit,
    onProjectEvent: (RecentProject, WelcomeUiEvent?) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = PROJECT_CARD_MIN_WIDTH.dp),
        modifier = Modifier.fillMaxSize().background(CfColors.canvas).statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = CfSpace.L),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.M),
        verticalArrangement = Arrangement.spacedBy(CfSpace.M),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { WelcomeHeader() }
        items(uiState.deletions, key = { "delete-${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { deletion ->
            DeletionProgress(deletion, Modifier.padding(horizontal = CfSpace.L))
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            CfGroup {
                actions.forEachIndexed { index, action ->
                    if (index > 0) HorizontalDivider(color = CfColors.border)
                    CfListRow(
                        title = stringRes(action.labelRes),
                        leading = { CfIconTile(action.icon, tint = action.tint()) },
                        onClick = { onActionClick(action) },
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = CfColors.textSecondary,
                            modifier = Modifier.padding(end = CfSpace.S),
                        )
                    }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            CfSectionHeader(stringRes(R.string.welcome_zuletzt_geoeffnet), count = uiState.recentProjects.size.takeIf { it > 0 })
        }
        if (uiState.recentProjects.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                CfEmptyState(
                    title = stringRes(R.string.welcome_keine_projekte),
                    icon = Icons.Filled.FolderOpen,
                    action = {
                        CfPrimaryButton(stringRes(R.string.welcome_action_new_project), { onActionClick(actions.first()) })
                    },
                )
            }
        } else {
            items(uiState.recentProjects, key = { it.id }) { project ->
                // Projekte im Projektstamm sind automatisch gelistet: nur löschbar; andere nur aus der Liste entfernbar.
                val autoListed = ProjectDiscovery.normalize(project.path) in uiState.autoListedPaths
                RecentProjectCard(
                    project = project,
                    canRemove = !autoListed,
                    canDelete = autoListed,
                    onClick = { onProjectEvent(project, null) },
                    onEvent = { onProjectEvent(project, it) },
                    modifier = Modifier.padding(horizontal = CfSpace.L),
                )
            }
        }
    }
}

@Composable
private fun WelcomeHeader() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = CfSpace.L, bottom = CfSpace.S),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Image(
                painter = painterResource(id = DesignSystemR.drawable.icon),
                contentDescription = stringRes(R.string.welcome_codeforge_mobile),
                modifier = Modifier.size(LOGO_SIZE.dp)
            )
            // Widmung: Basti sitzt neben dem Logo (dekorativ)
            BastiSprite(size = LOGO_SIZE.dp)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
            modifier = Modifier.padding(top = CfSpace.S),
        ) {
            Text(stringRes(R.string.welcome_codeforge_mobile), fontSize = TITLE_SP.sp, style = MaterialTheme.typography.titleLarge)
            val versionLabel = appVersionLabel(LocalContext.current)
            if (versionLabel.isNotEmpty()) CfBadge(versionLabel, CfColors.brand)
        }
        Text(
            stringRes(R.string.welcome_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = CfColors.textSecondary,
            modifier = Modifier.padding(top = CfSpace.Xs),
        )
    }
}

@Composable
private fun RecentProjectCard(
    project: RecentProject,
    canRemove: Boolean,
    canDelete: Boolean,
    onClick: () -> Unit,
    onEvent: (WelcomeUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val relativeTime = formatRelativeTime(project.lastOpenedEpochMillis)
    CfCard(modifier = modifier, onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(CfSpace.M)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.M)) {
            val workspace = WelcomeWorkspaces.isWorkspace(project)
            if (workspace) CfIconTile(Icons.Filled.Workspaces, tint = CfColors.brand) else ProjectInitials(project.name, INITIALS_SIZE)
            Column(modifier = Modifier.weight(1f)) {
                Text(project.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    project.path,
                    fontFamily = FontFamily.Monospace,
                    fontSize = PATH_SP.sp,
                    color = CfColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.StartEllipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S), modifier = Modifier.padding(top = CfSpace.Xs)) {
                    if (workspace) {
                        CfBadge(stringRes(R.string.welcome_ws_badge), CfColors.brand)
                        CfBadge(stringRes(R.string.welcome_ws_folder_count, project.moduleCount), CfColors.blueprint)
                    } else {
                        CfBadge(stringRes(R.string.welcome_module, project.moduleCount), CfColors.blueprint)
                    }
                    if (relativeTime.isNotBlank()) {
                        Text(relativeTime, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 1)
                    }
                }
            }
            ProjectMenu(project, canRemove, canDelete, onEvent)
        }
    }
}

// Einträge des Kontextmenüs: Öffnen, Einstellungen, Umbenennen, Duplizieren, Löschen, aus der Liste entfernen.
private fun projectMenuEntries(project: RecentProject, canRemove: Boolean, canDelete: Boolean): List<Pair<Int, WelcomeUiEvent>> = buildList {
    add(R.string.welcome_oeffnen to WelcomeUiEvent.RecentProjectOpened(project.id))
    if (!WelcomeWorkspaces.isWorkspace(project)) add(R.string.welcome_projekteinstellungen to WelcomeUiEvent.RecentProjectSettingsClicked(project.id))
    if (canDelete) {
        add(R.string.welcome_workspace_umbenennen to WelcomeUiEvent.ProjectNameRequested(project.id, ProjectNameKind.RENAME))
        add(R.string.welcome_workspace_duplizieren to WelcomeUiEvent.ProjectNameRequested(project.id, ProjectNameKind.DUPLICATE))
        val deleteLabel = if (WelcomeWorkspaces.isWorkspace(project)) R.string.welcome_ws_delete else R.string.welcome_projekt_loeschen
        add(deleteLabel to WelcomeUiEvent.RecentProjectDeleteRequested(project.id))
    }
    if (canRemove) add(R.string.welcome_aus_liste_entfernen to WelcomeUiEvent.RecentProjectRemoved(project.id))
}

// Kontextmenü einer Projektkarte.
@Composable
private fun ProjectMenu(project: RecentProject, canRemove: Boolean, canDelete: Boolean, onEvent: (WelcomeUiEvent) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        CfIconButton(Icons.Filled.MoreVert, stringRes(R.string.welcome_projekteinstellungen), { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = CfColors.panel) {
            val entries = projectMenuEntries(project, canRemove, canDelete)
            entries.forEach { (label, event) ->
                DropdownMenuItem(
                    text = { Text(stringRes(label), style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        expanded = false
                        onEvent(event)
                    },
                )
            }
        }
    }
}

// Initialen-Kachel eines Projekts.
@Composable
private fun ProjectInitials(name: String, size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .background(CfColors.brand.copy(alpha = INITIALS_ALPHA), RoundedCornerShape(CfRadius.Card)),
        contentAlignment = Alignment.Center,
    ) {
        Text(getProjectInitials(name), style = MaterialTheme.typography.titleSmall, color = CfColors.brand)
    }
}

@Composable
private fun RecentProjectDetailPane(
    project: RecentProject,
    canRemove: Boolean,
    canDelete: Boolean,
    onEvent: (WelcomeUiEvent) -> Unit,
) {
    val relativeTime = formatRelativeTime(project.lastOpenedEpochMillis)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CfColors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(CfSpace.L),
        verticalArrangement = Arrangement.spacedBy(CfSpace.M),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.M)) {
            ProjectInitials(project.name, DETAIL_INITIALS_SIZE)
            Column {
                Text(project.name, style = MaterialTheme.typography.titleLarge)
                if (relativeTime.isNotBlank()) {
                    Text(relativeTime, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
                }
            }
        }
        CfCard {
            Text(project.path, fontFamily = FontFamily.Monospace, fontSize = PATH_SP.sp, color = CfColors.textSecondary)
            Spacer(Modifier.size(CfSpace.S))
            CfBadge(stringRes(R.string.welcome_module, project.moduleCount), CfColors.blueprint)
        }
        CfPrimaryButton(stringRes(R.string.welcome_oeffnen), { onEvent(WelcomeUiEvent.RecentProjectOpened(project.id)) }, Modifier.fillMaxWidth())
        CfSecondaryButton(
            stringRes(R.string.welcome_projekteinstellungen),
            { onEvent(WelcomeUiEvent.RecentProjectSettingsClicked(project.id)) },
            Modifier.fillMaxWidth(),
        )
        if (canRemove) {
            CfSecondaryButton(
                stringRes(R.string.welcome_aus_liste_entfernen),
                { onEvent(WelcomeUiEvent.RecentProjectRemoved(project.id)) },
                Modifier.fillMaxWidth(),
            )
        }
        if (canDelete) {
            CfSecondaryButton(
                stringRes(R.string.welcome_workspace_umbenennen),
                { onEvent(WelcomeUiEvent.ProjectNameRequested(project.id, ProjectNameKind.RENAME)) },
                Modifier.fillMaxWidth(),
            )
            CfSecondaryButton(
                stringRes(R.string.welcome_workspace_duplizieren),
                { onEvent(WelcomeUiEvent.ProjectNameRequested(project.id, ProjectNameKind.DUPLICATE)) },
                Modifier.fillMaxWidth(),
            )
            CfSecondaryButton(
                stringRes(R.string.welcome_projekt_loeschen),
                { onEvent(WelcomeUiEvent.RecentProjectDeleteRequested(project.id)) },
                Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Initialen des Projektnamens für das Symbol. */
fun getProjectInitials(name: String): String {
    val clean = name.trim()
    if (clean.isEmpty()) return "?"
    val parts = clean.split('-', '_', ' ').filter { it.isNotBlank() }
    return if (parts.size >= 2) {
        "${parts[0].first().uppercase()}${parts[1].first().uppercase()}"
    } else {
        clean.take(2).uppercase()
    }
}

/** Formatiert den Zeitpunkt relativ („vor 2 Std.“). */
fun formatRelativeTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = (now - epochMillis).coerceAtLeast(0L)
    val minutes = diff / (1000 * 60)
    val hours = minutes / 60
    val days = hours / 24

    return when {
        minutes < 1 -> Res.string(R.string.welcome_relative_just_now)
        hours < 1 -> Res.string(R.string.welcome_relative_minutes, minutes)
        days < 1 -> Res.string(R.string.welcome_relative_hours, hours)
        else -> Res.string(R.string.welcome_relative_days, days)
    }
}

@Preview(name = "Kompakt Hell", showBackground = true)
@Composable
private fun WelcomeScreenPreviewLight() {
    MaterialTheme {
        WelcomeScreen(
            uiState = WelcomeUiState(
                recentProjects = listOf(
                    RecentProject("1", "CodeForgeMobile", "/home/CodeForgeMobile", System.currentTimeMillis() - 3600000, 5),
                    RecentProject("2", "KtorBackendService", "/home/KtorBackendService", System.currentTimeMillis() - 86400000, 2)
                ),
                isLoading = false
            ),
            onActionClick = {},
            onEvent = {}
        )
    }
}

@Preview(name = "Leerzustand Dunkel", showBackground = true)
@Composable
private fun WelcomeScreenPreviewEmptyDark() {
    MaterialTheme {
        WelcomeScreen(
            uiState = WelcomeUiState(
                recentProjects = emptyList(),
                isLoading = false
            ),
            onActionClick = {},
            onEvent = {}
        )
    }
}

private const val PROJECT_CARD_MIN_WIDTH = 320
private const val LOGO_SIZE = 56
private const val TITLE_SP = 18
private const val PATH_SP = 11
private const val INITIALS_SIZE = 40
private const val DETAIL_INITIALS_SIZE = 56
private const val INITIALS_ALPHA = 0.14f

// Fortschritt eines Löschvorgangs im Hintergrund (Anzahl gelöschter Einträge, unbestimmter Balken).
@Composable
private fun DeletionProgress(deletion: ProjectDeletion, modifier: Modifier = Modifier) {
    CfCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Text(
                stringRes(R.string.welcome_projekt_wird_geloescht, deletion.name),
                style = MaterialTheme.typography.titleSmall,
            )
            if (deletion.done) {
                LinearProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Text(
                stringRes(R.string.welcome_projekt_loeschen_fortschritt, deletion.deleted),
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary,
            )
        }
    }
}
