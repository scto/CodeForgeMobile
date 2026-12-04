package com.codeforge.feature.assetstudio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.feature.assetstudio.StudioAction
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfGroup
import com.codeforge.ui3.CfGroupDivider
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfListRow
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/** Drawer-Panel „Asset Studio“ (UI3): Studio-Karte mit Start-Button und vier Schnellaktionen als Zeilen. */
@Composable
fun AssetStudioPanel(onAction: (StudioAction) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = CfSpace.M),
        verticalArrangement = Arrangement.spacedBy(CfSpace.Xs),
    ) {
        CfCard(Modifier.padding(horizontal = CfSpace.L)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CfIconTile(Icons.Filled.Brush, size = CfSize.Tile)
                Spacer(Modifier.width(CfSpace.M))
                Column(Modifier.weight(1f)) {
                    Text(stringRes(R.string.assetstudio_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringRes(R.string.assetstudio_subtitle), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                }
            }
            Spacer(Modifier.padding(top = CfSpace.M))
            CfPrimaryButton(stringRes(R.string.assetstudio_launch), { onAction(StudioAction.STUDIO) }, Modifier.fillMaxWidth())
        }
        CfGroup(title = stringRes(R.string.assetstudio_quick_actions)) {
            QuickAction(Icons.Filled.Draw, R.string.assetstudio_create_drawable, CfColors.brand) { onAction(StudioAction.DRAWABLE) }
            CfGroupDivider()
            QuickAction(Icons.Filled.Interests, R.string.assetstudio_create_icon, CfColors.blueprint) { onAction(StudioAction.ICON) }
            CfGroupDivider()
            QuickAction(Icons.Filled.AddPhotoAlternate, R.string.assetstudio_import_image, CfColors.success) { onAction(StudioAction.IMPORT) }
            CfGroupDivider()
            QuickAction(Icons.Filled.Category, R.string.assetstudio_m3_icons, CfColors.rating) { onAction(StudioAction.M3) }
        }
    }
}

@Composable
private fun QuickAction(icon: ImageVector, label: Int, tint: Color, onClick: () -> Unit) {
    CfListRow(
        title = stringRes(label),
        leading = { CfIconTile(icon, tint = tint) },
        onClick = onClick,
    ) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = CfColors.textSecondary, modifier = Modifier.padding(end = CfSpace.S))
    }
}
