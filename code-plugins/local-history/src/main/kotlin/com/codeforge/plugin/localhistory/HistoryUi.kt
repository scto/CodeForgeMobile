/**
 * Plugin: Lokale Historie – Seitenleiste (Stände der aktiven Datei) und Bildschirm (Diff, Wiederherstellen).
 * UI3-Bausteine aus :libs:ui3-kit; Arbeit läuft in [HistoryState].
 */
package com.codeforge.plugin.localhistory

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import java.io.File

/** Seitenleiste „Historie“: Stände der aktiven Datei, neueste zuerst. */
class HistorySidebar(private val state: HistoryState) : PluginSidebarView {
    override val id = "local-history"
    override val title = "Historie"
    override val icon: ImageVector = Icons.Filled.History

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        LaunchedEffect(scope.projectRoot) { state.refresh() }
        Column(modifier) {
            CfPanelHeader(title = "Lokale Historie") {
                CfIconButton(Icons.Filled.Refresh, "Aktualisieren", { state.refresh() })
                CfIconButton(Icons.Filled.DeleteSweep, "Historie der Datei löschen", { state.clearFile() }, enabled = ui.rows.isNotEmpty())
            }
            if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.relativePath?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = CfColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                    modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
                )
            }
            ui.message?.let { MessageText(it) }
            when {
                ui.path == null -> CfEmptyState("Keine Datei geöffnet", message = "Die Historie zeigt die Stände der aktiven Datei.", icon = Icons.Filled.History)
                ui.rows.isEmpty() && !ui.busy -> CfEmptyState(
                    "Noch keine Stände",
                    message = "Bei jedem Speichern wird ein Stand angelegt.",
                    icon = Icons.Filled.History,
                )
                else -> EntryList(ui.rows) { entry ->
                    state.select(entry)
                    scope.openScreen(HistoryScreen.ID)
                }
            }
        }
    }
}

@Composable
private fun EntryList(rows: List<HistoryRow>, onOpen: (HistoryEntry) -> Unit) {
    val now = System.currentTimeMillis()
    LazyColumn {
        items(rows, key = { it.entry.timestamp }) { row ->
            CfListRow(
                title = HistoryFormat.relative(row.entry.timestamp, now),
                subtitle = HistoryFormat.subtitle(row),
                onClick = { onOpen(row.entry) },
            )
        }
    }
}

/** Bildschirm: Diff „Stand → aktuelle Datei“ mit Wiederherstellen. */
class HistoryScreen(private val state: HistoryState) : PluginScreen {
    override val id = ID
    override val title = "Lokale Historie"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        val entry = ui.selected
        Column(modifier.fillMaxSize()) {
            if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (entry == null) {
                CfEmptyState("Kein Stand gewählt", message = "Einen Stand in der Seitenleiste „Historie“ antippen.", icon = Icons.Filled.History)
                return@Column
            }
            CfListRow(
                title = File(entry.relativePath).name + " · " + HistoryFormat.absolute(entry.timestamp),
                subtitle = ui.diff?.let { "Bis jetzt: +${it.added} −${it.removed} Zeilen" } ?: HistoryFormat.size(entry.size),
            )
            Row(Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfPrimaryButton("Wiederherstellen", onClick = { state.restore(entry) }, enabled = ui.diff?.unchanged == false)
                CfSecondaryButton("Zurück", onClick = { scope.close() })
            }
            ui.message?.let { MessageText(it) }
            ui.diff?.let { diff ->
                if (diff.unchanged) {
                    CfEmptyState("Keine Unterschiede", message = "Dieser Stand entspricht der aktuellen Datei.")
                } else {
                    DiffView(diff)
                }
            }
        }
    }

    companion object {
        const val ID = "history"
    }
}

@Composable
private fun DiffView(diff: DiffResult) {
    val added = CfColors.success
    val removed = CfColors.error
    val muted = CfColors.textSecondary
    val text = CfColors.text
    LazyColumn(Modifier.fillMaxSize().background(CfColors.canvas).horizontalScroll(rememberScrollState())) {
        items(diff.lines) { line -> DiffRow(line, added, removed, muted, text) }
    }
}

@Composable
private fun DiffRow(line: DiffLine, added: Color, removed: Color, muted: Color, text: Color) {
    if (line.kind == DiffKind.SKIPPED) {
        Text(
            "⋯ ${line.text} unveränderte Zeilen",
            fontSize = 11.sp,
            color = muted,
            modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs),
        )
        return
    }
    val (marker, color) = when (line.kind) {
        DiffKind.ADDED -> "+" to added
        DiffKind.REMOVED -> "−" to removed
        else -> " " to text
    }
    val number = if (line.kind == DiffKind.ADDED) line.newLine else line.oldLine
    val background = if (line.kind == DiffKind.SAME) Color.Transparent else color.copy(alpha = TINT)
    Row(Modifier.background(background).padding(horizontal = CfSpace.S)) {
        Text(number.toString(), fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = muted, modifier = Modifier.width(NUMBER_WIDTH.dp))
        Text("$marker ${line.text}", fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = color, softWrap = false)
    }
}

@Composable
private fun MessageText(message: String) {
    Text(message, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, modifier = Modifier.padding(horizontal = CfSpace.L))
}

private const val TINT = 0.14f
private const val NUMBER_WIDTH = 44
