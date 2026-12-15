/**
 * Plugin: Todo Tree – Seitenleiste (Compose, UI3-Bausteine aus :libs:ui3-kit über :libs:plugin-ui-api).
 */
package com.codeforge.plugin.todotree

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace
import java.io.File

/** Symbol „TODOs“ in der Seitenleiste. */
class TodoSidebar(private val state: TodoState) : PluginSidebarView {
    override val id = "todos"
    override val title = "TODOs"
    override val icon: ImageVector = Icons.Filled.Checklist

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val result by state.result.collectAsState()
        var query by rememberSaveable { mutableStateOf("") }
        var tag by rememberSaveable { mutableStateOf<String?>(null) }
        LaunchedEffect(scope.projectRoot) { if (result.root != scope.projectRoot) state.scan(scope.projectRoot) }
        val groups = remember(result.items, query, tag) { TodoGrouping.group(result.items, scope.projectRoot, tag, query) }
        val counts = remember(result.items) { result.items.groupingBy { it.tag }.eachCount() }

        Column(modifier) {
            CfPanelHeader(title = "TODOs (${result.items.size})") {
                if (result.scanning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = CfColors.brand)
                CfIconButton(Icons.Filled.Refresh, "Neu einlesen", { state.scan(scope.projectRoot) })
            }
            CfSearchField(query = query, onQuery = { query = it }, placeholder = "Text oder Datei", leadingIcon = Icons.Filled.Search,
                modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs))
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.M, vertical = CfSpace.Xs),
                horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
            ) {
                CfChip("Alle", selected = tag == null, onClick = { tag = null })
                result.tags.filter { (counts[it] ?: 0) > 0 }.forEach { t ->
                    CfChip("$t ${counts[t]}", selected = tag == t, onClick = { tag = if (tag == t) null else t })
                }
            }
            if (!result.scanning && groups.isEmpty()) {
                CfEmptyState(title = if (result.items.isEmpty()) "Keine TODOs im Projekt" else "Keine Treffer", icon = Icons.Filled.Checklist)
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = CfSpace.L)) {
                groups.forEach { (file, list) ->
                    item(key = "h:$file") { CfSectionHeader(file, count = list.size) }
                    items(list, key = { "${it.path}:${it.line}" }) { todo ->
                        CfListRow(
                            title = todo.text.ifBlank { todo.tag },
                            subtitle = "Zeile ${todo.line + 1}",
                            leading = { TagLabel(todo.tag) },
                            onClick = { state.open(todo) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TagLabel(tag: String) {
    Text(tag, color = colorOf(tag), fontWeight = FontWeight.SemiBold)
}

// Feste Farben je Markierung wie in Todo Tree (Fehler rot, Warnung gelb, Notiz blau).
@Composable
private fun colorOf(tag: String): Color = when (tag) {
    "FIXME", "BUG" -> CfColors.error
    "HACK", "XXX" -> CfColors.rating
    "NOTE" -> CfColors.blueprint
    else -> CfColors.brand
}

/** Gruppierung und Filter (rein, testbar). */
object TodoGrouping {
    /** Treffer nach relativem Dateipfad, gefiltert nach [tag] und [query]; Dateien alphabetisch, Zeilen aufsteigend. */
    fun group(items: List<TodoItem>, root: String?, tag: String?, query: String): List<Pair<String, List<TodoItem>>> {
        val q = query.trim().lowercase()
        return items.asSequence()
            .filter { tag == null || it.tag == tag }
            .map { relative(it.path, root) to it }
            .filter { (rel, item) -> q.isEmpty() || item.text.lowercase().contains(q) || rel.lowercase().contains(q) }
            .groupBy({ it.first }, { it.second })
            .toSortedMap()
            .map { (rel, list) -> rel to list.sortedBy { it.line } }
    }

    private fun relative(path: String, root: String?): String =
        root?.let { runCatching { File(path).relativeTo(File(it)).path }.getOrNull() } ?: File(path).name
}
