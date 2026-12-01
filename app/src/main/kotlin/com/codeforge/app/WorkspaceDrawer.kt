/**
 * Modul: :app
 * @author Thomas Schmid
 *
 * Inhalt des Projekt-Drawers: oben eine horizontal scrollbare Icon-Leiste (Files, Suche, Git,
 * Module, Plugins/Store, Terminal, Einstellungen — beliebig erweiterbar über [DrawerSection]), darunter das
 * Panel des gewählten Bereichs. „Navigations“-Bereiche (Terminal, Einstellungen) öffnen eine
 * eigene Route statt eines Panels.
 */
package com.codeforge.app

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.GridView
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
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.assetstudio.ui.AssetStudioPanel
import com.codeforge.feature.filetree.FileTreeRoute
import com.codeforge.feature.git.GitPanel
import com.codeforge.feature.layoutdesigner.files.LayoutFilesPanel
import com.codeforge.feature.modulemaker.ModuleMakerRoute
import com.codeforge.feature.agent.AgentRoute
import com.codeforge.feature.search.SearchRoute
import com.codeforge.feature.settings.store.StoreSidebarPanel

/** Bereiche der Drawer-Leiste. [isPanel] = false → öffnet stattdessen eine Route. */
enum class DrawerSection(@StringRes val labelRes: Int, val icon: ImageVector, val isPanel: Boolean = true) {
    FILES(R.string.drawer_files, Icons.Filled.Folder),
    SEARCH(R.string.drawer_search, Icons.Filled.Search),
    AGENT(R.string.drawer_agent, Icons.Filled.AutoAwesome),
    GIT(R.string.common_git, Icons.Filled.Source),
    MODULES(R.string.drawer_modules, Icons.Filled.CreateNewFolder),
    LAYOUTS(R.string.drawer_layouts, Icons.Filled.GridView),
    ASSETS(R.string.assetstudio_title, Icons.Filled.Brush),
    PLUGINS(R.string.drawer_plugins, Icons.Filled.Extension),
    THEME(R.string.drawer_themes, Icons.Filled.Palette, isPanel = false),
    PROJECT_INFO(R.string.projectinfo_title, Icons.Filled.Insights, isPanel = false),
    DEPENDENCIES(R.string.drawer_dependencies, Icons.Filled.AccountTree, isPanel = false),
    TERMINAL(R.string.settings_hub_terminal, Icons.Filled.Terminal, isPanel = false),
    SETTINGS(R.string.settings_hub_title, Icons.Filled.Settings, isPanel = false),
}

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
) {
    // Eigene Surface statt ModalDrawerSheet: dessen Maximalbreite (360 dp) ist für Git-Graph
    // und Trefferlisten zu schmal.
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val drawerWidth = if (permanent) PermanentDrawerWidth else minOf(screenWidth * 0.92f, MaxDrawerWidth)

    var selected by rememberSaveable { mutableStateOf(DrawerSection.FILES) }
    // Gewählte Plugin-Ansicht (`pluginId/viewId`); hat Vorrang vor [selected].
    var selectedPlugin by rememberSaveable { mutableStateOf<String?>(null) }
    val pluginViews by androidx.hilt.navigation.compose.hiltViewModel<PluginSidebarViewModel>().views.collectAsState()
    val activePlugin = pluginViews.firstOrNull { it.sidebarKey == selectedPlugin }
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

    Surface(
        modifier = modifier.fillMaxHeight().width(drawerWidth),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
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
            Column(Modifier.fillMaxSize()) {
                SectionRail(
                    selected = selected.takeIf { activePlugin == null },
                    pluginViews = pluginViews,
                    selectedPlugin = activePlugin?.sidebarKey,
                    onSelectPlugin = { selectedPlugin = it },
                    onSelect = { section ->
                        if (section.isPanel) {
                            selected = section
                            selectedPlugin = null
                        } else {
                            onCloseDrawer()
                            onNavigate(
                                when (section) {
                                    DrawerSection.TERMINAL -> Routes.TERMINAL
                                    DrawerSection.DEPENDENCIES -> Routes.dependencies(rootPath)
                                    DrawerSection.PROJECT_INFO -> Routes.projectInfo(rootPath)
                                    DrawerSection.THEME -> Routes.themeBuilder(rootPath)
                                    else -> Routes.SETTINGS
                                }
                            )
                        }
                    },
                )
                HorizontalDivider()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    if (activePlugin != null) {
                        PluginSidebarContent(activePlugin, rootPath, onCloseDrawer, onNavigate, Modifier.fillMaxSize())
                    } else {
                        when (selected) {
                            DrawerSection.FILES -> FileTreeRoute(
                                rootPath = rootPath,
                                onOpenFile = { onCloseDrawer() },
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
                            DrawerSection.TERMINAL, DrawerSection.SETTINGS, DrawerSection.DEPENDENCIES, DrawerSection.PROJECT_INFO,
                            DrawerSection.THEME -> Unit
                        }
                    }
                }
            }
            SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp))
        }
    }
}

/** Horizontal scrollbare Icon-Leiste; bei genug Platz passen alle Einträge, sonst wird gewischt. */
@Composable
private fun SectionRail(
    selected: DrawerSection?,
    pluginViews: List<com.codeforge.core.domain.extension.registry.Contribution<com.codeforge.libs.plugin_ui_api.PluginSidebarView>>,
    selectedPlugin: String?,
    onSelectPlugin: (String) -> Unit,
    onSelect: (DrawerSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Plugin-Symbole stehen hinter den eingebauten Bereichen (nach Themes), vor Projektinfo/Terminal/Einstellungen.
    val split = DrawerSection.entries.indexOf(DrawerSection.PROJECT_INFO)
    val before = DrawerSection.entries.take(split)
    val after = DrawerSection.entries.drop(split)
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
    ) {
        items(before, key = { it.name }) { section ->
            RailButton(section.icon, stringRes(section.labelRes), section == selected && section.isPanel) { onSelect(section) }
        }
        items(pluginViews, key = { "plugin:" + it.sidebarKey }) { view ->
            RailButton(view.value.icon, view.value.title, view.sidebarKey == selectedPlugin) { onSelectPlugin(view.sidebarKey) }
        }
        items(after, key = { it.name }) { section ->
            RailButton(section.icon, stringRes(section.labelRes), section == selected && section.isPanel) { onSelect(section) }
        }
    }
}
