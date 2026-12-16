/**
 * Plugin: Lint-Berichte – Seitenleiste mit den Funden aus Android Lint, Detekt, ktlint und SARIF.
 */
package com.codeforge.plugin.lintreports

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
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.launch
import java.io.File

/** Seitenleiste „Berichte“. */
class ReportSidebar(private val state: ReportState, private val ide: IdeApi) : PluginSidebarView {
    override val id = "reports"
    override val title = "Berichte"
    override val icon: ImageVector = Icons.Filled.FactCheck

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        LaunchedEffect(scope.projectRoot) { state.reload(scope.projectRoot) }
        val ui by state.ui.collectAsState()
        val coroutines = rememberCoroutineScope()
        val tools = remember(ui.findings) { ui.findings.map { it.tool }.distinct().sorted() }
        val shown = remember(ui.findings, ui.tool) { ui.findings.filter { ui.tool == null || it.tool == ui.tool } }
        val byFile = remember(shown) { shown.groupBy { it.path } }
        Column(modifier.fillMaxSize()) {
            CfPanelHeader(title = "Berichte") {
                CfIconButton(Icons.Filled.Refresh, "Neu laden", { state.reload(scope.projectRoot) })
            }
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (tools.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.L, vertical = CfSpace.S),
                    horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
                ) {
                    CfChip("Alle ${ui.findings.size}", ui.tool == null, { state.filter(null) })
                    tools.forEach { t -> CfChip("$t ${ui.findings.count { it.tool == t }}", ui.tool == t, { state.filter(t) }) }
                }
            }
            if (shown.isEmpty() && !ui.loading) {
                CfEmptyState(
                    title = if (ui.reports == 0) "Keine Berichte gefunden" else "Keine Funde",
                    message = if (ui.reports == 0) "lint, detekt oder ktlintCheck ausführen; gelesen wird build/reports aller Module." else null,
                    icon = Icons.Filled.FactCheck,
                )
                return@Column
            }
            val root = ui.root
            LazyColumn(Modifier.fillMaxSize()) {
                byFile.forEach { (path, list) ->
                    item(key = "h-$path") { CfSectionHeader(relative(path, root), count = list.size) }
                    items(list, key = { "${it.tool}-${it.path}-${it.line}-${it.column}-${it.rule}-${it.message.hashCode()}" }) { f ->
                        CfListRow(
                            title = f.message,
                            subtitle = "Zeile ${f.line} · ${f.tool} · ${f.rule}",
                            leading = { Icon(icon(f.severity), contentDescription = f.severity.name, tint = tint(f.severity)) },
                            onClick = { coroutines.launch { ide.editor.open(f.path, (f.line - 1).coerceAtLeast(0), (f.column - 1).coerceAtLeast(0)) } },
                        )
                    }
                }
            }
        }
    }

    private fun relative(path: String, root: String?): String =
        if (root != null && path.startsWith(root)) path.removePrefix(root).trimStart('/') else File(path).name

    private fun icon(s: Severity) = when (s) {
        Severity.ERROR -> Icons.Filled.Error
        Severity.WARNING -> Icons.Filled.Warning
        Severity.INFO -> Icons.Filled.Info
    }

    @Composable
    private fun tint(s: Severity) = when (s) {
        Severity.ERROR -> CfColors.error
        Severity.WARNING -> CfColors.rating
        Severity.INFO -> CfColors.brand
    }
}
