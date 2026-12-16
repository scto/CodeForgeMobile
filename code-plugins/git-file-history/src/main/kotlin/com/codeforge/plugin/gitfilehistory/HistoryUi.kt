/**
 * Plugin: Dateiverlauf – Seitenleiste mit den Commits der aktiven Datei und ihren Änderungen.
 */
package com.codeforge.plugin.gitfilehistory

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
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
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSpace
import java.io.File

/** Seitenleiste „Dateiverlauf“. */
class HistorySidebar(private val state: HistoryState, private val ide: IdeApi) : PluginSidebarView {
    override val id = "file-history"
    override val title = "Dateiverlauf"
    override val icon: ImageVector = Icons.Filled.History

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        LaunchedEffect(Unit) { if (ui.file == null) state.load(ide.editor.snapshot().path) }
        val now = System.currentTimeMillis() / MILLIS
        Column(modifier.fillMaxSize()) {
            CfPanelHeader(title = ui.file?.let { File(it).name } ?: "Dateiverlauf") {
                CfIconButton(Icons.Filled.Refresh, "Aktive Datei laden", { state.load(ide.editor.snapshot().path) })
            }
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.message?.let { m ->
                if (ui.commits.isEmpty()) {
                    CfEmptyState(title = m, icon = Icons.Filled.History)
                } else {
                    Text(m, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, modifier = Modifier.padding(CfSpace.L))
                }
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(ui.commits, key = { it.hash }) { c ->
                    CfListRow(
                        title = c.subject,
                        subtitle = "${c.short} · ${c.author} · ${History.relative(c.time, now)}",
                        onClick = { state.toggle(c, working = false) },
                    ) {
                        CfIconButton(Icons.Filled.CompareArrows, "Mit aktuellem Stand vergleichen", { state.toggle(c, working = true) })
                        CfIconButton(Icons.Filled.Restore, "Diese Version wiederherstellen", { state.restore(c) })
                    }
                    if (ui.expanded == c.hash && ui.diff.isNotEmpty()) DiffView(ui.diff)
                }
            }
        }
    }

    private companion object {
        const val MILLIS = 1_000L
    }
}

@Composable
private fun DiffView(lines: List<DiffLine>) {
    val added = CfColors.success.copy(alpha = DIFF_ALPHA)
    val removed = CfColors.error.copy(alpha = DIFF_ALPHA)
    Column(
        Modifier.fillMaxWidth().background(CfColors.canvas).horizontalScroll(rememberScrollState()).padding(vertical = CfSpace.Xs),
    ) {
        lines.filter { it.kind != DiffLine.Kind.META }.forEach { l ->
            val bg = when (l.kind) {
                DiffLine.Kind.ADDED -> added
                DiffLine.Kind.REMOVED -> removed
                else -> Color.Transparent
            }
            Text(
                l.text.ifEmpty { " " },
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = if (l.kind == DiffLine.Kind.HUNK) CfColors.brand else CfColors.text,
                softWrap = false,
                modifier = Modifier.background(bg).padding(horizontal = CfSpace.M),
            )
        }
    }
}

private const val DIFF_ALPHA = 0.14f
