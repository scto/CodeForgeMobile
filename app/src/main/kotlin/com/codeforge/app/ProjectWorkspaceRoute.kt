/**
 * Modul: :app
 * @author Thomas Schmid
 *
 * Projekt-Arbeitsbereich: Editor (+ ggf. Compose-Preview-Tab) als Hauptbildschirm, Bonsai-
 * Dateibaum (:feature:filetree) als [ModalNavigationDrawer]-Inhalt — ersetzt die vorherige
 * eigenständige Vollbild-Route für den Dateibaum. Komposition auf :app-Ebene, da
 * :feature:filetree und :feature:editor laut Dependency-Regel nicht direkt voneinander
 * abhängen dürfen (Kommunikation läuft über :core:navigation, siehe OpenFileRequestBridge).
 */
package com.codeforge.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.TooltipIconButton
import com.codeforge.core.ui.rememberIsExpandedWidth
import com.codeforge.feature.build.BuildBottomSheet
import com.codeforge.feature.build.BuildTab
import com.codeforge.feature.build.BuildToolbarActions
import com.codeforge.feature.build.BuildUiEffect
import com.codeforge.feature.build.BuildUiIntent
import com.codeforge.feature.build.BuildViewModel
import com.codeforge.feature.build.rememberBuildTextActions
import com.codeforge.feature.composepreview.ComposePreviewRoute
import com.codeforge.feature.debug.DebugBottomSheet
import com.codeforge.feature.dependencyupdates.DependencyUpdatesHost
import com.codeforge.feature.editor.EditorRoute
import com.codeforge.feature.editor.EditorViewModel
import com.codeforge.feature.j2k.J2kIntent
import com.codeforge.feature.j2k.J2kViewModel
import com.codeforge.feature.j2k.ui.J2kDialog
import com.codeforge.feature.x2c.X2cEffect
import com.codeforge.feature.x2c.X2cIntent
import com.codeforge.feature.x2c.X2cViewModel
import com.codeforge.feature.x2c.ui.X2cDialog
import com.codeforge.feature.x2c.ui.X2cProgressScreen
import com.codeforge.feature.x2c.ui.X2cResultScreen
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSize
import kotlinx.coroutines.launch

/** Route des Arbeitsbereichs: Editor, Dateibaum, Build, Terminal und Git. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectWorkspaceRoute(
    modifier: Modifier = Modifier,
    rootPath: String,
    onNavigate: (String) -> Unit,
    onOpenGitSettings: () -> Unit
) {
    val permanentDrawer = rememberIsExpandedWidth()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var agentAttachment by remember { mutableStateOf<com.codeforge.core.domain.agent.AgentAttachment?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val bridgeViewModel: ComposablePreviewBridgeViewModel = hiltViewModel()
    val ideNavigation: IdeNavigationViewModel = hiltViewModel()
    val activeFile by bridgeViewModel.activeFile.collectAsState()

    val buildViewModel: BuildViewModel = hiltViewModel()
    val editorViewModel: EditorViewModel = hiltViewModel()
    val j2kViewModel: J2kViewModel = hiltViewModel()
    val x2cViewModel: X2cViewModel = hiltViewModel()

    val buildState by buildViewModel.uiState.collectAsState()
    val j2kState by j2kViewModel.uiState.collectAsState()
    val x2cState by x2cViewModel.uiState.collectAsState()
    val converters by editorViewModel.converters.collectAsState()
    // Debugger nur mit installiertem und aktiviertem Debugger-Plugin (contributes.features: debugger).
    val debuggerEnabled by editorViewModel.debuggerEnabled.collectAsState()
    // X2C abgeschaltet → keine Menüeinträge im Dateibaum und in der Layout-Liste.
    val convertLayout: ((String?) -> Unit)? = if (converters.x2c) {
        { layoutPath ->
            x2cViewModel.handleIntent(
                X2cIntent.ScanProject(projectPath = rootPath, manualTrigger = true, preselectedLayout = layoutPath)
            )
        }
    } else {
        null
    }

    // Erst nach der Indexierungs-Entscheidung (LaunchedEffect unten) für den Auto-Scan freigegeben.
    var x2cScannedForProject by remember(rootPath) { mutableStateOf(true) }
    var showBuildSheet by remember { mutableStateOf(false) }
    var openToolWindow by remember { mutableStateOf<Pair<String, String>?>(null) }
    // Plugin-API 5 / Befehl `cfm.navigate.build`: Build-Panel öffnen.
    LaunchedEffect(ideNavigation) {
        ideNavigation.requests.collect { target ->
            when (target) {
                com.codeforge.core.domain.extension.ide.IdeNavTarget.BuildPanel -> showBuildSheet = true
                is com.codeforge.core.domain.extension.ide.IdeNavTarget.PluginToolWindow -> openToolWindow = target.pluginId to target.toolWindowId
                else -> Unit
            }
        }
    }
    // API 5: Werkzeugfenster eines Plugins als Blatt.
    openToolWindow?.let { (pluginId, id) ->
        val pluginUi: PluginUiHostViewModel = hiltViewModel()
        val window = pluginUi.toolWindow(pluginId, id)
        if (window == null) {
            openToolWindow = null
        } else {
            PluginToolWindowSheet(pluginId, window, onDismiss = { openToolWindow = null })
        }
    }
    var showDebugSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val safeNavigate: (String) -> Unit = { targetRoute ->
        if (targetRoute == Routes.WELCOME) {
            editorViewModel.requestClose { onNavigate(targetRoute) }
        } else {
            onNavigate(targetRoute)
        }
    }

    BackHandler {
        editorViewModel.requestClose {
            onNavigate(Routes.WELCOME)
        }
    }

    LaunchedEffect(rootPath) {
        buildViewModel.connectProject(rootPath)
        // Automatische Indexierung aus: weder Java→Kotlin- noch XML→Compose-Scan beim Öffnen.
        // Abgeschaltete Konverter (Editor-Einstellungen) scannen nicht.
        if (editorViewModel.isProjectIndexingEnabled()) {
            val toggles = editorViewModel.converterToggles()
            x2cScannedForProject = !toggles.x2c
            if (toggles.j2k) j2kViewModel.handleIntent(J2kIntent.ScanProject(rootPath, manualTrigger = false))
        }
    }

    // Task 52.2.3: Sequenziertes Prompting: Nur ein Dialog zur Zeit.
    // Fragt Task 50 (Java -> Kotlin) gerade, kommt dieser Dialog erst danach.
    LaunchedEffect(rootPath, j2kState.isScanning, j2kState.showDialog) {
        if (!j2kState.isScanning && !j2kState.showDialog && !x2cScannedForProject) {
            x2cScannedForProject = true
            x2cViewModel.handleIntent(X2cIntent.ScanProject(rootPath, manualTrigger = false))
        }
    }

    LaunchedEffect(x2cViewModel) {
        x2cViewModel.effects.collect { effect ->
            when (effect) {
                is X2cEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message.resolve())
                // Das Ergebnis liegt über dem Editor; zum Anzeigen der Datei zuerst schließen (über die Symbolleiste wieder aufrufbar).
                is X2cEffect.NavigateToFile -> x2cViewModel.handleIntent(X2cIntent.DismissResult)
            }
        }
    }

    val buildTextActions = rememberBuildTextActions { message ->
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(buildViewModel) {
        buildViewModel.effects.collect { effect ->
            when (effect) {
                is BuildUiEffect.CopyToClipboard -> buildTextActions.copy(effect.text)
                is BuildUiEffect.ShareText -> buildTextActions.share(effect.text, effect.title)
                is BuildUiEffect.SaveText -> buildTextActions.save(effect.text, effect.fileName)
                is BuildUiEffect.ShowSnackbar -> {
                    val isFailure = effect.message == Res.string(R.string.build_fehlgeschlagen)
                    val actionLabel = if (isFailure) Res.string(R.string.build_probleme_anzeigen) else null
                    val result = snackbarHostState.showSnackbar(
                        message = effect.message,
                        actionLabel = actionLabel
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        buildViewModel.handleIntent(BuildUiIntent.SelectTab(BuildTab.PROBLEMS))
                        showBuildSheet = true
                    }
                }
                is BuildUiEffect.OpenEditorAt -> {
                    showBuildSheet = false
                }
                is BuildUiEffect.LaunchIntent -> {
                    context.startActivity(effect.intent)
                }
                BuildUiEffect.ShowPanel -> showBuildSheet = true
                is BuildUiEffect.OpenApkAnalyzer -> {
                    showBuildSheet = false
                    onNavigate(Routes.apkAnalyzer(effect.apkPath))
                }
            }
        }
    }

    // Prüft beim Öffnen des Projekts (Neu/Clone/Import/Wieder-Öffnen — alle führen hierher) im
    // Hintergrund auf Dependency-Updates und zeigt bei Treffern den Dismiss/Ask later/Update-Dialog.
    DependencyUpdatesHost(rootPath = rootPath)

    // Scaffold-Inhalt: TopAppBar + Editor. Das Scaffold konsumiert die Insets (Status-/Navigationsleiste),
    // damit verschachtelte Scaffolds im Editor nicht doppelt padden; imePadding hält Tastatur-Eingaben sichtbar.
    val workspaceContent: @Composable (Modifier) -> Unit = { contentModifier ->
        Scaffold(
            modifier = contentModifier,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            // Leiste unten: Build-Ausgabe, Logcat, Probleme (ausgeblendet, solange die Tastatur offen ist)
            bottomBar = { WorkspaceBottomBar(buildState) { showBuildSheet = true } },
            topBar = {
                TopAppBar(
                    title = {
                        // Projektname ▾: Workspace-Profile wechseln, speichern, löschen.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            WorkspaceProfileTitle(
                                rootPath = rootPath,
                                title = rootPath.substringAfterLast('/').ifBlank { Res.string(R.string.common_projekt) },
                                onMessage = { msg -> coroutineScope.launch { snackbarHostState.showSnackbar(msg) } },
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            // Eingeschränkter Modus (Workspace-Vertrauen) und Rückfrage beim ersten Öffnen.
                            WorkspaceTrustBadge(rootPath)
                        }
                    },
                    expandedHeight = CfSize.Bar,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = CfColors.panel,
                        navigationIconContentColor = CfColors.textSecondary,
                        actionIconContentColor = CfColors.textSecondary,
                    ),
                    navigationIcon = {
                        if (!permanentDrawer) {
                            TooltipIconButton(onClick = { coroutineScope.launch { drawerState.open() } }, label = stringRes(R.string.app_menue_oeffnen)) {
                                Icon(Icons.Filled.Menu, contentDescription = stringRes(R.string.app_menue_oeffnen))
                            }
                        }
                    },
                    actions = {
                        if (converters.x2c) {
                            TooltipIconButton(onClick = {
                                x2cViewModel.handleIntent(
                                    X2cIntent.ScanProject(
                                        projectPath = rootPath,
                                        manualTrigger = true
                                    )
                                )
                            },
                                label = stringRes(R.string.x2c_menu_convert_layouts)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Transform,
                                    contentDescription = stringRes(R.string.x2c_menu_convert_layouts)
                                )
                            }
                        }
                        if (converters.x2c && x2cState.hasHiddenResult()) {
                            TooltipIconButton(onClick = { x2cViewModel.handleIntent(X2cIntent.ShowResult) }, label = stringRes(R.string.x2c_result_title)) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = stringRes(R.string.x2c_result_title)
                                )
                            }
                        }
                        if (debuggerEnabled) {
                            TooltipIconButton(onClick = { showDebugSheet = true }, label = stringRes(R.string.debug_title)) {
                                Icon(
                                    imageVector = Icons.Default.BugReport,
                                    contentDescription = stringRes(R.string.debug_title)
                                )
                            }
                        }
                        // Start (Variante bauen, installieren, starten), Tasks, Ausgabe – kein Platz im Editor nötig.
                        BuildToolbarActions(
                            state = buildState,
                            onIntent = buildViewModel::handleIntent,
                            onOpenOutput = { showBuildSheet = true }
                        )
                    }
                )
            }
        ) { padding ->
            // Fester Bereich zwischen Symbolleiste und Editor: Meldungsleiste (Installationen, Plugins,
            // Sprachserver) – verdeckt weder die Knöpfe oben noch den Editor.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding(),
            ) {
                AppMessageBarInline()
                EditorWithPreviewHost(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    hasComposables = activeFile?.composableFunctionNames?.isNotEmpty() == true,
                    editorContent = { EditorRoute(
                            projectRootPath = rootPath,
                            onNavigate = safeNavigate,
                            onAskAgent = { attachment ->
                                agentAttachment = attachment
                                if (!permanentDrawer) coroutineScope.launch { drawerState.open() }
                            },
                        ) },
                    previewContent = { ComposePreviewRoute() },
                    showPreviewRequests = bridgeViewModel.showRequests
                )
            }
        }
    }

    // Phase 3: „Öffnen mit …“ und Plugin-Editoren mit Vorrang (EditorProvider.contentId).
    var openWithPath by remember { mutableStateOf<String?>(null) }
    var openedPath by remember { mutableStateOf<String?>(null) }
    OpenWithHost(
        openWithPath = openWithPath,
        openedPath = openedPath,
        onDone = { openWithPath = null },
        onOpenedHandled = { openedPath = null },
    )

    if (permanentDrawer) {
        // Expanded (>= 840dp): Drawer dauerhaft neben dem Editor.
        Row(modifier = modifier.fillMaxSize()) {
            WorkspaceDrawer(
                rootPath = rootPath,
                onCloseDrawer = {},
                onNavigate = safeNavigate,
                onOpenGitSettings = onOpenGitSettings,
                onConvertLayout = convertLayout,
                permanent = true,
                agentAttachment = agentAttachment,
                onAgentAttachmentConsumed = { agentAttachment = null },
                onOpenWith = { openWithPath = it },
                onFileOpened = { openedPath = it },
            )
            workspaceContent(
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
            )
        }
    } else {
        ModalNavigationDrawer(
            modifier = modifier.fillMaxSize(),
            drawerState = drawerState,
            // Geschlossen öffnet nur die Menü-Taste den Dateibaum: ein Wisch im Editor (Scrollen, Text markieren)
            // zog sonst ständig den Drawer herein. Offen lässt er sich weiter per Wischen oder Tippen daneben schließen.
            gesturesEnabled = drawerState.isOpen,
            drawerContent = {
                WorkspaceDrawer(
                    rootPath = rootPath,
                    onCloseDrawer = { coroutineScope.launch { drawerState.close() } },
                    onNavigate = safeNavigate,
                    onOpenGitSettings = onOpenGitSettings,
                    onConvertLayout = convertLayout,
                    agentAttachment = agentAttachment,
                    onAgentAttachmentConsumed = { agentAttachment = null },
                    onOpenWith = { openWithPath = it },
                    onFileOpened = { openedPath = it },
                )
            }
        ) {
            workspaceContent(Modifier.fillMaxSize())
        }
    }

    if (showBuildSheet) {
        // Reiter aus Plugin-Ansichten (WorkbenchPoints.VIEW, BOTTOM_PANEL) mit Inhalt aus ihrem Werkzeugfenster.
        val workbenchVm = androidx.hilt.navigation.compose.hiltViewModel<PluginSidebarViewModel>()
        val bottomViews by workbenchVm.bottomViews.collectAsState()
        val toolWindows by workbenchVm.toolWindows.collectAsState()
        BuildBottomSheet(
            onDismissRequest = { showBuildSheet = false },
            viewModel = buildViewModel,
            extraTabs = bottomViews.map { com.codeforge.feature.build.BuildExtraTab("${it.pluginId}/${it.id}", it.title) },
            extraContent = { key, contentModifier ->
                val entry = bottomViews.firstOrNull { "${it.pluginId}/${it.id}" == key }
                val window = entry?.let { e -> toolWindows.firstOrNull { it.pluginId == e.pluginId && it.value.id == e.contentId } }
                window?.let { PluginToolWindowContent(it, onClose = { showBuildSheet = false }, modifier = contentModifier) }
            },
        )
    }

    if (showDebugSheet && debuggerEnabled) {
        DebugBottomSheet(
            projectRoot = rootPath,
            onDismissRequest = { showDebugSheet = false },
            onNavigateToSource = { _, _ ->
                showDebugSheet = false
            }
        )
    }

    J2kDialog(
        state = j2kState,
        onIntent = j2kViewModel::handleIntent
    )

    X2cDialog(
        state = x2cState,
        onIntent = x2cViewModel::handleIntent
    )

    // Task 52.11: Fortschritt und Ergebnis als Vollbild über dem Editor. Während des Laufs gilt Zurück nicht als Abbruch.
    if (x2cState.isConverting) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false
            )
        ) {
            X2cProgressScreen(state = x2cState, onIntent = x2cViewModel::handleIntent)
        }
    }
    if (x2cState.showResultScreen && x2cState.report != null) {
        Dialog(
            onDismissRequest = { x2cViewModel.handleIntent(X2cIntent.DismissResult) },
            properties = DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false
            )
        ) {
            X2cResultScreen(state = x2cState, onIntent = x2cViewModel::handleIntent)
        }
    }
}

// Ein X2C-Bericht liegt vor, wird aber gerade nicht angezeigt (Knopf zum erneuten Öffnen).
private fun com.codeforge.feature.x2c.X2cUiState.hasHiddenResult(): Boolean =
    report != null && !showResultScreen && !isConverting

// Leiste unten: Build-Ausgabe, Logcat, Probleme (ausgeblendet, solange die Tastatur offen ist).
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun WorkspaceBottomBar(state: com.codeforge.feature.build.BuildUiState, onOpen: () -> Unit) {
    if (!WindowInsets.isImeVisible) {
        com.codeforge.feature.build.BuildPanelHandle(state = state, onOpen = onOpen)
    }
}
