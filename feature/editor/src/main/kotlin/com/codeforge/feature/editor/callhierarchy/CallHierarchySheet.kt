/**
 * Modul: :feature:editor
 */
package com.codeforge.feature.editor.callhierarchy

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.model.LspCallHierarchyItem
import com.codeforge.core.domain.model.LspRange
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfPanelHeader
import com.codeforge.ui3.CfSegmentedControl
import com.codeforge.ui3.CfSpace

private val INDENT = 16.dp
private val ROW_MIN_HEIGHT = 48.dp
private val ICON_SIZE = 20.dp
private val PROGRESS_SIZE = 16.dp

/**
 * Aufrufhierarchie als Sheet: Umschalter Aufrufer/Aufgerufene, darunter der Baum. Pfeil klappt auf (lädt nach),
 * Antippen der Zeile springt zur Funktion bzw. zur Aufrufstelle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallHierarchySheet(
    state: CallHierarchyState,
    onAction: (CallHierarchyAction) -> Unit,
    onOpen: (path: String, range: LspRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(state) { CallHierarchyTree.rows(state) }
    ModalBottomSheet(
        onDismissRequest = { onAction(CallHierarchyAction.Dismiss) },
        modifier = modifier,
        containerColor = CfColors.panel,
    ) {
        CfPanelHeader(title = "${stringRes(R.string.lsp_call_hierarchy)}: ${state.root.name}")
        CfSegmentedControl(
            options = listOf(stringRes(R.string.call_hierarchy_incoming), stringRes(R.string.call_hierarchy_outgoing)),
            selected = if (state.incoming) 0 else 1,
            onSelect = { onAction(CallHierarchyAction.SetDirection(incoming = it == 0)) },
            modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.S),
            fillWidth = true,
        )
        LazyColumn(Modifier.fillMaxWidth().padding(bottom = CfSpace.L)) {
            items(rows, key = { it.key }) { row ->
                CallHierarchyRowView(
                    row = row,
                    onToggle = { onAction(CallHierarchyAction.Toggle(row.key, row.item)) },
                    onOpen = {
                        // Kind: zur ersten Aufrufstelle (Aufrufer) bzw. zur Funktion; Wurzel: zur Funktion.
                        val site = row.callSites.firstOrNull().takeIf { state.incoming && row.depth > 0 }
                        onOpen(row.item.path, site ?: row.item.selectionRange)
                    },
                )
            }
        }
    }
}

@Composable
private fun CallHierarchyRowView(row: CallHierarchyRow, onToggle: () -> Unit, onOpen: () -> Unit) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = ROW_MIN_HEIGHT)
                .clickable(onClick = onOpen)
                .padding(start = CfSpace.S + INDENT * row.depth, end = CfSpace.L),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onToggle) {
                Icon(
                    imageVector = if (row.expanded) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringRes(R.string.call_hierarchy_expand),
                    tint = CfColors.textSecondary,
                    modifier = Modifier.size(ICON_SIZE),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = row.item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = location(row.item, row.callSites.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = CfColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (row.loading) {
                Box(Modifier.padding(start = CfSpace.S)) {
                    CircularProgressIndicator(Modifier.size(PROGRESS_SIZE), strokeWidth = 2.dp, color = CfColors.brand)
                }
            }
        }
        if (row.expanded && row.empty) {
            Text(
                text = stringRes(R.string.call_hierarchy_empty),
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(start = CfSpace.S + INDENT * (row.depth + 1) + ROW_MIN_HEIGHT, bottom = CfSpace.S),
            )
        }
    }
}

// „Datei.kt:12 · 3×“ (Anzahl der Aufrufstellen ab 2).
private fun location(item: LspCallHierarchyItem, sites: Int): String {
    val base = "${item.path.substringAfterLast('/')}:${item.selectionRange.start.line + 1}"
    return if (sites > 1) "$base · $sites×" else base
}
