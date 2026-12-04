/**
 * Modul: :feature:git
 * @author Thomas Schmid
 *
 * Gemeinsame UI3-Teile des Git-Panels: Abschnittskopf (GROSSBUCHSTABEN, Zähler-Badge, Aktion rechts) und
 * Leerhinweis.
 */
package com.codeforge.feature.git

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfSpace

/** Abschnittskopf im Git-Panel; [color] färbt Titel und Zähler (z. B. Konflikte rot). */
@Composable
internal fun GitSectionHeader(
    title: String,
    count: Int?,
    modifier: Modifier = Modifier,
    color: Color = CfColors.textSecondary,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = CfSpace.L, end = CfSpace.Xs, top = CfSpace.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = color)
        if (count != null) {
            Spacer(Modifier.width(CfSpace.S))
            CfBadge(count.toString(), color)
        }
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

/** Kurzer Hinweis in einer leeren Liste. */
@Composable
internal fun GitEmptyHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = CfColors.textSecondary,
        modifier = modifier.padding(horizontal = CfSpace.L, vertical = CfSpace.Xs),
    )
}


