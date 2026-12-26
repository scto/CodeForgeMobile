/**
 * Modul: :app
 * @author Thomas Schmid
 *
 * Inhalt des Projekt-Drawers (UI3): links eine senkrechte Icon-Leiste (Rail, 56 dp: Dateien, Suche, Agent, Git,
 * Module, Layouts, Asset Studio, Plugins, Plugin-Ansichten, Themes, Projekt-Info, Abhängigkeiten, Terminal; Einstellungen
 * unten fest), rechts das Panel des gewählten Bereichs mit Kopfzeile. „Navigations“-Bereiche (Terminal, Einstellungen) öffnen eine
 * eigene Route statt eines Panels.
 */
package com.codeforge.app

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.Res
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.agent.AgentRoute
import com.codeforge.feature.assetstudio.ui.AssetStudioPanel
import com.codeforge.feature.filetree.FileTreeRoute
import com.codeforge.feature.git.GitPanel
import com.codeforge.feature.layoutdesigner.files.LayoutFilesPanel
import com.codeforge.feature.modulemaker.ModuleMakerRoute
import com.codeforge.feature.search.SearchRoute
import com.codeforge.feature.settings.store.StoreSidebarPanel

/** Bereiche der Drawer-Leiste. [isPanel] = false → öffnet stattdessen eine Route. */
enum class DrawerSection(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val isPanel: Boolean = true,
    /** Panel zeichnet seinen UI3-Kopf selbst (sonst setzt ihn der Drawer). */
    val hasOwnHeader: Boolean = false,
) {
    FILES(R.string.drawer_files, Icons.Filled.Folder, hasOwnHeader = true),
    SEARCH(R.string.drawer_search, Icons.Filled.Search),
    AGENT(R.string.drawer_agent, Icons.Filled.AutoAwesome, hasOwnHeader = true),
    GIT(R.string.common_git, Icons.Filled.Source, hasOwnHeader = true),
    MODULES(R.string.drawer_modules, Icons.Filled.CreateNewFolder),
    LAYOUTS(R.string.drawer_layouts, Icons.Filled.GridView, hasOwnHeader = true),
    ASSETS(R.string.assetstudio_title, Icons.Filled.Brush),
    PLUGINS(R.string.drawer_plugins, Icons.Filled.Extension, hasOwnHeader = true),
    /** Sammel-Panel für alles, was nicht in der Rail steht (Schritt C, docs/design/UI-AUFRAEUMEN.md). */
    TOOLS(R.string.drawer_tools, Icons.Filled.Apps),
    THEME(R.string.drawer_themes, Icons.Filled.Palette, isPanel = false),
    PROJECT_INFO(R.string.projectinfo_title, Icons.Filled.Insights, isPanel = false),
    DEPENDENCIES(R.string.drawer_dependencies, Icons.Filled.AccountTree, isPanel = false),
    TERMINAL(R.string.settings_hub_terminal, Icons.Filled.Terminal, isPanel = false),
    SETTINGS(R.string.settings_hub_title, Icons.Filled.Settings, isPanel = false),
}

// Seitenleisten-Ansicht: gemerkte Ansicht des Workspace wiederherstellen, danach jede Änderung melden (Profile,
// Workspace-Zustand) und Wünsche `IdeNavTarget.SidebarView` (Profilwechsel) umsetzen. [onSelect] erhält Abschnitt oder
// Plugin-Ansicht (`pluginId/viewId`).
@Composable
private fun SidebarViewSync(
    rootPath: String,
    selected: DrawerSection,
    selectedPlugin: String?,
    onSelect: (DrawerSection?, String?) -> Unit,
) {
    val ideNavigation = androidx.hilt.navigation.compose.hiltViewModel<IdeNavigationViewModel>()
    var viewRestored by remember(rootPath) { mutableStateOf(false) }
    val apply: (String) -> Unit = { view ->
        val section = sidebarSectionOf(view)
        when {
            section != null -> onSelect(section, null)
            '/' in view -> onSelect(null, view)
        }
    }
    LaunchedEffect(rootPath) {
        ideNavigation.savedView(rootPath)?.let(apply)
        viewRestored = true
    }
    LaunchedEffect(selected, selectedPlugin, viewRestored) {
        if (viewRestored) ideNavigation.reportActiveView(selectedPlugin ?: selected.name.lowercase(), rootPath)
    }
    LaunchedEffect(ideNavigation) {
        ideNavigation.requests.collect { target ->
            (target as? com.codeforge.core.domain.extension.ide.IdeNavTarget.SidebarView)?.id?.let(apply)
        }
    }
}

/** Eingebaute Panel-Ansicht zum Namen [id] (`files`, `git`, …), sonst `null`. */
internal fun sidebarSectionOf(id: String): DrawerSection? =
    DrawerSection.entries.firstOrNull { it.isPanel && it.name.equals(id, ignoreCase = true) }

private val MaxDrawerWidth = 420.dp
private val PermanentDrawerWidth = 360.dp

/** Seitenleiste des Arbeitsbereichs. */
@Composable
fun WorkspaceDrawer(
    rootPath: String,
    onCloseDrawer: () -> Unit,
    onNavigate: (route: String) -> Unit,
    onOpenGitSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** `null`, wenn X2C abgeschaltet ist (Menüeinträge ausgeblendet). */
    onConvertLayout: ((path: String?) -> Unit)? = null,
    /** true = dauerhaft sichtbar (Expanded-Breite): feste Breite, keine runden Ecken. */
    permanent: Boolean = false,
    /** Vom Editor übergebener Kontext: öffnet das Agent-Panel und hängt ihn an die nächste Nachricht. */
    agentAttachment: com.codeforge.core.domain.agent.AgentAttachment? = null,
    onAgentAttachmentConsumed: () -> Unit = {},
    /** „Öffnen mit …“ aus dem Dateibaum. */
    onOpenWith: (path: String) -> Unit = {},
    /** Datei wurde im Dateibaum geöffnet (Plugin-Editor mit Vorrang prüfen). */
    onFileOpened: (path: String) -> Unit = {},
) {
    // Eigene Surface statt ModalDrawerSheet: dessen Maximalbreite (360 dp) ist für Git-Graph
    // und Trefferlisten zu schmal.
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val drawerWidth = if (permanent) PermanentDrawerWidth else minOf(screenWidth * 0.92f, MaxDrawerWidth)

    var selected by rememberSaveable { mutableStateOf(DrawerSection.FILES) }
    // Gewählte Plugin-Ansicht (`pluginId/viewId`); hat Vorrang vor [selected].
    var selectedPlugin by rememberSaveable { mutableStateOf<String?>(null) }
    val sidebarVm = androidx.hilt.navigation.compose.hiltViewModel<PluginSidebarViewModel>()
    val pluginViews by sidebarVm.views.collectAsState()
    val railOrder by sidebarVm.railOrder.collectAsState()
    val pinned by sidebarVm.pinned.collectAsState()
    val explicitRail by sidebarVm.explicitRail.collectAsState()
    val placements by sidebarVm.placements.collectAsState()
    // API 10: Orte und `when` der Plugin-Ansichten (Reiter in Dateien/Suche/Git, Rail, verborgen).
    val placementLayout = rememberPlacementLayout(rootPath, placements)
    val railSplit = remember(railOrder, pinned, explicitRail, placementLayout) {
        RailPolicy.split(railOrder, pinned, explicitRail, placementLayout)
    }
    val activePlugin = pluginViews.firstOrNull { it.sidebarKey == selectedPlugin }
    // Workspace-Zustand und Profile: Ansicht wiederherstellen, melden und auf Wunsch wechseln.
    SidebarViewSync(rootPath, selected, selectedPlugin) { section, plugin ->
        if (section != null) selected = section
        selectedPlugin = plugin
    }
    LaunchedEffect(agentAttachment) {
        if (agentAttachment != null) {
            selected = DrawerSection.AGENT
            selectedPlugin = null
        }
    }
    val snackbar = remember { SnackbarHostState() }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); message = null }
    }

    val openSection: (DrawerSection) -> Unit = { section ->
        if (section.isPanel) {
            selected = section
            selectedPlugin = null
        } else {
            onCloseDrawer()
            onNavigate(sectionRoute(section, rootPath))
        }
    }
    val toolsActive = isToolsActive(selected, activePlugin?.sidebarKey, railSplit.rail.mapTo(HashSet()) { it.id })

    Surface(
        modifier = modifier.fillMaxHeight().width(drawerWidth),
        color = com.codeforge.ui3.CfColors.panel,
        shape = if (permanent) RectangleShape else RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
    ) {
        // Edge-to-Edge: Drawer zeichnet unter die Systemleisten, Inhalt hält Abstand (Status-/Navigationsleiste, Cutout, IME).
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.Start,
                    ),
                ),
        ) {
            Row(Modifier.fillMaxSize()) {
                SectionRail(
                    selected = selected.takeIf { activePlugin == null && !toolsActive },
                    rail = railSplit.rail,
                    toolsActive = toolsActive,
                    pluginViews = pluginViews,
                    selectedPlugin = activePlugin?.sidebarKey,
                    onSelectPlugin = { selectedPlugin = it },
                    onSelect = openSection,
                )
                Column(Modifier.weight(1f).fillMaxHeight()) {
                // Plugin-Ansichten mit `container: files|search|git` erscheinen als Reiter des eingebauten Panels.
                val panelViews = if (activePlugin == null) panelViewsOf(selected, placementLayout, pluginViews) else emptyList()
                var panelTab by rememberSaveable(selected) { mutableStateOf<String?>(null) }
                val panelView = panelViews.firstOrNull { it.sidebarKey == panelTab }
                if (panelViews.isNotEmpty()) {
                    PanelTabs(stringRes(selected.labelRes), panelViews, panelView?.sidebarKey) { panelTab = it }
                }
                // Panels ohne eigene Kopfzeile bekommen den UI3-Kopf vom Drawer (bis zu ihrer eigenen Umstellung).
                panelHeader(selected, activePlugin?.value?.title, panelView != null)?.let { com.codeforge.ui3.CfPanelHeader(it) }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val pluginContent = activePlugin ?: panelView
                    if (pluginContent != null) {
                        PluginSidebarContent(pluginContent, rootPath, onCloseDrawer, onNavigate, Modifier.fillMaxSize())
                    } else {
                        when (selected) {
                            DrawerSection.FILES -> FileTreeRoute(
                                rootPath = rootPath,
                                onOpenFile = { path ->
                                    onCloseDrawer()
                                    onFileOpened(path)
                                },
                                onOpenWith = { path ->
                                    onCloseDrawer()
                                    onOpenWith(path)
                                },
                                onOpenApkAnalyzer = { path ->
                                    onCloseDrawer()
                                    onNavigate(Routes.apkAnalyzer(path))
                                },
                                onScanHardcodedStrings = { path ->
                                    onCloseDrawer()
                                    onNavigate(Routes.hardcodedStrings(path, rootPath))
                                },
                                onConvertLayoutToCompose = onConvertLayout?.let { convert ->
                                    { path: String ->
                                        onCloseDrawer()
                                        convert(path)
                                    }
                                }
                            )
                            DrawerSection.SEARCH -> SearchRoute(
                                rootPath = rootPath,
                                onMatchOpened = onCloseDrawer,
                                onMessage = { message = it },
                            )
                            DrawerSection.AGENT -> AgentRoute(
                                rootPath = rootPath,
                                attachment = agentAttachment,
                                onAttachmentConsumed = onAgentAttachmentConsumed,
                            )
                            DrawerSection.GIT -> GitPanel(
                                repoPath = rootPath,
                                onFileOpened = onCloseDrawer,
                                onOpenSettings = {
                                    onCloseDrawer()
                                    onOpenGitSettings()
                                },
                            )
                            DrawerSection.MODULES -> ModuleMakerRoute(
                                rootPath = rootPath,
                                onFileOpened = onCloseDrawer,
                                onMessage = { message = it },
                            )
                            DrawerSection.LAYOUTS -> LayoutFilesPanel(
                                rootPath = rootPath,
                                onOpenDesigner = { path ->
                                    onCloseDrawer()
                                    onNavigate(Routes.layoutDesigner(path))
                                },
                                onConvertLayoutsToCompose = onConvertLayout?.let { convert ->
                                    {
                                        onCloseDrawer()
                                        convert(null)
                                    }
                                }
                            )
                            DrawerSection.ASSETS -> AssetStudioPanel(
                                onAction = { action ->
                                    onCloseDrawer()
                                    onNavigate(Routes.assetStudio(rootPath, action.name))
                                }
                            )
                            DrawerSection.PLUGINS -> StoreSidebarPanel(
                                onOpenStore = {
                                    onCloseDrawer()
                                    onNavigate(Routes.SETTINGS_STORE)
                                },
                                onMessage = { message = it },
                            )
                            DrawerSection.TOOLS -> ToolsContent(
                                railOrder = railOrder,
                                more = railSplit.more,
                                pinned = pinned,
                                pluginViews = pluginViews,
                                onOpenSection = openSection,
                                onOpenPlugin = { selectedPlugin = it },
                                onTogglePin = { id -> message = pinMessage(sidebarVm.togglePin(id), wasPinned = id in pinned) },
                            )
                            DrawerSection.TERMINAL, DrawerSection.SETTINGS, DrawerSection.DEPENDENCIES, DrawerSection.PROJECT_INFO,
                            DrawerSection.THEME -> Unit
                        }
                    }
                }
                }
            }
            SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp))
        }
    }
}

/** Senkrechte Icon-Leiste (Rail, 56 dp, Arbeitsfläche + Haarlinie); Einstellungen unten fest. */
@Composable
private fun SectionRail(
    selected: DrawerSection?,
    rail: List<RailEntry>,
    toolsActive: Boolean,
    pluginViews: List<com.codeforge.core.domain.extension.registry.Contribution<com.codeforge.libs.plugin_ui_api.PluginSidebarView>>,
    selectedPlugin: String?,
    onSelectPlugin: (String) -> Unit,
    onSelect: (DrawerSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Kern-Panels und angeheftete Einträge; alles andere im Panel „Werkzeuge“ (Theme, Projekt-Info, Abhängigkeiten dort).
    val panels = DrawerSection.entries.filter { it.isPanel && it != DrawerSection.TOOLS }
    Row(modifier.fillMaxHeight()) {
        Column(
            Modifier.width(56.dp).fillMaxHeight().background(com.codeforge.ui3.CfColors.canvas),
        ) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
                // Reihenfolge und Sichtbarkeit aus dem Layout (settings.json/workspace.json → workbench).
                rail.forEach { entry ->
                    val section = panels.firstOrNull { it.railId == entry.id }
                    val view = pluginViews.firstOrNull { it.sidebarKey == entry.id }
                    when {
                        section != null -> RailButton(section.icon, stringRes(section.labelRes), section == selected) { onSelect(section) }
                        view != null -> RailButton(
                            WorkbenchIcons.byName(entry.icon) ?: view.value.icon,
                            entry.title ?: view.value.title,
                            view.sidebarKey == selectedPlugin,
                        ) { onSelectPlugin(view.sidebarKey) }
                    }
                }
                RailButton(DrawerSection.TOOLS.icon, stringRes(DrawerSection.TOOLS.labelRes), toolsActive) { onSelect(DrawerSection.TOOLS) }
                HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = com.codeforge.ui3.CfColors.border)
                RailButton(DrawerSection.TERMINAL.icon, stringRes(DrawerSection.TERMINAL.labelRes), selected = false) {
                    onSelect(DrawerSection.TERMINAL)
                }
            }
            RailButton(DrawerSection.SETTINGS.icon, stringRes(DrawerSection.SETTINGS.labelRes), selected = false) {
                onSelect(DrawerSection.SETTINGS)
            }
            Spacer(Modifier.height(6.dp))
        }
        androidx.compose.foundation.layout.Box(
            Modifier.width(com.codeforge.ui3.CfSize.Hairline).fillMaxHeight().background(com.codeforge.ui3.CfColors.border),
        )
    }
}

// Kacheln des Werkzeuge-Panels: eingebaute Panels und Plugin-Ansichten außerhalb der Rail (angeheftete auch, damit sie sich
// lösen lassen) sowie die Routen Theme, Projekt-Info und Abhängigkeiten.
@Composable
private fun ToolsContent(
    railOrder: List<RailEntry>,
    more: List<RailEntry>,
    pinned: Set<String>,
    pluginViews: List<com.codeforge.core.domain.extension.registry.Contribution<com.codeforge.libs.plugin_ui_api.PluginSidebarView>>,
    onOpenSection: (DrawerSection) -> Unit,
    onOpenPlugin: (String) -> Unit,
    onTogglePin: (String) -> Unit,
) {
    val moreIds = more.mapTo(HashSet()) { it.id }
    val candidates = railOrder.filter { it.id in moreIds || it.id in pinned }
    val sections = DrawerSection.entries.associateBy { it.railId }
    val tools = candidates.mapNotNull { entry ->
        sections[entry.id]?.let { ToolTile(entry.id, stringRes(it.labelRes), it.icon, entry.id, entry.id in pinned, selected = false) }
    } + listOf(DrawerSection.THEME, DrawerSection.PROJECT_INFO, DrawerSection.DEPENDENCIES).map {
        ToolTile(it.railId, stringRes(it.labelRes), it.icon, pinId = null, pinned = false, selected = false)
    }
    val extensions = candidates.mapNotNull { entry ->
        pluginViews.firstOrNull { it.sidebarKey == entry.id }?.let { view ->
            ToolTile(
                entry.id,
                entry.title ?: view.value.title,
                WorkbenchIcons.byName(entry.icon) ?: view.value.icon,
                entry.id,
                entry.id in pinned,
                selected = false,
            )
        }
    }
    WorkspaceToolsPanel(
        tools = tools,
        extensions = extensions,
        onOpen = { tile ->
            val section = sections[tile.key]
            if (section != null) onOpenSection(section) else onOpenPlugin(tile.key)
        },
        onTogglePin = { tile -> tile.pinId?.let(onTogglePin) },
    )
}

// Route der Abschnitte, die kein Panel sind.
private fun sectionRoute(section: DrawerSection, rootPath: String): String = when (section) {
    DrawerSection.TERMINAL -> Routes.TERMINAL
    DrawerSection.DEPENDENCIES -> Routes.dependencies(rootPath)
    DrawerSection.PROJECT_INFO -> Routes.projectInfo(rootPath)
    DrawerSection.THEME -> Routes.themeBuilder(rootPath)
    else -> Routes.SETTINGS
}

// „Werkzeuge“ markiert, wenn es selbst offen ist oder die offene Ansicht nicht in der Rail steht.
private fun isToolsActive(selected: DrawerSection, activePluginKey: String?, railIds: Set<String>): Boolean = when {
    selected == DrawerSection.TOOLS && activePluginKey == null -> true
    activePluginKey != null -> activePluginKey !in railIds
    else -> selected.isPanel && selected.railId !in railIds
}

// Rückmeldung nach dem Anheften/Lösen.
private fun pinMessage(changed: Boolean, wasPinned: Boolean): String = when {
    !changed -> Res.string(R.string.tools_pin_limit, RailPolicy.MAX_PINNED)
    wasPinned -> Res.string(R.string.tools_unpinned)
    else -> Res.string(R.string.tools_pinned)
}

// Orte der Plugin-Ansichten im aktuellen Projekt; Dateiprüfungen für `when` laufen im Hintergrund.
@Composable
private fun rememberPlacementLayout(
    rootPath: String,
    placements: List<com.codeforge.core.domain.extension.Resolved<com.codeforge.core.domain.extension.ViewPlacement>>,
): com.codeforge.core.domain.extension.ViewPlacementLayout {
    val layout by androidx.compose.runtime.produceState(com.codeforge.core.domain.extension.ViewPlacementLayout(), rootPath, placements) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val ctx = com.codeforge.core.domain.extension.ViewWhenContext.forProject(rootPath, placements.map { it.item.whenClause })
            com.codeforge.core.domain.extension.ViewPlacementLayout.compute(placements, ctx)
        }
    }
    return layout
}

// Plugin-Ansichten, die als Reiter im Panel [section] stehen.
private fun panelViewsOf(
    section: DrawerSection,
    layout: com.codeforge.core.domain.extension.ViewPlacementLayout,
    views: List<com.codeforge.core.domain.extension.registry.Contribution<com.codeforge.libs.plugin_ui_api.PluginSidebarView>>,
): List<com.codeforge.core.domain.extension.registry.Contribution<com.codeforge.libs.plugin_ui_api.PluginSidebarView>> =
    layout.panels[section.railId].orEmpty().mapNotNull { key -> views.firstOrNull { it.sidebarKey == key } }

// Kopf des Panels: Plugin-Titel, keiner bei eigenem Kopf oder Plugin-Reiter, sonst Name des Abschnitts.
@Composable
private fun panelHeader(section: DrawerSection, pluginTitle: String?, pluginTab: Boolean): String? = when {
    pluginTitle != null -> pluginTitle
    pluginTab || section.hasOwnHeader -> null
    else -> stringRes(section.labelRes)
}

// Reiter über einem eingebauten Panel: erst das Panel selbst, dann die zugeordneten Plugin-Ansichten.
@Composable
private fun PanelTabs(
    builtinTitle: String,
    views: List<com.codeforge.core.domain.extension.registry.Contribution<com.codeforge.libs.plugin_ui_api.PluginSidebarView>>,
    selectedKey: String?,
    onSelect: (String?) -> Unit,
) {
    val tabs = listOf(com.codeforge.ui3.CfTab(builtinTitle)) + views.map { com.codeforge.ui3.CfTab(it.value.title) }
    val index = views.indexOfFirst { it.sidebarKey == selectedKey } + 1
    com.codeforge.ui3.CfTabs(tabs = tabs, selected = index, onSelect = { i -> onSelect(views.getOrNull(i - 1)?.sidebarKey) })
}
