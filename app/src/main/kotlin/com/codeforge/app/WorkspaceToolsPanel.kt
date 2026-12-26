/**
 * Modul: :app
 *
 * Panel „Werkzeuge“ der Seitenleiste: alle Einträge, die nicht in der Rail stehen – eingebaute Werkzeuge
 * (Module, Layouts, Asset Studio, Theme, Projekt-Info, Abhängigkeiten) und Plugin-Ansichten – als Kacheln.
 * Lange drücken heftet eine Kachel an die Rail an bzw. löst sie.
 */
package com.codeforge.app

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSectionHeader
import com.codeforge.ui3.CfSpace

private val TILE_WIDTH = 80.dp
private val ICON_BOX = 44.dp
private val ICON_SIZE = 24.dp
private val PIN_SIZE = 14.dp

/** Kachel im Werkzeuge-Panel; [pinId] `null` = nicht anheftbar (Routen wie Theme oder Abhängigkeiten). */
@Immutable
data class ToolTile(
    val key: String,
    val title: String,
    val icon: ImageVector,
    val pinId: String?,
    val pinned: Boolean,
    val selected: Boolean,
)

/** Inhalt des Panels: Abschnitte „Werkzeuge“ und „Erweiterungen“, darunter der Hinweis zum Anheften. */
@Composable
fun WorkspaceToolsPanel(
    tools: List<ToolTile>,
    extensions: List<ToolTile>,
    onOpen: (ToolTile) -> Unit,
    onTogglePin: (ToolTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = CfSpace.L)) {
        CfSectionHeader(stringRes(R.string.drawer_tools), count = tools.size)
        Tiles(tools, onOpen, onTogglePin)
        CfSectionHeader(stringRes(R.string.tools_extensions), count = extensions.size)
        if (extensions.isEmpty()) {
            Text(
                stringRes(R.string.tools_no_extensions),
                style = MaterialTheme.typography.bodySmall,
                color = CfColors.textSecondary,
                modifier = Modifier.padding(horizontal = CfSpace.L),
            )
        } else {
            Tiles(extensions, onOpen, onTogglePin)
        }
        Text(
            stringRes(R.string.tools_pin_hint, RailPolicy.MAX_PINNED),
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
            modifier = Modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.L),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Tiles(tiles: List<ToolTile>, onOpen: (ToolTile) -> Unit, onTogglePin: (ToolTile) -> Unit) {
    FlowRow(
        modifier = Modifier.padding(horizontal = CfSpace.M),
        horizontalArrangement = Arrangement.spacedBy(CfSpace.Xs),
        verticalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        tiles.forEach { tile -> Tile(tile, { onOpen(tile) }, { onTogglePin(tile) }) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tile(tile: ToolTile, onClick: () -> Unit, onLongClick: () -> Unit) {
    val tint = if (tile.selected) CfColors.brand else CfColors.text
    Column(
        modifier = Modifier
            .width(TILE_WIDTH)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick.takeIf { tile.pinId != null })
            .padding(vertical = CfSpace.Xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(ICON_BOX)
                .background(
                    if (tile.selected) CfColors.brand.copy(alpha = SELECTED_ALPHA) else CfColors.elevated,
                    RoundedCornerShape(CfRadius.Control),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tile.icon, contentDescription = null, tint = tint, modifier = Modifier.size(ICON_SIZE))
            if (tile.pinned) {
                Icon(
                    Icons.Filled.PushPin,
                    contentDescription = stringRes(R.string.tools_pinned),
                    tint = CfColors.brand,
                    modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(PIN_SIZE),
                )
            }
        }
        Text(
            tile.title,
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = CfSpace.Xs),
        )
    }
}

private const val SELECTED_ALPHA = 0.14f
