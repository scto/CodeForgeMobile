/**
 * Plugin: Composable Map – Seitenleiste (Compose, UI3-Bausteine aus :libs:ui3-kit über :libs:plugin-ui-api).
 */
package com.codeforge.plugin.composablemap

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSpace

private val INDENT = 12.dp

/** Symbol „Composables“ in der Seitenleiste. */
class ComposableSidebar(
    private val state: ComposableMapState,
    private val settings: () -> MapSettings,
) : PluginSidebarView {
    override val id = "composables"
    override val title = "Composables"
    override val icon: ImageVector = Icons.Filled.AccountTree

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val result by state.result.collectAsState()
        var query by rememberSaveable { mutableStateOf("") }
        var module by rememberSaveable { mutableStateOf<String?>(null) }
        var expanded by remember { mutableStateOf(emptySet<String>()) }
        LaunchedEffect(scope.projectRoot) { if (result.root != scope.projectRoot) state.scan(scope.projectRoot) }
        val graph = result.graph
        val modules = remember(graph) { graph?.nodes?.map { it.module }?.distinct()?.sorted().orEmpty() }
        val filtered = remember(graph, module) {
            graph?.let {
                val s = settings()
                val options = LayoutOptions(
                    includePreviews = s.includePreviews,
                    includePrivate = s.includePrivate,
                    includeValueFunctions = s.includeValueFunctions,
                    module = module,
                )
                ComposableLayout.filter(it, options)
            }
        }
        val rows = remember(filtered, expanded, query) { filtered?.let { ComposableTree.rows(it, expanded, query) }.orEmpty() }

        Column(modifier) {
            CfPanelHeader(title = "Composables (${filtered?.nodes?.size ?: 0})") {
                if (result.scanning || result.exporting) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = CfColors.brand)
                }
                CfIconButton(Icons.Filled.Image, "Als SVG und PNG exportieren", { state.export(module) }, enabled = !result.exporting)
                CfIconButton(Icons.Filled.Refresh, "Neu einlesen", { state.scan(scope.projectRoot) })
            }
            CfSearchField(
                query = query,
                onQuery = { query = it },
                placeholder = "Name oder Datei",
                leadingIcon = Icons.Filled.Search,
                modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs),
            )
            if (modules.size > 1) {
                ModuleChips(modules, module) { module = it }
            }
            result.lastExport.takeIf { it.isNotEmpty() }?.let {
                Text(
                    "Gespeichert: ${it.joinToString()}",
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs),
                )
            }
            result.error?.let { Text(it, color = CfColors.error, modifier = Modifier.padding(horizontal = CfSpace.M)) }
            if (!result.scanning && rows.isEmpty()) {
                CfEmptyState(
                    title = if (filtered?.nodes.isNullOrEmpty()) "Keine Composables gefunden" else "Keine Treffer",
                    message = "Durchsucht werden alle .kt-Dateien des Projekts nach @Composable.",
                    icon = Icons.Filled.Widgets,
                )
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = CfSpace.L)) {
                items(rows, key = { it.key }) { row ->
                    TreeRowItem(
                        row = row,
                        onToggle = { expanded = if (row.key in expanded) expanded - row.key else expanded + row.key },
                        onOpen = { state.open(row.node) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ModuleChips(modules: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.M, vertical = CfSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        CfChip("Alle", selected = selected == null, onClick = { onSelect(null) })
        modules.forEach { m -> CfChip(m, selected = selected == m, onClick = { onSelect(if (selected == m) null else m) }) }
    }
}

@Composable
private fun TreeRowItem(row: TreeRow, onToggle: () -> Unit, onOpen: () -> Unit) {
    val node = row.node
    val subtitle = buildString {
        append(node.relativePath.substringAfterLast('/')).append(':').append(node.line)
        if (row.childCount > 0) append(" · ").append(row.childCount).append(" Aufrufe")
        if (node.preview) append(" · Preview")
    }
    CfListRow(
        title = node.name,
        subtitle = subtitle,
        modifier = Modifier.padding(start = INDENT * row.depth),
        leading = {
            if (row.childCount > 0) {
                CfIconButton(if (row.expanded) Icons.Filled.ExpandMore else Icons.Filled.ChevronRight, "Aufklappen", onToggle)
            } else {
                Box(Modifier.size(CfSpace.Xxl)) { Icon(Icons.Filled.Widgets, null, tint = CfColors.textSecondary) }
            }
        },
        onClick = onOpen,
    )
}
