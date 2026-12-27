/**
 * Plugin: GitHub Actions – Seitenleiste (Läufe) und Bildschirm (Jobs, Schritte, Log) mit UI3-Bausteinen.
 */
package com.codeforge.plugin.ghactions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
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
import androidx.compose.ui.text.font.FontWeight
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
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

/** Seitenleiste „Actions“: Läufe des Repositorys. */
class ActionsSidebar(private val state: ActionsState) : PluginSidebarView {
    override val id = "actions"
    override val title = "Actions"
    override val icon: ImageVector = Icons.Filled.PlayCircle

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        LaunchedEffect(scope.projectRoot) { state.refresh() }
        Column(modifier) {
            CfPanelHeader(title = ui.repo?.toString() ?: "GitHub Actions") {
                CfIconButton(Icons.Filled.Refresh, "Aktualisieren", { state.refresh() })
            }
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.error?.let { Notice(it, CfColors.error) }
            if (!ui.loading && ui.error == null && ui.runs.isEmpty()) CfEmptyState(title = "Keine Workflow-Läufe")
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = CfSpace.L)) {
                items(ui.runs, key = { it.id }) { run ->
                    CfListRow(
                        title = run.title.ifBlank { run.name },
                        subtitle = "${run.name} #${run.number} · ${run.branch} · ${run.event} · ${run.createdAt.take(DATE_CHARS).replace('T', ' ')}",
                        leading = { StatusDot(run.status, run.conclusion) },
                        problem = GitHubActions.failed(run.conclusion),
                        onClick = { state.select(run); scope.openScreen(ActionsScreen.ID) },
                    )
                }
            }
        }
    }
}

/** Ein Lauf: Jobs mit Schritten, Log des gewählten Jobs, Neustart und Abbruch. */
class ActionsScreen(private val state: ActionsState) : PluginScreen {
    override val id = ID
    override val title = "Workflow-Lauf"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        val run = ui.selected
        Column(modifier.fillMaxSize()) {
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.error?.let { Notice(it, CfColors.error) }
            ui.message?.let { Notice(it, CfColors.success) }
            if (run == null) {
                CfEmptyState(title = "Lauf in der Seitenleiste „Actions“ wählen")
                return@Column
            }
            CfPanelHeader(title = "${run.name} #${run.number}") {
                CfIconButton(Icons.Filled.Refresh, "Aktualisieren", { state.select(run) })
            }
            Text(
                "${GitHubActions.label(run.status, run.conclusion)} · ${run.branch} · ${run.title}",
                style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.L),
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(CfSpace.M),
                horizontalArrangement = Arrangement.spacedBy(CfSpace.S),
            ) {
                if (GitHubActions.active(run.status)) {
                    CfSecondaryButton("Abbrechen", onClick = { state.cancel() }, enabled = !ui.loading)
                } else {
                    CfPrimaryButton("Neu starten", onClick = { state.rerun(false) }, enabled = !ui.loading)
                    if (GitHubActions.failed(run.conclusion)) {
                        CfSecondaryButton("Fehlgeschlagene neu", onClick = { state.rerun(true) }, enabled = !ui.loading)
                    }
                }
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = CfSpace.L)) {
                ui.jobs.forEach { job ->
                    item(key = "j${job.id}") {
                        CfListRow(
                            title = job.name,
                            subtitle = GitHubActions.label(job.status, job.conclusion),
                            leading = { StatusDot(job.status, job.conclusion) },
                            problem = GitHubActions.failed(job.conclusion),
                            onClick = { state.showLog(job) },
                        ) { Text(if (ui.logJobId == job.id) "Log ▾" else "Log", color = CfColors.brand) }
                    }
                    items(job.steps, key = { "s${job.id}-${it.number}" }) { step ->
                        Text(
                            "    ${symbol(step.status, step.conclusion)}  ${step.name}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (GitHubActions.failed(step.conclusion)) CfColors.error else CfColors.textSecondary,
                            modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
                        )
                    }
                    if (ui.logJobId == job.id) {
                        item(key = "lh${job.id}") { CfSectionHeader("Log", count = ui.log.size) }
                        items(ui.log.size, key = { "l${job.id}-$it" }) { i ->
                            val line = ui.log[i]
                            Text(
                                line,
                                fontFamily = FontFamily.Monospace,
                                fontSize = LOG_SP.sp,
                                color = logColor(line),
                                modifier = Modifier.padding(horizontal = CfSpace.M),
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val ID = "run"
    }
}

@Composable
private fun StatusDot(status: String, conclusion: String?) {
    Text(symbol(status, conclusion), color = statusColor(status, conclusion), fontWeight = FontWeight.Bold)
}

@Composable
private fun Notice(text: String, color: Color) {
    Text(text, color = color, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(CfSpace.M))
}

private fun symbol(status: String, conclusion: String?): String = when {
    GitHubActions.active(status) -> "●"
    conclusion == "success" -> "✓"
    GitHubActions.failed(conclusion) -> "✕"
    conclusion == "skipped" -> "–"
    else -> "○"
}

@Composable
private fun statusColor(status: String, conclusion: String?): Color = when {
    GitHubActions.active(status) -> CfColors.rating
    conclusion == "success" -> CfColors.success
    GitHubActions.failed(conclusion) -> CfColors.error
    else -> CfColors.textSecondary
}

@Composable
private fun logColor(line: String): Color = when {
    line.startsWith("##[error]") || line.contains("FAILED") -> CfColors.error
    line.startsWith("##[warning]") -> CfColors.rating
    line.startsWith("##[group]") -> CfColors.brand
    else -> CfColors.text
}

private const val DATE_CHARS = 16
private const val LOG_SP = 11
