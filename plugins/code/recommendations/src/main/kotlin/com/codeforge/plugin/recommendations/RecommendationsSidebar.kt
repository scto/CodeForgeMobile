// Plugin: Empfehlungen – Seitenleiste wie „Empfohlen“ in der VS-Code-Erweiterungsansicht
package com.codeforge.plugin.recommendations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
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
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

/** Seitenleiste „Empfohlen“. */
class RecommendationsSidebar(private val state: RecommendationsState) : PluginSidebarView {
    override val id = ID
    override val title = "Empfohlen"
    override val icon: ImageVector = Icons.Filled.Lightbulb

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val result by state.result.collectAsState()
        var showInstalled by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(scope.projectRoot) { if (result.root != scope.projectRoot) state.refresh(scope.projectRoot) }
        val groups = remember(result.items, showInstalled) {
            result.items.filter { showInstalled || !it.installed }.groupBy { it.origin }.toSortedMap()
        }
        Column(modifier) {
            CfPanelHeader(title = "Empfohlen (${result.items.count { !it.installed }})") {
                if (result.scanning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = CfColors.brand)
                CfIconButton(Icons.Filled.Refresh, "Neu durchsuchen", { state.refresh(scope.projectRoot) })
            }
            Row(Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfChip("Offen", selected = !showInstalled, onClick = { showInstalled = false })
                CfChip("Mit installierten", selected = showInstalled, onClick = { showInstalled = true })
            }
            result.message?.let {
                Text(it, color = CfColors.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(CfSpace.M))
            }
            if (!result.scanning && groups.isEmpty()) {
                CfEmptyState(
                    title = "Keine Empfehlungen",
                    message = "Alles Passende ist installiert. Eigene Empfehlungen: .codeforge/extensions.json",
                    icon = Icons.Filled.Lightbulb,
                )
                return@Column
            }
            LazyColumn(Modifier.fillMaxWidth()) {
                groups.forEach { (origin, list) ->
                    item(key = "h-${origin.name}") { CfSectionHeader(origin.title, count = list.size) }
                    items(list, key = { "${origin.name}-${it.id}" }) { rec -> RecommendationRow(rec, state) }
                }
            }
        }
    }

    /** ID der Ansicht (für `IdeNavTarget.SidebarView("<pluginId>/recommended")`). */
    companion object {
        const val ID = "recommended"
    }
}

@Composable
private fun RecommendationRow(rec: Recommendation, state: RecommendationsState) {
    var menu by remember { mutableStateOf(false) }
    CfListRow(
        title = rec.name,
        subtitle = rec.reasons.joinToString(" · "),
        leading = { CfIconTile(Icons.Filled.Extension) },
        trailing = {
            if (rec.installed) {
                CfBadge("Installiert", CfColors.success)
            } else {
                CfSecondaryButton("Holen", onClick = { state.install(rec.id) })
            }
            Box {
                CfIconButton(Icons.Filled.MoreVert, "Mehr", { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (rec.origin != Origin.WORKSPACE) {
                        DropdownMenuItem(
                            text = { Text("Für Workspace empfehlen") },
                            onClick = { menu = false; state.recommendForWorkspace(rec.id) },
                        )
                    }
                    DropdownMenuItem(text = { Text("Ausblenden") }, onClick = { menu = false; state.hide(rec.id) })
                    DropdownMenuItem(text = { Text("Im Store zeigen") }, onClick = { menu = false; state.install(rec.id) })
                }
            }
        },
    )
}
