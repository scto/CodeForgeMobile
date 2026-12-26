// Modul: :feature:editor
package com.codeforge.feature.editor.plugin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.codeforge.core.domain.extension.ide.IdeStatusItem
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSpace

/**
 * Statusleiste der Plugins (API 5) unter dem Editor: der wichtigste Eintrag steht sichtbar, alle weiteren bündelt ein
 * Chip „+n“; Tippen zeigt die Liste. Tippen auf einen Eintrag führt seinen Befehl aus.
 */
@Composable
fun IdeStatusBarRow(items: List<IdeStatusItem>, onClick: (commandId: String) -> Unit, modifier: Modifier = Modifier) {
    val (shown, folded) = remember(items) { StatusItems.collapse(items) }
    Row(
        modifier = modifier.fillMaxWidth().background(CfColors.panel).padding(horizontal = CfSpace.M, vertical = CfSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        shown.forEach { StatusText(it, onClick, Modifier.weight(1f, fill = false)) }
        if (folded.isNotEmpty()) FoldedChip(folded, onClick)
    }
}

@Composable
private fun StatusText(item: IdeStatusItem, onClick: (String) -> Unit, modifier: Modifier = Modifier) {
    val command = item.commandId
    Text(
        text = item.text,
        style = MaterialTheme.typography.labelMedium,
        color = if (command != null) CfColors.brand else CfColors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .semantics { item.tooltip?.let { contentDescription = it } }
            .then(if (command != null) Modifier.clickable { onClick(command) } else Modifier),
    )
}

@Composable
private fun FoldedChip(items: List<IdeStatusItem>, onClick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val label = stringRes(R.string.editor_status_more, items.size)
    Box {
        Text(
            "+${items.size}",
            style = MaterialTheme.typography.labelMedium,
            color = CfColors.textSecondary,
            modifier = Modifier
                .background(CfColors.elevated, RoundedCornerShape(CfRadius.Chip))
                .clickable(role = Role.Button) { open = true }
                .semantics { contentDescription = label }
                .padding(horizontal = CfSpace.S, vertical = CfSpace.Xs),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CfColors.panel) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    enabled = item.commandId != null,
                    onClick = {
                        open = false
                        item.commandId?.let(onClick)
                    },
                )
            }
        }
    }
}
