// Modul: :app
package com.codeforge.app

import androidx.lifecycle.viewModelScope
import com.codeforge.core.domain.config.IdeConfigRepository
import com.codeforge.core.domain.config.WorkbenchLayout
import com.codeforge.core.domain.config.WorkbenchLayoutPreset
import com.codeforge.libs.plugin_api.WorkbenchPoints
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.codeforge.core.domain.extension.registry.Contribution
import com.codeforge.core.domain.extension.registry.ExtensionRegistry
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginToolWindow
import com.codeforge.libs.plugin_api.WorkbenchViewLocation
import com.codeforge.libs.plugin_ui_api.PluginUiPoints
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** Seitenleisten-Ansichten der Plugins ([PluginUiPoints.SIDEBAR]), Rail-Einträge und Reiter des unteren Panels. */
@HiltViewModel
class PluginSidebarViewModel @Inject constructor(
    registry: ExtensionRegistry,
    config: IdeConfigRepository,
    builtinViews: BuiltinWorkbenchViews,
    builtinEditors: BuiltinEditors,
    private val pins: RailPinStore,
    contributions: com.codeforge.core.domain.extension.ContributionRepository,
    editorBridge: com.codeforge.core.domain.extension.ide.IdeEditorBridge,
) : ViewModel() {
    /**
     * Seitenleisten der Plugins plus erzeugte Einträge für Plugins ohne eigene Seitenleiste (Bildschirme,
     * Werkzeugfenster, Bereiche, Vorschauen der aktiven Datei) – siehe [GeneratedSidebarViews].
     */
    val views: StateFlow<List<Contribution<PluginSidebarView>>> = combine(
        registry.observe(PluginUiPoints.SIDEBAR),
        registry.observe(PluginUiPoints.SCREEN),
        registry.observe(PluginUiPoints.TOOL_WINDOW),
        registry.observe(com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints.PANEL),
        registry.observe(com.codeforge.libs.plugin_ui_api.PluginUiExtensionPoints.PREVIEW),
    ) { own, screens, tools, panels, previews ->
        own + GeneratedSidebarViews.build(own.mapTo(HashSet()) { it.pluginId }, screens, tools, panels, previews, editorBridge)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Werkzeugfenster der Plugins; Inhalt der Reiter im unteren Panel. */
    val toolWindows: StateFlow<List<Contribution<PluginToolWindow>>> = registry.observe(PluginUiPoints.TOOL_WINDOW)

    init {
        builtinViews.ensureRegistered()
        builtinEditors.ensureRegistered()
    }

    /**
     * Sichtbare Rail-Einträge in Reihenfolge: Ansichtsbeiträge ([WorkbenchPoints.VIEW]) samt eingebauter Panels und
     * Seitenleisten der API 5, angeordnet nach dem Layout aus settings.json/workspace.json bzw. einer Vorlage.
     */
    val railOrder: StateFlow<List<RailEntry>> = combine(
        views,
        registry.observe(WorkbenchPoints.VIEW),
        config.config,
        registry.observe(WorkbenchPoints.LAYOUT),
    ) { sidebar, viewContribs, c, layouts ->
        val entries = WorkbenchRail.entries(viewContribs, sidebar.map { it.sidebarKey })
        val presets = layouts.map { WorkbenchLayoutPreset(it.value.id, it.value.rail, it.value.hidden) }
        val byId = entries.associateBy { it.id }
        WorkbenchLayout.arrange(entries.map { it.id }, c.workbench, presets).mapNotNull(byId::get)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DrawerSection.entries.filter { it.isPanel && it != DrawerSection.TOOLS }.map { RailEntry(it.railId) })

    /** Angeheftete Rail-Einträge (höchstens [RailPolicy.MAX_PINNED]). */
    val pinned: StateFlow<Set<String>> = pins.pinned

    /** In `workbench.rail` ausdrücklich genannte Einträge (bleiben in der Rail). */
    val explicitRail: StateFlow<List<String>?> = config.config.map { it.workbench.rail }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Seit API 10: Orte der Plugin-Ansichten (`contributes.views`). */
    val placements: StateFlow<List<com.codeforge.core.domain.extension.Resolved<com.codeforge.core.domain.extension.ViewPlacement>>> =
        contributions.contributions.map { it.views }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Reiter des unteren Panels aus Plugin-Ansichten ([WorkbenchViewLocation.BOTTOM_PANEL]). */
    val bottomViews: StateFlow<List<BottomViewEntry>> = combine(registry.observe(WorkbenchPoints.VIEW), toolWindows) { v, windows ->
        WorkbenchRail.bottomViews(v, windows.mapTo(HashSet()) { "${it.pluginId}/${it.value.id}" })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Heftet [id] an die Leiste an oder löst sie; `false` = Höchstzahl erreicht. */
    fun togglePin(id: String): Boolean = pins.toggle(id)
}

/** ID eines eingebauten Panels im Layout (`files`, `search`, `agent`, `git` …). */
internal val DrawerSection.railId: String get() = name.lowercase()

/** Schlüssel einer Plugin-Ansicht in der Seitenleiste (für die Auswahl). */
internal val Contribution<PluginSidebarView>.sidebarKey: String get() = "$pluginId/${value.id}"

/** Inhalt einer Plugin-Ansicht in der Seitenleiste. */
@Composable
internal fun PluginSidebarContent(
    contribution: Contribution<PluginSidebarView>,
    rootPath: String,
    onClose: () -> Unit,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = remember(contribution.sidebarKey, rootPath) {
        object : PluginSidebarScope {
            override val pluginId: String = contribution.pluginId
            override val projectRoot: String = rootPath
            override fun close() = onClose()
            override fun openScreen(screenId: String) {
                onClose()
                onNavigate(PluginRoutes.screen(contribution.pluginId, screenId))
            }
        }
    }
    contribution.value.Content(scope, modifier)
}

/** UI3-Rail-Kachel (40 dp, Radius 8): aktiv = Markenfarbe 14 % + 3-dp-Indikator links; Beschriftung als Tooltip/TalkBack. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun RailButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.End),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        Box(Modifier.size(width = 56.dp, height = 44.dp), contentAlignment = Alignment.Center) {
            if (selected) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .size(width = 3.dp, height = 20.dp)
                        .background(com.codeforge.ui3.CfColors.brand, RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)),
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (selected) com.codeforge.ui3.CfColors.brand.copy(alpha = 0.14f) else Color.Transparent,
                        RoundedCornerShape(com.codeforge.ui3.CfRadius.Control),
                    )
                    .clickable(onClick = onClick, role = androidx.compose.ui.semantics.Role.Tab),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = label,
                    tint = if (selected) com.codeforge.ui3.CfColors.brand else com.codeforge.ui3.CfColors.textSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
