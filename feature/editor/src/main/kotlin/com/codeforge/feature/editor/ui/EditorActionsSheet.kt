/**
 * Modul: :feature:editor
 *
 * Blatt „Weitere Aktionen“ der Editor-Werkzeugleiste: alle selteneren Aktionen nach Gruppen als Kacheln
 * (Symbol + Beschriftung), damit die Leiste selbst nur die wichtigsten Plätze braucht.
 */
package com.codeforge.feature.editor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

private val TILE_WIDTH = 76.dp
private val ICON_BOX = 40.dp
private val ICON_SIZE = 22.dp
private const val DISABLED_ALPHA = 0.38f

/** Eine Aktion im Blatt; [tint] `null` = Standardfarbe. */
@Immutable
data class EditorAction(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val tint: Color? = null,
    val onClick: () -> Unit,
)

/** Gruppe mit Überschrift; leere Gruppen werden nicht angezeigt. */
@Immutable
data class EditorActionGroup(val title: String, val actions: List<EditorAction>)

/** Unteres Blatt mit allen Gruppen; ein Tipp schließt das Blatt und führt die Aktion aus. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorActionsSheet(groups: List<EditorActionGroup>, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier, containerColor = CfColors.panel) {
        LazyColumn(contentPadding = PaddingValues(bottom = CfSpace.Xl)) {
            items(groups.filter { it.actions.isNotEmpty() }, key = { it.title }) { group ->
                CfSectionHeader(group.title)
                ActionTiles(group.actions) { action ->
                    onDismiss()
                    action.onClick()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionTiles(actions: List<EditorAction>, onClick: (EditorAction) -> Unit) {
    FlowRow(
        modifier = Modifier.padding(horizontal = CfSpace.M, vertical = CfSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.Xs),
        verticalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        actions.forEach { action -> ActionTile(action) { onClick(action) } }
    }
}

@Composable
private fun ActionTile(action: EditorAction, onClick: () -> Unit) {
    val alpha = if (action.enabled) 1f else DISABLED_ALPHA
    Column(
        modifier = Modifier
            .width(TILE_WIDTH)
            .clickable(enabled = action.enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = CfSpace.Xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(ICON_BOX).background(CfColors.elevated, RoundedCornerShape(CfRadius.Control)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(action.icon, contentDescription = null, tint = (action.tint ?: CfColors.text).copy(alpha = alpha), modifier = Modifier.size(ICON_SIZE))
        }
        Text(
            action.label,
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary.copy(alpha = alpha),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = CfSpace.Xs),
        )
    }
}
