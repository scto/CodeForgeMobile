/**
 * Plugin: GitLens – Seitenleiste mit Commit der Cursorzeile, Zeilenverlauf und Dateiverlauf.
 */
package com.codeforge.plugin.gitlens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs
import java.io.File

/** Seitenleiste „GitLens“. */
class GitLensSidebar(private val state: GitLensState) : PluginSidebarView {
    override val id = "gitlens"
    override val title = "GitLens"
    override val icon: ImageVector = Icons.Filled.History

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        val now = remember(ui.blame, ui.lineHistory, ui.fileHistory) { System.currentTimeMillis() / MILLIS }
        val tabs = remember(ui.lineHistory.size, ui.fileHistory.size) {
            listOf(
                CfTab("Zeile"),
                CfTab("Zeilenverlauf", ui.lineHistory.size.takeIf { it > 0 }),
                CfTab("Datei", ui.fileHistory.size.takeIf { it > 0 }),
            )
        }
        Column(modifier.fillMaxSize()) {
            CfPanelHeader(title = ui.file?.let { File(it).name } ?: "GitLens") {
                CfIconButton(Icons.Filled.Refresh, "Neu laden", { state.select(ui.tab) })
            }
            CfTabs(tabs, ui.tab.ordinal, { state.select(LensTab.entries[it]) })
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            when {
                ui.file == null -> CfEmptyState(title = "Keine Datei geöffnet", icon = Icons.Filled.History)
                ui.tab == LensTab.LINE -> LineDetails(ui, now)
                else -> History(ui, if (ui.tab == LensTab.LINE_HISTORY) ui.lineHistory else ui.fileHistory, now)
            }
        }
    }

    @Composable
    private fun LineDetails(ui: LensUi, now: Long) {
        val blame = ui.blame
        if (blame == null) {
            CfEmptyState(
                title = "Kein Commit für Zeile ${ui.line + 1}",
                message = "Cursor in eine versionierte Datei setzen.",
                icon = Icons.Filled.History,
            )
            return
        }
        LazyColumn(Modifier.fillMaxSize()) {
            item { CfSectionHeader("Zeile ${ui.line + 1}") }
            if (blame.uncommitted) {
                item { CfListRow(title = "Noch nicht committet", subtitle = "Geändert seit dem letzten Commit") }
                return@LazyColumn
            }
            item {
                CfListRow(
                    title = blame.summary,
                    subtitle = "${blame.author} · ${GitLens.relative(blame.time, now)}",
                    onClick = { state.toggle(blame.hash, "", working = false) },
                    leading = { CfBadge(blame.short, CfColors.brand) },
                ) {
                    CfIconButton(Icons.Filled.CompareArrows, "Mit aktuellem Stand vergleichen", {
                        state.toggle(blame.hash, "", working = true)
                    })
                }
            }
            if (ui.message.isNotBlank()) {
                item {
                    Text(
                        ui.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = CfColors.textSecondary,
                        modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
                    )
                }
            }
            diff(ui, blame.hash)
        }
    }

    @Composable
    private fun History(ui: LensUi, commits: List<Commit>, now: Long) {
        if (commits.isEmpty() && !ui.loading) {
            CfEmptyState(title = ui.notice ?: "Kein Verlauf geladen", icon = Icons.Filled.History)
            return
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (ui.tab == LensTab.LINE_HISTORY) item { CfSectionHeader("Zeile ${ui.line + 1}", count = commits.size) }
            commits.forEach { c ->
                item(key = c.hash) {
                    CfListRow(
                        title = c.subject,
                        subtitle = "${c.short} · ${c.author} · ${GitLens.relative(c.time, now)}",
                        onClick = { state.toggle(c.hash, c.path, working = false) },
                    ) {
                        CfIconButton(Icons.Filled.CompareArrows, "Mit aktuellem Stand vergleichen", {
                            state.toggle(c.hash, c.path, working = true)
                        })
                    }
                }
                diff(ui, c.hash)
            }
        }
    }

    private companion object {
        const val MILLIS = 1_000L
    }
}

// Aufgeklappter Diff unter dem Commit [hash].
private fun LazyListScope.diff(ui: LensUi, hash: String) {
    if (ui.expanded != hash || ui.diff.isEmpty()) return
    item(key = "diff-$hash") { DiffView(ui.diff) }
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
