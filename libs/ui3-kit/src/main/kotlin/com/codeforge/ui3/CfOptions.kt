/**
 * Modul: :libs:ui3-kit
 * @author Thomas Schmid
 *
 * Auswahl als Optionskarten (Einfachauswahl mit Beschreibung), z. B. für Einrichtungs- und Assistenten-Schritte:
 * Abschnittskarte mit Symbol, Titel und Untertitel, darin [CfRadioOption]-Zeilen.
 */
package com.codeforge.ui3

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role

/** Abschnittskarte mit Symbolkachel, Titel und Untertitel; [content] enthält die Optionen. */
@Composable
fun CfOptionSection(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CfRadius.Card),
        color = CfColors.panel,
        border = BorderStroke(CfSize.Hairline, CfColors.border),
    ) {
        Column(Modifier.padding(CfSpace.M), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CfIconTile(icon)
                Spacer(Modifier.width(CfSpace.M))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                }
            }
            content()
        }
    }
}

/** Eine Option: Radio, Titel, Beschreibung, optional Badge (z. B. „Empfohlen“); gewählt = Markenrahmen. */
@Composable
fun CfRadioOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(CfRadius.Control)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (selected) CfColors.brand.copy(alpha = SELECTED_ALPHA) else CfColors.panel, shape)
            .border(CfSize.Hairline, if (selected) CfColors.brand else CfColors.border, shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(end = CfSpace.M, top = CfSpace.Xs, bottom = CfSpace.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(selectedColor = CfColors.brand),
            modifier = Modifier.padding(CfSpace.M),
        )
        Column(Modifier.weight(1f).padding(vertical = CfSpace.S)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) CfColors.text else CfColors.textSecondary,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (badge != null) {
                    Spacer(Modifier.width(CfSpace.S))
                    CfBadge(badge, CfColors.success)
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        }
    }
}

private const val SELECTED_ALPHA = 0.08f
