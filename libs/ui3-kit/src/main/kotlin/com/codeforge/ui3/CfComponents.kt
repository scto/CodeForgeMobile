/**
 * Modul: :libs:ui3-kit
 * @author Thomas Schmid
 *
 * Bausteine im Figma-UI3-Stil für alle Screens: Panel-Kopfzeile, Suchfeld, Chips, Segment-Umschalter, Karte,
 * Listenzeile, Abschnittskopf, Badge, kompakte Buttons. Sichtbar kompakt (32/40/56 dp), Touch-Ziele bleiben 48 dp.
 */
package com.codeforge.ui3

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Kopfzeile eines Panels/Screens: Titel links, Aktionen rechts, 48 dp hoch, untere Haarlinie. */
@Composable
fun CfPanelHeader(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth().background(CfColors.panel)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(LocalCfDensity.current.barHeight).padding(start = CfSpace.L, end = CfSpace.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            actions()
        }
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    }
}

/** Gefülltes Suchfeld (40 dp, Radius 8); Fokus zeigt einen 1-dp-Rahmen in der Markenfarbe. */
@Composable
fun CfSearchField(
    query: String,
    onQuery: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(CfRadius.Control)
    BasicTextField(
        value = query,
        onValueChange = onQuery,
        singleLine = true,
        interactionSource = interaction,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = CfColors.text),
        cursorBrush = SolidColor(CfColors.brand),
        modifier = modifier
            .fillMaxWidth()
            .height(LocalCfDensity.current.searchHeight)
            .background(if (focused) CfColors.panel else CfColors.elevated, shape)
            .border(CfSize.Hairline, if (focused) CfColors.brand else Color.Transparent, shape),
        decorationBox = { inner ->
            Row(Modifier.padding(horizontal = CfSpace.M), verticalAlignment = Alignment.CenterVertically) {
                Icon(leadingIcon, contentDescription = null, tint = CfColors.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(CfSpace.S))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary, maxLines = 1)
                    }
                    inner()
                }
            }
        },
    )
}

/** Filter-Chip (Radius 6, 11 sp): ausgewählt invertiert, sonst erhöhte Fläche. */
@Composable
fun CfChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = if (selected) CfColors.text else CfColors.elevated
    val content = if (selected) CfColors.panel else CfColors.textSecondary
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .background(container, RoundedCornerShape(CfRadius.Chip))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = content, maxLines = 1)
    }
}

/** Segment-Umschalter (z. B. „Entdecken | Installiert 4“); [fillWidth] verteilt die Segmente auf die ganze Breite. */
@Composable
fun CfSegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    counts: List<Int?> = emptyList(),
    fillWidth: Boolean = false,
) {
    Row(
        modifier = modifier
            .background(CfColors.elevated, RoundedCornerShape(CfRadius.Control))
            .border(CfSize.Hairline, CfColors.border, RoundedCornerShape(CfRadius.Control))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            Segment(
                label = label,
                active = index == selected,
                count = counts.getOrNull(index),
                onClick = { onSelect(index) },
                modifier = if (fillWidth) Modifier.weight(1f) else Modifier,
            )
        }
    }
}

@Composable
private fun Segment(label: String, active: Boolean, count: Int?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .height(CfSize.Control - 4.dp)
            .background(if (active) CfColors.panel else Color.Transparent, RoundedCornerShape(6.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) CfColors.text else CfColors.textSecondary,
            maxLines = 1,
        )
        if (count != null) {
            Spacer(Modifier.width(6.dp))
            CfBadge(count.toString(), CfColors.brand)
        }
    }
}

/** Kleines Badge: 12 % Fläche, Text in voller Farbe (Status, Typ, Zähler). */
@Composable
fun CfBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        modifier = modifier
            .background(color.copy(alpha = BADGE_ALPHA), RoundedCornerShape(CfRadius.Chip))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** Karte (Radius 12, 1-dp-Rahmen, keine Schatten); Innenabstand 14 dp. */
@Composable
fun CfCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(CfSpace.CardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(CfRadius.Card)
    Surface(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = CfColors.panel,
        border = BorderStroke(CfSize.Hairline, CfColors.border),
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/** Symbolkachel (32 oder 48 dp) mit getönter Fläche. */
@Composable
fun CfIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = CfSize.TileSmall,
    tint: Color = CfColors.brand,
) {
    val radius = if (size >= CfSize.Tile) CfRadius.Card else CfRadius.Control
    Box(
        modifier = modifier.size(size).background(tint.copy(alpha = TILE_ALPHA), RoundedCornerShape(radius)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size / 2 + 2.dp))
    }
}

/** Listenzeile (56 dp): Kachel, Titel, Untertitel, rechts Aktion; optional roter Problem-Punkt an der Kachel. */
@Composable
fun CfListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    problem: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LocalCfDensity.current.rowHeight)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = CfSpace.M, end = CfSpace.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            RowLeading(leading, problem)
            Spacer(Modifier.width(CfSpace.M))
        }
        RowTexts(title, subtitle, problem, Modifier.weight(1f))
        trailing()
    }
}

@Composable
private fun RowLeading(leading: @Composable () -> Unit, problem: Boolean) {
    Box {
        leading()
        if (problem) {
            Box(Modifier.align(Alignment.TopEnd).size(8.dp).background(CfColors.error, CircleShape))
        }
    }
}

@Composable
private fun RowTexts(title: String, subtitle: String?, problem: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = CfSpace.S)) {
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (problem) CfColors.error else CfColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Abschnittskopf: 11 sp, Großbuchstaben, gesperrt, optional Zähler. */
@Composable
fun CfSectionHeader(title: String, modifier: Modifier = Modifier, count: Int? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = CfSpace.L, end = CfSpace.L, top = CfSpace.L, bottom = CfSpace.S),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = CfColors.textSecondary,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (count != null) {
            Spacer(Modifier.width(CfSpace.S))
            CfBadge(count.toString(), CfColors.textSecondary)
        }
    }
}

/** Kompakter Haupt-Button (32 dp sichtbar, Radius 8). */
@Composable
fun CfPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = CfSize.Control),
        shape = RoundedCornerShape(CfRadius.Control),
        contentPadding = PaddingValues(horizontal = CfSpace.M, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = CfColors.brand),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

/** Kompakter Neben-Button: erhöhte Fläche mit Rahmen. */
@Composable
fun CfSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = CfSize.Control),
        shape = RoundedCornerShape(CfRadius.Control),
        contentPadding = PaddingValues(horizontal = CfSpace.M, vertical = 0.dp),
        border = BorderStroke(CfSize.Hairline, CfColors.border),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = CfColors.elevated, contentColor = CfColors.text),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

private const val BADGE_ALPHA = 0.12f
private const val TILE_ALPHA = 0.14f
