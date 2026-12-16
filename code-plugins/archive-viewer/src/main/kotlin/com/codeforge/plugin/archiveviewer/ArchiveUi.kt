/**
 * Plugin: Archiv-Browser – Einträge mit Suche, Textvorschau und Entpacken (Bildschirm und Datei-Vorschau).
 */
package com.codeforge.plugin.archiveviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.libs.plugin_ui_api.PreviewFile
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Gemeinsame Ansicht für Bildschirm und Vorschau. */
@Composable
fun ArchiveView(path: String, modifier: Modifier = Modifier) {
    val file = remember(path) { File(path) }
    var entries by remember(path) { mutableStateOf<List<ArchiveEntry>?>(null) }
    var error by remember(path) { mutableStateOf<String?>(null) }
    var query by remember(path) { mutableStateOf("") }
    var opened by remember(path) { mutableStateOf<Pair<String, String>?>(null) }
    var message by remember(path) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(path) {
        withContext(Dispatchers.IO) { runCatching { Archives.list(file) } }
            .onSuccess { entries = it }
            .onFailure { error = it.message ?: it.javaClass.simpleName }
    }
    val target = File(file.parentFile, file.name.substringBefore('.') + "_entpackt")
    val extract = { names: Set<String> ->
        scope.launch {
            val n = withContext(Dispatchers.IO) { runCatching { Archives.extract(file, target, names) } }
            message = n.fold({ "$it Dateien nach ${target.name}/ entpackt" }, { "Fehler: ${it.message}" })
        }
        Unit
    }
    Column(modifier) {
        CfPanelHeader(title = file.name) {
            CfIconButton(Icons.Filled.Download, "Alles entpacken", { extract(emptySet()) }, enabled = entries != null)
        }
        val list = entries
        when {
            error != null -> CfEmptyState("Archiv nicht lesbar", message = error, icon = Icons.Filled.FolderZip)
            list == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            opened != null -> EntryText(opened!!, onBack = { opened = null }, onExtract = { extract(setOf(opened!!.first)) })
            else -> {
                val files = list.filterNot { it.directory }
                Text(
                    "${files.size} Dateien · ${Archives.size(files.sumOf { it.size.coerceAtLeast(0) })} entpackt" +
                        (message?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = CfColors.textSecondary,
                    modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
                )
                CfSearchField(query, { query = it }, "Einträge suchen", Icons.Filled.Search, Modifier.padding(horizontal = CfSpace.L))
                val hits = remember(list, query) { files.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) } }
                LazyColumn(Modifier.heightIn(max = MAX_LIST.dp)) {
                    items(hits, key = { it.name }) { e ->
                        CfListRow(
                            title = e.name.substringAfterLast('/'),
                            subtitle = listOf(e.name.substringBeforeLast('/', ""), Archives.size(e.size), date(e.time))
                                .filter { it.isNotEmpty() }
                                .joinToString(" · "),
                            onClick = {
                                scope.launch {
                                    val bytes = withContext(Dispatchers.IO) { runCatching { Archives.read(file, e.name) }.getOrNull() }
                                    opened = e.name to when {
                                        bytes == null -> "Nicht lesbar"
                                        Archives.looksLikeText(bytes) -> bytes.toString(Charsets.UTF_8)
                                        else -> "Binärdatei (${Archives.size(e.size)}) – zum Ansehen entpacken"
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryText(opened: Pair<String, String>, onBack: () -> Unit, onExtract: () -> Unit) {
    Column {
        Row(Modifier.padding(CfSpace.L), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            CfSecondaryButton("Zurück", onClick = onBack)
            CfSecondaryButton("Entpacken", onClick = onExtract)
        }
        Text(opened.first, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = CfSpace.L))
        Text(
            opened.second,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            softWrap = false,
            modifier = Modifier.fillMaxWidth().heightIn(max = MAX_LIST.dp).background(CfColors.canvas)
                .verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(CfSpace.M),
        )
    }
}

private fun date(t: Long): String = if (t <= 0) "" else SimpleDateFormat("dd.MM.yy HH:mm", Locale.GERMANY).format(Date(t))

private const val MAX_LIST = 640

/** Datei-Vorschau (Befehlspalette „Vorschau“). */
class ArchivePreview : PluginPreview {
    override val id = "archive"
    override val title = "Archiv-Browser"
    override val filePatterns = listOf("*.{zip,jar,apk,aar,aab,vsix,war,ear,xapk,apks,nupkg,whl,epub,tar,tgz,gz}")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) {
        ArchiveView(file.path, modifier)
    }
}

/** Bildschirm für Archive aus dem Dateibaum. */
class ArchiveScreen(private val current: () -> String?) : PluginScreen {
    override val id = ID
    override val title = "Archiv"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val path = current()
        if (path == null) {
            CfEmptyState("Kein Archiv gewählt", modifier)
        } else {
            ArchiveView(path, modifier.fillMaxSize())
        }
    }

    companion object {
        const val ID = "archive"
    }
}
