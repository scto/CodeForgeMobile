/**
 * Modul: :app
 *
 * ⋮-Menü der Kopfzeile des Arbeitsbereichs: seltene Aktionen (Layouts nach Compose umwandeln, Ergebnis der Umwandlung,
 * Debugger) statt eigener Symbole – die Kopfzeile zeigt nur ☰, Projekt, Start/Tasks/Ausgabe und ⋮.
 */
package com.codeforge.app

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.core.ui.TooltipIconButton
import com.codeforge.ui3.CfColors

/** ⋮ mit [actions]; ohne Einträge wird nichts gezeichnet. */
@Composable
fun WorkspaceOverflowMenu(actions: List<OverflowAction>, modifier: Modifier = Modifier) {
    if (actions.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        TooltipIconButton(onClick = { open = true }, label = stringRes(R.string.editor_more_actions)) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringRes(R.string.editor_more_actions))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CfColors.panel) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = { Text(action.label) },
                    leadingIcon = { Icon(action.icon, contentDescription = null) },
                    onClick = {
                        open = false
                        action.onClick()
                    },
                )
            }
        }
    }
}
