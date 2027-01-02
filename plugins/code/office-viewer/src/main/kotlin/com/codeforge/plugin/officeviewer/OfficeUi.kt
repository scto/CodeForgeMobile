/**
 * Plugin: Office-Viewer – DOCX als Text mit Überschriften, XLSX als Raster mit Blatt-Auswahl, PPTX als Folienkarten.
 */
package com.codeforge.plugin.officeviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.libs.plugin_ui_api.PanelHost
import com.codeforge.libs.plugin_ui_api.PluginPreview
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.libs.plugin_ui_api.PreviewFile
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSpace
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Gelesener Inhalt. */
sealed interface OfficeContent {
    data class Doc(val blocks: List<DocBlock>) : OfficeContent
    data class Sheets(val sheets: List<Sheet>) : OfficeContent
    data class Slides(val slides: List<Slide>) : OfficeContent
    data class Failed(val message: String) : OfficeContent
}

private fun load(path: String): OfficeContent = runCatching {
    val f = File(path)
    when (f.extension.lowercase()) {
        "docx" -> OfficeContent.Doc(Office.docx(f))
        "xlsx" -> OfficeContent.Sheets(Office.xlsx(f))
        "pptx" -> OfficeContent.Slides(Office.pptx(f))
        else -> OfficeContent.Failed("Nicht unterstützt (DOCX, XLSX, PPTX)")
    }
}.getOrElse { OfficeContent.Failed(it.message ?: it.javaClass.simpleName) }

@Composable
fun OfficeView(path: String, modifier: Modifier = Modifier) {
    val content by produceState<OfficeContent?>(null, path) { value = withContext(Dispatchers.IO) { load(path) } }
    Column(modifier) {
        CfPanelHeader(title = File(path).name) { PreviewThemeButton() }
        PreviewThemed(Modifier.fillMaxSize()) {
            Column {
                when (val c = content) {
                    null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    is OfficeContent.Failed -> CfEmptyState("Datei nicht lesbar", message = c.message, icon = Icons.Filled.Description)
                    is OfficeContent.Doc -> DocView(c.blocks)
                    is OfficeContent.Sheets -> SheetsView(c.sheets)
                    is OfficeContent.Slides -> SlidesView(c.slides)
                }
            }
        }
    }
}

@Composable
private fun DocView(blocks: List<DocBlock>) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(CfSpace.L)) {
        items(blocks) { b ->
            when (b.kind) {
                DocBlock.Kind.HEADING -> Text(
                    b.text,
                    style = if (b.level <= 1) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = CfSpace.M, bottom = CfSpace.Xs),
                )
                DocBlock.Kind.LIST -> Text("•  ${b.text}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = CfSpace.M))
                DocBlock.Kind.TABLE_ROW -> Text(b.text, fontSize = 12.sp, color = CfColors.textSecondary)
                DocBlock.Kind.PARAGRAPH -> Text(b.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}

@Composable
private fun SheetsView(sheets: List<Sheet>) {
    var index by remember(sheets) { mutableIntStateOf(0) }
    if (sheets.isEmpty()) {
        CfEmptyState("Keine Tabellenblätter")
        return
    }
    val sheet = sheets[index.coerceIn(0, sheets.lastIndex)]
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(CfSpace.S), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        sheets.forEachIndexed { i, s -> CfChip(s.name, selected = i == index, onClick = { index = i }) }
    }
    if (sheet.truncated) {
        Text("Gekürzt auf ${Office.MAX_ROWS} Zeilen × ${Office.MAX_COLS} Spalten", fontSize = 11.sp, color = CfColors.textSecondary, modifier = Modifier.padding(horizontal = CfSpace.L))
    }
    val width = sheet.rows.maxOfOrNull { it.size } ?: 0
    val h = rememberScrollState()
    Column(Modifier.horizontalScroll(h)) {
        Row { HeaderCell("") ; (0 until width).forEach { HeaderCell(Office.columnName(it)) } }
        LazyColumn {
            itemsIndexed(sheet.rows) { r, row ->
                Row {
                    HeaderCell("${r + 1}")
                    (0 until width).forEach { Cell(row.getOrElse(it) { "" }) }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String) {
    Text(
        text,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = CfColors.textSecondary,
        maxLines = 1,
        modifier = Modifier.width(if (text.length > 3 || text.isEmpty()) NARROW.dp else CELL.dp).background(CfColors.elevated)
            .border(0.5.dp, CfColors.border).padding(4.dp),
    )
}

@Composable
private fun Cell(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(CELL.dp).border(0.5.dp, CfColors.border).padding(4.dp),
    )
}

@Composable
private fun SlidesView(slides: List<Slide>) {
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
        items(slides, key = { it.number }) { s ->
            CfCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(CfSpace.L)) {
                    Text("Folie ${s.number}", style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
                    s.paragraphs.forEachIndexed { i, p ->
                        Text(p, style = if (i == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

private const val CELL = 112
private const val NARROW = 44

class OfficePreview : PluginPreview {
    override val id = "office"
    override val title = "Office-Viewer"
    override val filePatterns = listOf("*.{docx,xlsx,pptx}")

    @Composable
    override fun Content(file: PreviewFile, host: PanelHost, modifier: Modifier) = OfficeView(file.path, modifier)
}

class OfficeScreen(private val current: () -> String?) : PluginScreen {
    override val id = ID
    override val title = "Office"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val path = current()
        if (path == null) CfEmptyState("Keine Office-Datei gewählt", modifier) else OfficeView(path, modifier.fillMaxSize())
    }

    companion object {
        const val ID = "office"
    }
}
