/**
 * Plugin: Hex-Editor – Oberflächen (Compose, UI3-Bausteine, App-Theme).
 *
 * Die Komposition rechnet nichts Teures: Zeilen holt die [LazyColumn] einzeln über [HexSession.bytes], Datei-IO und
 * Suche laufen in der Sitzung. Ausnahmen in der Komposition würden die App beenden – daher keine `!!` und kein IO hier.
 */
package com.codeforge.plugin.hex

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.libs.plugin_ui_api.PreviewFile
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSearchField
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSegmentedControl
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val MONO = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
private val CELL_WIDTH = 24.dp
private val ASCII_WIDTH = 10.dp
private const val SELECTED_ALPHA = 0.28f
private const val HIT_ALPHA = 0.14f
private const val INSPECT_BYTES = 8

// ------------------------------------------------------------------ Bildschirm

/** Vollbild-Editor; wird über die Befehle `open`/`openActive` mit einer Datei gefüllt. */
class HexEditorScreen(private val session: HexSession) : PluginScreen {
    override val id = ID
    override val title = "Hex-Editor"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val st by session.state.collectAsState()
        Column(modifier.fillMaxSize().background(CfColors.canvas)) {
            Header(st, session)
            when {
                st.path == null -> CfEmptyState(
                    title = "Keine Datei geöffnet",
                    message = "Im Dateibaum lange auf eine Datei tippen und „Im Hex-Editor öffnen“ wählen.",
                    modifier = Modifier.fillMaxSize(),
                )
                st.loading -> CfEmptyState(title = "Lädt …", modifier = Modifier.fillMaxSize())
                st.error != null -> CfEmptyState(title = "Datei nicht lesbar", message = st.error, modifier = Modifier.fillMaxSize())
                else -> Editor(st, session)
            }
        }
    }

    companion object {
        const val ID = "hex"
    }
}

@Composable
private fun Header(st: HexUiState, session: HexSession) {
    val title = if (st.path == null) "Hex-Editor" else (if (st.dirty) "● " else "") + st.fileName
    CfPanelHeader(title = title) {
        CfIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Rückgängig", { session.undo() }, enabled = st.canUndo)
        CfIconButton(Icons.AutoMirrored.Filled.ArrowForward, "Wiederholen", { session.redo() }, enabled = st.canRedo)
        CfIconButton(Icons.Filled.Done, "Speichern", { session.save() }, enabled = st.dirty)
    }
}

@Composable
private fun Editor(st: HexUiState, session: HexSession) {
    val listState = rememberLazyListState()
    // Auswahl sichtbar halten (Suche, Sprung zu Offset, Bearbeiten).
    LaunchedEffect(st.cursor, st.bytesPerRow) {
        val row = st.cursor / st.bytesPerRow
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.none { it.index == row }) listState.scrollToItem((row - 2).coerceAtLeast(0))
    }
    var extend by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        SearchBar(st, session)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
        ) {
            Text(
                "${st.size} Bytes · Auswahl ${HexFormat.offset(st.selectionStart.toLong(), st.uppercase)}" +
                    if (st.selectionLength > 1) " (+${st.selectionLength})" else "",
                style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            CfChip("Auswahl erweitern", extend, { extend = !extend })
        }
        st.message?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, modifier = Modifier.padding(horizontal = CfSpace.L))
        }
        HorizontalDivider(color = CfColors.border)
        val hScroll = rememberScrollState()
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth()) {
            items(count = st.rows, key = { it }) { row ->
                HexRow(row, st, session, hScroll, onTap = { session.select(it, extend) })
            }
        }
        HorizontalDivider(color = CfColors.border)
        BottomTools(st, session)
    }
}

@Composable
private fun HexRow(row: Int, st: HexUiState, session: HexSession, hScroll: androidx.compose.foundation.ScrollState, onTap: (Int) -> Unit) {
    val start = row * st.bytesPerRow
    // Neu lesen, sobald sich der Inhalt ändert (version).
    val bytes = remember(row, st.version, st.bytesPerRow) { session.bytes(start, st.bytesPerRow) }
    Row(Modifier.horizontalScroll(hScroll).padding(horizontal = CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
        Text(
            HexFormat.offset(start.toLong(), st.uppercase),
            style = MONO, color = CfColors.textSecondary,
            modifier = Modifier.padding(end = CfSpace.S),
        )
        for (i in 0 until st.bytesPerRow) {
            val offset = start + i
            val inFile = i < bytes.size
            Box(
                Modifier.width(CELL_WIDTH).heightIn(min = 32.dp)
                    .background(cellColor(offset, st), RoundedCornerShape(CfRadius.Chip))
                    .clickable(enabled = inFile) { onTap(offset) },
                contentAlignment = Alignment.Center,
            ) {
                if (inFile) Text(HexFormat.byte(bytes[i].toInt(), st.uppercase), style = MONO, color = CfColors.text)
            }
        }
        Spacer(Modifier.width(CfSpace.S))
        for (i in bytes.indices) {
            val offset = start + i
            Box(
                Modifier.width(ASCII_WIDTH).heightIn(min = 32.dp)
                    .background(cellColor(offset, st))
                    .clickable { onTap(offset) },
                contentAlignment = Alignment.Center,
            ) {
                Text(HexFormat.ascii(bytes[i].toInt() and 0xFF).toString(), style = MONO, color = CfColors.textSecondary)
            }
        }
    }
}

@Composable
private fun cellColor(offset: Int, st: HexUiState): Color = when {
    offset in st.selectionStart..st.selectionEnd && st.size > 0 -> CfColors.brand.copy(alpha = SELECTED_ALPHA)
    st.hitLength > 0 && st.hits.any { offset >= it && offset < it + st.hitLength } -> CfColors.rating.copy(alpha = HIT_ALPHA)
    else -> Color.Transparent
}

@Composable
private fun SearchBar(st: HexUiState, session: HexSession) {
    var query by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(SearchMode.TEXT) }
    var ignoreCase by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth().background(CfColors.panel).padding(horizontal = CfSpace.L, vertical = CfSpace.Xs)) {
        CfSearchField(
            query = query,
            onQuery = { query = it; session.search(it, mode, ignoreCase) },
            placeholder = if (mode == SearchMode.TEXT) "Text suchen" else "Hex suchen (4F ?? 0A)",
            leadingIcon = Icons.Filled.Search,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            CfSegmentedControl(listOf("Text", "Hex"), mode.ordinal, { mode = SearchMode.entries[it]; session.search(query, mode, ignoreCase) })
            if (mode == SearchMode.TEXT) CfChip("Aa ignorieren", ignoreCase, { ignoreCase = !ignoreCase; session.search(query, mode, ignoreCase) })
            Spacer(Modifier.weight(1f))
            CfIconButton(Icons.Filled.KeyboardArrowUp, "Vorheriger Treffer", { session.previousHit() }, enabled = st.hits.isNotEmpty())
            CfIconButton(Icons.Filled.KeyboardArrowDown, "Nächster Treffer", { session.nextHit() }, enabled = st.hits.isNotEmpty())
        }
    }
}

@Composable
private fun BottomTools(st: HexUiState, session: HexSession) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxWidth().background(CfColors.panel).padding(CfSpace.S)) {
        CfSegmentedControl(listOf("Inspektor", "Bearbeiten", "Gehe zu"), tab, { tab = it }, fillWidth = true)
        Box(Modifier.fillMaxWidth().heightIn(max = 260.dp).padding(top = CfSpace.S)) {
            when (tab) {
                0 -> Inspector(st, session)
                1 -> EditTools(st, session)
                else -> GoTo(session)
            }
        }
    }
}

@Composable
private fun Inspector(st: HexUiState, session: HexSession) {
    val rows = remember(st.selectionStart, st.version, st.littleEndian) {
        DataInspector.inspect(session.bytes(st.selectionStart, INSPECT_BYTES), st.littleEndian)
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ab ${HexFormat.offset(st.selectionStart.toLong(), st.uppercase)}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            CfChip(if (st.littleEndian) "Little Endian" else "Big Endian", true, { session.toggleEndian() })
        }
        LazyColumn {
            items(count = rows.size) { i ->
                val r = rows[i]
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(r.label, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, modifier = Modifier.widthIn(min = 96.dp))
                    Text(r.value, style = MONO.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), color = CfColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun EditTools(st: HexUiState, session: HexSession) {
    var hex by remember(st.selectionStart, st.version) {
        mutableStateOf(HexFormat.bytes(session.bytes(st.selectionStart, st.selectionLength.coerceAtMost(INSPECT_BYTES * 2)), st.uppercase))
    }
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        OutlinedTextField(
            value = hex, onValueChange = { hex = it },
            label = { Text("Bytes (hex)") }, singleLine = true, textStyle = MONO,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            CfPrimaryButton("Ersetzen", { session.replace(hex) }, Modifier.weight(1f))
            CfSecondaryButton("Einfügen", { session.insert(hex) }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            CfSecondaryButton("Anhängen", { session.append(hex) }, Modifier.weight(1f))
            CfSecondaryButton("Auswahl löschen (${st.selectionLength})", { session.deleteSelection() }, Modifier.weight(1f), enabled = st.size > 0)
        }
    }
}

@Composable
private fun GoTo(session: HexSession) {
    var text by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        OutlinedTextField(
            value = text, onValueChange = { text = it },
            label = { Text("Offset (0x1F, 1Fh, 31, +16)") }, singleLine = true, textStyle = MONO,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier.fillMaxWidth(),
        )
        CfPrimaryButton("Springen", { if (!session.goTo(text)) session.say("Ungültiger Offset") }, Modifier.fillMaxWidth())
    }
}

// ------------------------------------------------------------------ Vorschau (Dateien im Editor)

/** Schreibgeschützte Hex-Ansicht der ersten Bytes jeder Datei im Editor, mit Sprung in den vollen Editor. */
class HexPreview(private val pluginId: String, private val ide: IdeApi) : PluginPreview {
    override val id = "hex"
    override val title = "Hex-Ansicht"
    override val filePatterns = listOf("*")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) {
        var bytes by remember(file.path) { mutableStateOf<ByteArray?>(null) }
        val coroutines = rememberCoroutineScope()
        LaunchedEffect(file.path) {
            bytes = withContext(Dispatchers.IO) {
                runCatching { readHead(File(file.path), PREVIEW_BYTES) }.getOrDefault(ByteArray(0))
            }
        }
        Column(modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Erste ${PREVIEW_BYTES / KIB} KiB · ${File(file.path).length()} Bytes",
                    style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, modifier = Modifier.weight(1f),
                )
                CfSecondaryButton("Im Hex-Editor öffnen", {
                    coroutines.launch { runCatching { ide.commands.execute("$pluginId.open", mapOf("path" to file.path)) } }
                })
            }
            val data = bytes ?: return@Column
            LazyColumn(Modifier.heightIn(max = 520.dp)) {
                items(count = (data.size + PREVIEW_ROW - 1) / PREVIEW_ROW) { row ->
                    val from = row * PREVIEW_ROW
                    val chunk = data.copyOfRange(from, minOf(data.size, from + PREVIEW_ROW))
                    Text(
                        HexFormat.offset(from.toLong()) + "  " + HexFormat.bytes(chunk).padEnd(PREVIEW_ROW * 3) +
                            " " + chunk.joinToString("") { HexFormat.ascii(it.toInt() and 0xFF).toString() },
                        style = MONO.copy(fontSize = 12.sp), maxLines = 1,
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }

    private companion object {
        const val PREVIEW_BYTES = 64 * 1024
        const val KIB = 1024
        const val PREVIEW_ROW = 8
    }
}

/** Liest höchstens [max] Bytes vom Dateianfang (ohne `readNBytes`, das erst ab Android 13 existiert). */
internal fun readHead(file: File, max: Int): ByteArray = file.inputStream().use { input ->
    val buf = ByteArray(minOf(max.toLong(), file.length()).toInt())
    var n = 0
    while (n < buf.size) {
        val r = input.read(buf, n, buf.size - n)
        if (r < 0) break
        n += r
    }
    if (n == buf.size) buf else buf.copyOf(n)
}
