// Beispiel-Plugin: TODO-Liste als Panel im UI3-Stil (Plugin-API 6)
package com.example.todos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPanel
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Ein gefundenes TODO. */
data class Todo(val path: String, val line: Int, val text: String)

/** Panel „TODOs“: listet TODO/FIXME im Projekt. */
class TodoPanel : PluginPanel {
    override val id: String = "todos"
    override val title: String = "TODOs"

    @Composable
    override fun Content(host: PanelHost, modifier: Modifier) {
        var query by remember { mutableStateOf("") }
        var todos by remember { mutableStateOf<List<Todo>?>(null) }
        var reload by remember { mutableStateOf(0) }
        LaunchedEffect(host.projectRoot, reload) {
            todos = withContext(Dispatchers.IO) { host.projectRoot?.let(::scan).orEmpty() }
        }
        val shown = todos.orEmpty().filter { query.isBlank() || it.text.contains(query, ignoreCase = true) }
        Column(modifier.fillMaxSize().background(CfColors.canvas)) {
            CfPanelHeader("TODOs") {
                CfIconButton(Icons.Filled.Refresh, "Neu laden", onClick = { reload++ })
            }
            CfSearchField(query, { query = it }, "TODOs filtern …", Icons.Filled.Search, Modifier.padding(CfSpace.M))
            if (todos != null && shown.isEmpty()) {
                CfEmptyState(title = "Keine TODOs", message = "Im Projekt wurde nichts gefunden.")
            }
            LazyColumn {
                items(shown, key = { it.path + ":" + it.line }) { todo ->
                    CfListRow(
                        title = todo.text,
                        subtitle = File(todo.path).name + ":" + todo.line,
                        leading = { CfIconTile(Icons.Filled.CheckBoxOutlineBlank) },
                        onClick = { host.openFile(todo.path) },
                    ) {
                        if (todo.text.startsWith("FIXME")) CfBadge("FIXME", CfColors.error)
                    }
                }
            }
        }
    }

    private fun scan(root: String): List<Todo> = File(root).walkTopDown()
        .onEnter { it.name !in setOf("build", ".git", ".gradle") }
        .filter { it.isFile && it.extension in setOf("kt", "java", "xml", "kts") }
        .flatMap { f -> f.readLines().mapIndexedNotNull { i, l ->
            Regex("(TODO|FIXME).*").find(l)?.let { Todo(f.path, i + 1, it.value.trim()) }
        } }
        .take(MAX_RESULTS).toList()

    private companion object { const val MAX_RESULTS = 500 }
}
