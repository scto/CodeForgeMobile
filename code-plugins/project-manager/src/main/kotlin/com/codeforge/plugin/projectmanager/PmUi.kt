/**
 * Plugin: Project Manager – Seitenleiste und Bildschirm mit Favoriten, zuletzt geöffneten und gefundenen Projekten.
 */
package com.codeforge.plugin.projectmanager

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

/** Seitenleiste „Projekte“. */
class PmSidebar(private val state: PmState) : PluginSidebarView {
    override val id = "projects"
    override val title = "Projekte"
    override val icon: ImageVector = Icons.Filled.FolderSpecial

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        LaunchedEffect(scope.projectRoot) { state.load(scope.projectRoot) }
        ProjectList(state, modifier)
    }
}

/** Bildschirm „Projekte“ (auch über die Befehlspalette). */
class PmScreen(private val state: PmState) : PluginScreen {
    override val id = ID
    override val title = "Projekte"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        LaunchedEffect(Unit) { state.load() }
        ProjectList(state, modifier.fillMaxSize())
    }

    companion object {
        const val ID = "projects"
    }
}

@Composable
private fun ProjectList(state: PmState, modifier: Modifier = Modifier) {
    val ui by state.ui.collectAsState()
    val favorites = remember(ui.saved, ui.query) { Projects.filter(ui.saved.filter { it.favorite }, ui.query) }
    val recent = remember(ui.saved, ui.query) { Projects.filter(ui.saved.filter { !it.favorite }, ui.query) }
    val found = remember(ui.found, ui.query) { Projects.filter(ui.found, ui.query) }
    Column(modifier) {
        CfPanelHeader(title = "Projekte") {
            CfIconButton(Icons.Filled.Refresh, "Aktualisieren", { state.load() })
        }
        CfSearchField(
            query = ui.query,
            onQuery = state::query,
            placeholder = "Projekte filtern",
            leadingIcon = Icons.Filled.Search,
            modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
        )
        if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        ui.message?.let { msg ->
            CfListRow(title = msg, problem = true, onClick = state::dismissMessage) {
                Icon(Icons.Filled.Close, contentDescription = "Schließen")
            }
        }
        if (favorites.isEmpty() && recent.isEmpty() && found.isEmpty() && !ui.loading) {
            CfEmptyState(
                title = "Keine Projekte",
                message = "Projekte erscheinen hier, sobald sie geöffnet werden; Suchordner unter Plugin-Einstellungen.",
                icon = Icons.Filled.Folder,
            )
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            section("Favoriten", favorites, ui.current, state, removable = false)
            section("Zuletzt geöffnet", recent, ui.current, state, removable = true)
            section("Gefunden", found, ui.current, state, removable = false)
        }
    }
}

private fun LazyListScope.section(
    title: String,
    projects: List<Project>,
    current: String?,
    state: PmState,
    removable: Boolean,
) {
    if (projects.isEmpty()) return
    item(key = "h-$title") { CfSectionHeader(title, count = projects.size) }
    items(projects, key = { "$title-${it.path}" }) { p ->
        val isCurrent = p.path == current
        CfListRow(
            title = if (isCurrent) "${p.name}  ·  geöffnet" else p.name,
            subtitle = listOfNotNull(p.type, p.path).joinToString(" · "),
            leading = { Icon(Icons.Filled.Folder, contentDescription = null, tint = if (isCurrent) CfColors.brand else CfColors.textSecondary) },
            onClick = if (isCurrent) null else ({ state.open(p) }),
        ) {
            CfIconButton(
                if (p.favorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                if (p.favorite) "Von Favoriten lösen" else "Als Favorit anheften",
                { state.toggleFavorite(p) },
            )
            if (removable) CfIconButton(Icons.Filled.Close, "Aus der Liste entfernen", { state.remove(p) })
        }
    }
}
