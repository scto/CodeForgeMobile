/**
 * Plugin: Decompiler – Bildschirm mit Engine-Wahl, Fortschritt und erzeugten Dateien.
 */
package com.codeforge.plugin.decompiler

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val AUTO = "auto"
private const val MAX_ROWS = 2000
private val SOURCE_EXT = setOf("java", "kt", "smali")

/** Bildschirm für die Datei aus Dateibaum/Editor. */
class DecompilerScreen(
    private val decompiler: Decompiler,
    private val current: () -> String?,
    private val open: suspend (String) -> Boolean,
) : PluginScreen {
    override val id = ID
    override val title = "Decompiler"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val path = current()
        if (path == null) CfEmptyState("Keine Datei gewählt", modifier) else DecompilerView(File(path), decompiler, open, modifier.fillMaxSize())
    }

    /** Bildschirm-ID. */
    companion object {
        const val ID = "decompiler"
    }
}

@Composable
private fun DecompilerView(input: File, decompiler: Decompiler, open: suspend (String) -> Boolean, modifier: Modifier = Modifier) {
    val kind = remember(input) { Decompiler.kindOf(input) }
    var engine by remember(input) { mutableStateOf(AUTO) }
    var running by remember(input) { mutableStateOf(false) }
    var status by remember(input) { mutableStateOf<String?>(null) }
    var percent by remember(input) { mutableStateOf<Int?>(null) }
    var result by remember(input) { mutableStateOf<DecompileResult?>(null) }
    var query by remember(input) { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(modifier) {
        CfPanelHeader(input.name)
        if (kind == null) {
            CfEmptyState("Keine .class/.jar/.dex/.apk/.aar-Datei")
            return@Column
        }
        Text(
            "Art: ${kind.name.lowercase()} · Ausgabe neben der Datei (…-quellen)",
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
            modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.L),
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        ) {
            CfChip("Automatisch (${decompiler.defaultFor(kind).title})", selected = engine == AUTO, onClick = { engine = AUTO })
            decompiler.engines.filter { it.supports(kind) }.forEach { e ->
                CfChip(e.title, selected = engine == e.id, onClick = { engine = e.id })
            }
        }
        Row(Modifier.padding(CfSpace.L)) {
            CfPrimaryButton("Dekompilieren", enabled = !running, onClick = {
                running = true
                result = null
                scope.launch {
                    val r = withContext(Dispatchers.Default) {
                        runCatching {
                            decompiler.decompile(input, Decompiler.outDirFor(input), engine.takeIf { it != AUTO }) { line, p ->
                                status = line
                                percent = p
                            }
                        }
                    }
                    r.onSuccess { result = it }.onFailure { status = "Fehler: ${it.message ?: it.javaClass.simpleName}" }
                    running = false
                }
            })
        }
        if (running) {
            percent?.let { LinearProgressIndicator(progress = { it / 100f }, modifier = Modifier.fillMaxWidth()) }
                ?: LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        status?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(horizontal = CfSpace.L))
        }
        result?.let { r -> ResultList(r, query, { query = it }, open) }
    }
}

@Composable
private fun ResultList(result: DecompileResult, query: String, onQuery: (String) -> Unit, open: suspend (String) -> Boolean) {
    val scope = rememberCoroutineScope()
    val shown = remember(result, query) {
        result.files.filter { query.isBlank() || it.contains(query, ignoreCase = true) }.take(MAX_ROWS)
    }
    CfSearchField(query, onQuery, placeholder = "Klasse suchen", leadingIcon = Icons.Filled.Search, modifier = Modifier.padding(CfSpace.L))
    Text(
        "${result.outDir.name}/ · ${result.files.size} Dateien",
        style = MaterialTheme.typography.labelMedium,
        color = CfColors.textSecondary,
        modifier = Modifier.padding(horizontal = CfSpace.L),
    )
    LazyColumn(Modifier.fillMaxSize()) {
        items(shown, key = { it }) { rel ->
            val ext = rel.substringAfterLast('.', "")
            CfListRow(
                title = rel.substringAfterLast('/'),
                subtitle = rel.substringBeforeLast('/', ""),
                leading = { CfIconTile(if (ext in SOURCE_EXT) Icons.Filled.Code else Icons.Filled.Description) },
                onClick = { scope.launch { open(File(result.outDir, rel).absolutePath) } },
            )
        }
    }
}
