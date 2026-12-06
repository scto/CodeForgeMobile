// Modul: :feature:editor
package com.codeforge.feature.editor.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.designsystem.OptionalThemedFileIcon
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/**
 * Editor-Tabs im UI3-Stil: 40 dp, Datei-Symbol, Name 13 sp, ungespeichert = 6-dp-Punkt in der Markenfarbe vor dem
 * Namen; der aktive Tab hat einen 2-dp-Unterstrich und ✕ zum Schließen. Langes Drücken öffnet das Kontextmenü.
 */
@Composable
fun EditorTabStrip(
    names: List<String>,
    dirty: List<Boolean>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onAction: (Int, EditorTabAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // Neu geöffnete oder gewählte Tabs sichtbar halten.
    LaunchedEffect(selected, names.size) {
        // Erst nach dem ersten Layout entscheiden, ob der gewählte Tab schon ganz sichtbar ist.
        val visible = snapshotFlow { listState.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() || names.isEmpty() }
        val fullyVisible = visible.any {
            it.index == selected && it.offset >= 0 && it.offset + it.size <= listState.layoutInfo.viewportEndOffset
        }
        if (selected in names.indices && !fullyVisible) listState.animateScrollToItem(selected)
    }
    Column(modifier.fillMaxWidth().background(CfColors.panel)) {
        LazyRow(state = listState, modifier = Modifier.fillMaxWidth().height(TAB_HEIGHT.dp)) {
            itemsIndexed(names) { index, name ->
                EditorTab(
                    name = name,
                    dirty = dirty.getOrElse(index) { false },
                    active = index == selected,
                    canCloseOthers = names.size > 1,
                    onSelect = { onSelect(index) },
                    onAction = { onAction(index, it) },
                )
            }
        }
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditorTab(
    name: String,
    dirty: Boolean,
    active: Boolean,
    canCloseOthers: Boolean,
    onSelect: () -> Unit,
    onAction: (EditorTabAction) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box {
        Column(
            modifier = Modifier
                .height(TAB_HEIGHT.dp)
                .background(if (active) CfColors.canvas else CfColors.panel)
                .combinedClickable(role = Role.Tab, onClick = onSelect, onLongClick = { menu = true }),
        ) {
            TabLabel(name, dirty, active, onClose = { onAction(EditorTabAction.CLOSE) }, modifier = Modifier.weight(1f))
            val underline = if (active) CfColors.brand else CfColors.panel.copy(alpha = 0f)
            Box(Modifier.fillMaxWidth().height(2.dp).background(underline, RoundedCornerShape(1.dp)))
        }
        TabMenu(expanded = menu, canCloseOthers = canCloseOthers, onDismiss = { menu = false }, onAction = onAction)
    }
}

// Inhalt eines Tabs: Ungespeichert-Punkt, Datei-Symbol, Name und am aktiven Tab ✕.
@Composable
private fun TabLabel(name: String, dirty: Boolean, active: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(start = CfSpace.M, end = if (active) 0.dp else CfSpace.M),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dirty) Box(Modifier.size(DOT_SIZE.dp).background(CfColors.brand, CircleShape))
        OptionalThemedFileIcon(name, Modifier.size(ICON_SIZE.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            color = if (active) CfColors.text else CfColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (active) {
            IconButton(onClick = onClose, modifier = Modifier.size(CLOSE_TOUCH.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringRes(R.string.editor_tab_close),
                    tint = CfColors.textSecondary,
                    modifier = Modifier.size(CLOSE_ICON.dp),
                )
            }
        }
    }
}

// Kontextmenü per langem Druck: Schließen, andere schließen, alle schließen.
@Composable
private fun TabMenu(
    expanded: Boolean,
    canCloseOthers: Boolean,
    onDismiss: () -> Unit,
    onAction: (EditorTabAction) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = CfColors.panel) {
        listOf(
            Triple(R.string.editor_tab_close, EditorTabAction.CLOSE, true),
            Triple(R.string.editor_tab_close_others, EditorTabAction.CLOSE_OTHERS, canCloseOthers),
            Triple(R.string.editor_tab_close_all, EditorTabAction.CLOSE_ALL, true),
        ).forEach { (label, action, enabled) ->
            DropdownMenuItem(
                text = { Text(stringRes(label), style = MaterialTheme.typography.bodyMedium) },
                enabled = enabled,
                onClick = {
                    onDismiss()
                    onAction(action)
                },
            )
        }
    }
}

private const val TAB_HEIGHT = 40
private const val DOT_SIZE = 6
private const val ICON_SIZE = 16
private const val CLOSE_TOUCH = 32
private const val CLOSE_ICON = 14
