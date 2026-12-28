package {{packageName}}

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.codeforge.libs.plugin_api.IdeApi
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Oberfläche im UI3-Stil: Kopf mit Aktion, Suche, Zeilen mit Symbolkachel und Badge, Leerzustand.
 * Dateien liest [TodoScanner] auf [Dispatchers.IO]; die Komposition rechnet nur Filter.
 */
@Composable
fun TodoView(projectRoot: String, ide: IdeApi, modifier: Modifier = Modifier) {
    var query by remember { mutableStateOf("") }
    var todos by remember { mutableStateOf<List<Todo>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(projectRoot, reload) {
        todos = null
        todos = withContext(Dispatchers.IO) { TodoScanner.scan(File(projectRoot)) }
    }
    val shown = remember(todos, query) { TodoScanner.filter(todos.orEmpty(), query) }
    Column(modifier.fillMaxSize().background(CfColors.canvas)) {
        CfPanelHeader("TODOs") {
            CfIconButton(Icons.Filled.Refresh, "Neu laden", onClick = { reload++ })
        }
        CfSearchField(query, { query = it }, "TODOs filtern …", Icons.Filled.Search, Modifier.padding(CfSpace.M))
        when {
            todos == null -> LinearProgressIndicator(Modifier.padding(horizontal = CfSpace.M))
            shown.isEmpty() -> CfEmptyState(title = "Keine TODOs", message = "Im Projekt wurde nichts gefunden.")
            else -> LazyColumn {
                items(shown, key = { it.path + ":" + it.line }) { todo ->
                    CfListRow(
                        title = todo.text,
                        subtitle = File(todo.path).name + ":" + todo.line,
                        leading = { CfIconTile(Icons.Filled.CheckBoxOutlineBlank) },
                        onClick = { scope.launch { ide.editor.open(todo.path, line = todo.line - 1) } },
                    ) {
                        if (todo.fixme) CfBadge("FIXME", CfColors.error)
                    }
                }
            }
        }
    }
}
