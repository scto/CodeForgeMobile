/**
 * Plugin: Git Graph – Seitenleiste (Graph mit Spuren, Refs, Betreff) und Bildschirm (Commit-Details, Aktionen).
 */
package com.codeforge.plugin.gitgraph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.FilterList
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import com.codeforge.ui3.CfDialog
import com.codeforge.ui3.CfEmptyState
import com.codeforge.ui3.CfIconButton
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSecondaryButton
import com.codeforge.ui3.CfSpace
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Seitenleiste „Graph“. */
class GraphSidebar(private val state: GraphState) : PluginSidebarView {
    override val id = "git-graph"
    override val title = "Git Graph"
    override val icon: ImageVector = Icons.Filled.AccountTree

    @Composable
    override fun Content(scope: PluginSidebarScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        LaunchedEffect(scope.projectRoot) { if (ui.root != scope.projectRoot || ui.rows.isEmpty()) state.load(scope.projectRoot) }
        val palette = lanePalette()
        Column(modifier) {
            CfPanelHeader(title = "Git Graph") {
                CfIconButton(Icons.Filled.FilterList, if (ui.allBranches) "Nur aktueller Branch" else "Alle Branches", { state.toggleAll() })
                CfIconButton(Icons.Filled.Refresh, "Aktualisieren", { state.load(scope.projectRoot) })
            }
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            when {
                ui.error != null -> CfEmptyState(ui.error ?: "", icon = Icons.Filled.AccountTree)
                ui.rows.isEmpty() && !ui.loading -> CfEmptyState("Keine Commits", icon = Icons.Filled.AccountTree)
                else -> LazyColumn {
                    items(ui.rows, key = { it.commit.hash }) { row ->
                        GraphLine(row, palette, selected = ui.selected?.hash == row.commit.hash) {
                            state.select(row.commit)
                            scope.openScreen(GraphScreen.ID)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun lanePalette(): List<Color> =
    listOf(CfColors.brand, CfColors.success, CfColors.rating, CfColors.error, CfColors.blueprint, CfColors.textSecondary)

@Composable
private fun GraphLine(row: GraphRow, palette: List<Color>, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) CfColors.brand.copy(alpha = SELECTED_ALPHA) else Color.Transparent
    Row(
        Modifier.fillMaxWidth().height(ROW_HEIGHT.dp).background(bg).clickable(onClick = onClick).padding(end = CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.width((row.width.coerceAtMost(MAX_LANES) * LANE + LANE / 2).dp).fillMaxSize()) {
            val lane = LANE.dp.toPx()
            val x = { c: Int -> lane / 2 + c * lane }
            val mid = size.height / 2
            val stroke = STROKE.dp.toPx()
            row.segments.forEach { s ->
                val color = palette[(if (s.top) s.from else s.to) % palette.size]
                if (s.top) {
                    drawLine(color, Offset(x(s.from), 0f), Offset(x(s.to), mid), stroke)
                } else {
                    drawLine(color, Offset(x(s.from), mid), Offset(x(s.to), size.height), stroke)
                }
            }
            drawCircle(palette[row.column % palette.size], radius = DOT.dp.toPx(), center = Offset(x(row.column), mid))
        }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(CfSpace.Xs), verticalAlignment = Alignment.CenterVertically) {
                GitGraph.labels(row.commit.refs).take(MAX_LABELS).forEach { (name, kind) -> RefBadge(name, kind) }
                Text(row.commit.subject, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                "${row.commit.short} · ${row.commit.author} · ${date(row.commit.time)}",
                fontSize = 11.sp,
                color = CfColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RefBadge(name: String, kind: RefKind) {
    val color = when (kind) {
        RefKind.HEAD -> CfColors.brand
        RefKind.BRANCH -> CfColors.success
        RefKind.REMOTE -> CfColors.blueprint
        RefKind.TAG -> CfColors.rating
    }
    Text(
        name,
        fontSize = 10.sp,
        color = color,
        maxLines = 1,
        modifier = Modifier.background(color.copy(alpha = BADGE_ALPHA), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp),
    )
}

/** Bildschirm: Details und Aktionen des gewählten Commits. */
class GraphScreen(private val state: GraphState) : PluginScreen {
    override val id = ID
    override val title = "Commit"

    @Composable
    override fun Content(scope: PluginUiScope, modifier: Modifier) {
        val ui by state.ui.collectAsState()
        val c = ui.selected
        var nameFor by remember { mutableStateOf<CommitAction?>(null) }
        if (c == null) {
            CfEmptyState("Kein Commit gewählt", modifier, message = "Einen Commit in der Seitenleiste „Git Graph“ antippen.")
            return
        }
        nameFor?.let { action -> NameDialog(action, onDone = { name -> nameFor = null; name?.let { state.run(action, it) } }) }
        Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CfListRow(title = c.subject, subtitle = "${c.hash}\n${c.author} · ${date(c.time)}")
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(CfSpace.L), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
                CommitAction.entries.forEach { a ->
                    CfSecondaryButton(a.label, onClick = {
                        if (a == CommitAction.BRANCH || a == CommitAction.TAG) nameFor = a else state.run(a)
                    })
                }
            }
            ui.log?.let { Mono(it, CfColors.textSecondary) }
            Mono(ui.details ?: "…", CfColors.text)
            CfSecondaryButton("Zurück", onClick = { scope.close() }, modifier = Modifier.padding(CfSpace.L))
        }
    }

    companion object {
        const val ID = "commit"
    }
}

@Composable
private fun Mono(text: String, color: Color) {
    Text(
        text,
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        color = color,
        modifier = Modifier.fillMaxWidth().background(CfColors.canvas).horizontalScroll(rememberScrollState()).padding(CfSpace.M),
        softWrap = false,
    )
}

@Composable
private fun NameDialog(action: CommitAction, onDone: (String?) -> Unit) {
    var name by remember { mutableStateOf("") }
    CfDialog(
        title = action.label.removeSuffix(" …"),
        confirmLabel = "Erstellen",
        onConfirm = { onDone(name.trim().takeIf(GitRefs::validName)) },
        onDismiss = { onDone(null) },
        dismissLabel = "Abbrechen",
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") },
            singleLine = true,
            isError = name.isNotBlank() && !GitRefs.validName(name.trim()),
            shape = MaterialTheme.shapes.small,
        )
    }
}

private fun date(epochSeconds: Long): String =
    SimpleDateFormat("dd.MM.yy HH:mm", Locale.GERMANY).format(Date(epochSeconds * MILLIS))

private const val ROW_HEIGHT = 44
private const val LANE = 14
private const val MAX_LANES = 12
private const val DOT = 4
private const val STROKE = 2
private const val MAX_LABELS = 3
private const val SELECTED_ALPHA = 0.12f
private const val BADGE_ALPHA = 0.16f
private const val MILLIS = 1000L
