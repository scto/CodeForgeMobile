/**
 * Plugin: Lesezeichen – Seitenleiste (UI3-Bausteine): nach Datei gruppiert, Antippen springt, ✕ entfernt.
 */
package com.codeforge.plugin.bookmarks

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSectionHeader

class BookmarkSidebar(private val state: BookmarkState) : PluginSidebarView {
    override val id = "bookmarks"
    override val title = "Lesezeichen"
    override val icon: ImageVector = Icons.Filled.Bookmarks

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        LaunchedEffect(scope.projectRoot) { if (ui.root != scope.projectRoot) state.load(scope.projectRoot) }
        val groups = remember(ui.items) { ui.items.groupBy { it.relativePath } }
        Column(modifier) {
            CfPanelHeader(title = "Lesezeichen") {
                CfIconButton(Icons.Filled.BookmarkAdd, "Lesezeichen in der Cursorzeile", { state.toggleAtCaret() })
                CfIconButton(Icons.Filled.DeleteSweep, "Alle entfernen", { state.clear(all = true) }, enabled = ui.items.isNotEmpty())
            }
            if (ui.items.isEmpty()) {
                CfEmptyState(
                    "Keine Lesezeichen",
                    message = "„Lesezeichen setzen/entfernen“ in der Befehlspalette oder das Symbol oben markiert die Cursorzeile.",
                    icon = Icons.Filled.Bookmarks,
                )
                return@Column
            }
            LazyColumn {
                groups.forEach { (file, list) ->
                    item(key = "h:$file") { CfSectionHeader(file, count = list.size) }
                    items(list, key = { "${it.relativePath}:${it.line}" }) { b ->
                        CfListRow(
                            title = b.text.trim().ifEmpty { "(leere Zeile)" },
                            subtitle = "Zeile ${b.line + 1}",
                            onClick = { state.open(b) },
                        ) {
                            CfIconButton(Icons.Filled.Close, "Entfernen", { state.remove(b) })
                        }
                    }
                }
            }
        }
    }
}
