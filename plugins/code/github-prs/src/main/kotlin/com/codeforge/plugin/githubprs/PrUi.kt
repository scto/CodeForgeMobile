// Plugin: GitHub Pull Requests und Issues – Seitenleiste, Detail- und Neu-Bildschirm.
package com.codeforge.plugin.githubprs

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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.extension.ide.IdeNavTarget
import com.codeforge.libs.plugin_api.IdeApi
import com.codeforge.libs.plugin_ui_api.PluginScreen
import com.codeforge.libs.plugin_ui_api.PluginSidebarScope
import com.codeforge.libs.plugin_ui_api.PluginSidebarView
import com.codeforge.libs.plugin_ui_api.PluginUiScope
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfField
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSegmentedControl
import com.codeforge.ui3.CfSpace
import com.codeforge.ui3.CfTab
import com.codeforge.ui3.CfTabs

/** Seitenleiste „GitHub“ mit Pull Requests und Issues. */
class PrSidebar(private val state: PrState, private val ide: IdeApi, private val pluginId: String) : PluginSidebarView {
    override val id = "github-prs"
    override val title = "Pull Requests"
    override val icon: ImageVector = Icons.Filled.CallMerge

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        LaunchedEffect(Unit) { if (ui.items.isEmpty() && ui.error == null) state.refresh() }
        val now = System.currentTimeMillis()
        Column(modifier.fillMaxSize()) {
            CfPanelHeader(title = ui.repo?.toString() ?: "GitHub") {
                if (!ui.pulls) CfIconButton(Icons.Filled.Add, "Neues Issue", { open(NewIssueScreen.ID) })
                CfIconButton(Icons.Filled.Refresh, "Neu laden", { state.refresh() })
            }
            Column(Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CfSegmentedControl(listOf("Pull Requests", "Issues"), if (ui.pulls) 0 else 1, { state.showPulls(it == 0) }, fillWidth = true)
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    CfChip("Offen", ui.open, { state.showOpen(true) })
                    CfChip("Geschlossen", !ui.open, { state.showOpen(false) })
                }
            }
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.error?.let { Notice(it, CfColors.error) }
            when {
                ui.items.isEmpty() && !ui.loading && ui.error == null ->
                    CfEmptyState(title = if (ui.pulls) "Keine Pull Requests" else "Keine Issues", icon = Icons.Filled.CallMerge)
                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(ui.items, key = { "${it.isPr}-${it.number}" }) { item ->
                        CfListRow(
                            title = "#${item.number} ${item.title}",
                            subtitle = "${item.author} · ${GitHub.ago(item.updatedAt, now)}" + if (item.comments > 0) " · ${item.comments} 💬" else "",
                            onClick = { state.select(item); open(DetailScreen.ID) },
                        ) {
                            if (item.draft) CfBadge("Entwurf", CfColors.textSecondary)
                        }
                    }
                }
            }
        }
    }

    private fun open(screen: String) = ide.navigation.navigate(IdeNavTarget.PluginScreen(pluginId, screen))
}

/** Detailansicht eines Pull Requests oder Issues. */
class DetailScreen(private val state: PrState) : PluginScreen {
    override val id = ID
    override val title = "Pull Request / Issue"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        val item = ui.selected
        val uri = LocalUriHandler.current
        var tab by rememberSaveable { mutableStateOf(0) }
        var reply by rememberSaveable { mutableStateOf("") }
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CfPanelHeader(title = item?.let { "#${it.number}" } ?: "GitHub") {
                if (item != null) CfIconButton(Icons.Filled.OpenInBrowser, "Im Browser öffnen", { uri.openUri(item.url) })
            }
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            ui.error?.let { Notice(it, CfColors.error) }
            ui.message?.let { Notice(it, CfColors.success) }
            if (item == null) {
                CfEmptyState(title = "Nichts ausgewählt")
                return@Column
            }
            Column(Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, color = CfColors.text)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    CfBadge(stateLabel(item.state), stateColor(item.state))
                    if (item.isPr && item.headRef != null) CfBadge("${item.headRef} → ${item.baseRef.orEmpty()}", CfColors.blueprint)
                    item.labels.forEach { CfBadge(it, CfColors.textSecondary) }
                }
                if (item.isPr && !ui.checks.empty) {
                    Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                        CfBadge("✓ ${ui.checks.success}", CfColors.success)
                        if (ui.checks.failed > 0) CfBadge("✗ ${ui.checks.failed}", CfColors.error)
                        if (ui.checks.pending > 0) CfBadge("… ${ui.checks.pending}", CfColors.rating)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                    if (item.isPr && item.state == "open") CfPrimaryButton("Branch auschecken", { state.checkout() })
                    if (item.state != "merged") CfSecondaryButton(if (item.state == "closed") "Wieder öffnen" else "Schließen", { state.toggleState() })
                }
            }
            val tabs = buildList {
                add(CfTab("Beschreibung"))
                add(CfTab("Kommentare", ui.comments.size))
                if (item.isPr) add(CfTab("Dateien", ui.files.size))
            }
            CfTabs(tabs, tab.coerceAtMost(tabs.lastIndex), { tab = it })
            when (tab.coerceAtMost(tabs.lastIndex)) {
                0 -> Body(item.body.ifBlank { "Keine Beschreibung." })
                1 -> Column(Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
                    ui.comments.forEach { c ->
                        CfCard {
                            Text("${c.author} · ${c.createdAt.take(DATE_LEN)}", style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
                            SelectionContainer { Text(c.body, style = MaterialTheme.typography.bodyMedium, color = CfColors.text) }
                        }
                    }
                    CfField(label = "Kommentar") {
                        OutlinedTextField(reply, { reply = it }, Modifier.fillMaxWidth().heightIn(min = 96.dp), shape = MaterialTheme.shapes.small)
                    }
                    CfPrimaryButton("Senden", enabled = reply.isNotBlank(), onClick = { state.comment(reply.trim()); reply = "" })
                }
                else -> Column(Modifier.padding(vertical = CfSpace.S)) { ui.files.forEach { FilePatch(it) } }
            }
        }
    }

    /** Konstanten. */
    companion object {
        /** Bildschirm-ID. */
        const val ID = "detail"
        private const val DATE_LEN = 10
    }
}

/** Neues Issue anlegen. */
class NewIssueScreen(private val state: PrState, private val onDone: () -> Unit) : PluginScreen {
    override val id = ID
    override val title = "Neues Issue"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        var title by rememberSaveable { mutableStateOf("") }
        var body by rememberSaveable { mutableStateOf("") }
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CfPanelHeader(title = "Neues Issue" + (ui.repo?.let { " · $it" } ?: ""))
            ui.error?.let { Notice(it, CfColors.error) }
            Column(Modifier.padding(CfSpace.L), verticalArrangement = Arrangement.spacedBy(CfSpace.M)) {
                CfField(label = "Titel") {
                    OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.small)
                }
                CfField(label = "Beschreibung (Markdown)") {
                    OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth().heightIn(min = 160.dp), shape = MaterialTheme.shapes.small)
                }
                CfPrimaryButton("Anlegen", enabled = title.isNotBlank() && !ui.loading, onClick = {
                    state.createIssue(title.trim(), body.trim()) { title = ""; body = ""; onDone() }
                })
            }
        }
    }

    /** Konstanten. */
    companion object {
        /** Bildschirm-ID. */
        const val ID = "new-issue"
    }
}

@Composable
private fun Body(text: String) {
    SelectionContainer {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = CfColors.text, modifier = Modifier.padding(CfSpace.L))
    }
}

@Composable
private fun FilePatch(f: PrFile) {
    CfListRow(title = f.name, subtitle = "${f.status} · +${f.additions} −${f.deletions}")
    val patch = f.patch ?: return
    val added = CfColors.success.copy(alpha = DIFF_ALPHA)
    val removed = CfColors.error.copy(alpha = DIFF_ALPHA)
    Column(Modifier.fillMaxWidth().background(CfColors.canvas).horizontalScroll(rememberScrollState()).padding(vertical = CfSpace.Xs)) {
        patch.lines().take(MAX_PATCH_LINES).forEach { l ->
            val bg = when {
                l.startsWith("+") -> added
                l.startsWith("-") -> removed
                else -> Color.Transparent
            }
            Text(l.ifEmpty { " " }, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = if (l.startsWith("@@")) CfColors.brand else CfColors.text, softWrap = false,
                modifier = Modifier.background(bg).padding(horizontal = CfSpace.M))
        }
    }
}

@Composable
private fun Notice(text: String, color: Color) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S))
}

private fun stateLabel(state: String) = when (state) {
    "open" -> "Offen"
    "merged" -> "Zusammengeführt"
    else -> "Geschlossen"
}

@Composable
private fun stateColor(state: String): Color = when (state) {
    "open" -> CfColors.success
    "merged" -> CfColors.blueprint
    else -> CfColors.textSecondary
}

private const val DIFF_ALPHA = 0.14f
private const val MAX_PATCH_LINES = 1_500
