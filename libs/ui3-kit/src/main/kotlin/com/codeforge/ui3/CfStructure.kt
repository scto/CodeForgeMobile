/**
 * Modul: :libs:ui3-kit
 * @author Thomas Schmid
 *
 * Struktur-Bausteine für Panels, Werkzeuge und Einstellungen: Tabs mit Unterstrich, kompakte Werkzeugleiste,
 * gruppierte Karten, Formularzeilen, Leer-/Fehlerzustände, Panel-Kopf des unteren Bereichs und Dialog.
 */
package com.codeforge.ui3

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Tabs mit 2-dp-Unterstrich in der Markenfarbe; horizontal scrollbar, 40 dp hoch. */
@Composable
fun CfTabs(
    tabs: List<CfTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().background(CfColors.panel)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = CfSpace.S)) {
            tabs.forEachIndexed { index, tab -> TabItem(tab, active = index == selected) { onSelect(index) } }
        }
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    }
}

@Composable
private fun TabItem(tab: CfTab, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .height(TAB_HEIGHT.dp)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = CfSpace.M),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                tab.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) CfColors.text else CfColors.textSecondary,
                maxLines = 1,
            )
            tab.count?.let {
                Spacer(Modifier.width(6.dp))
                CfBadge(it.toString(), if (active) CfColors.brand else CfColors.textSecondary)
            }
        }
        Box(
            Modifier
                .height(2.dp)
                .fillMaxWidth()
                .background(if (active) CfColors.brand else CfColors.panel, RoundedCornerShape(1.dp)),
        )
    }
}

/** Kompakter Icon-Button (sichtbar 32 dp, Touch 48 dp); [active] hebt ihn wie ein gewähltes Werkzeug hervor. */
@Composable
fun CfIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        Box(
            Modifier
                .size(CfSize.Control)
                .background(if (active) CfColors.brand.copy(alpha = ACTIVE_ALPHA) else CfColors.panel.copy(alpha = 0f), RoundedCornerShape(CfRadius.Control)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, tint = if (active) CfColors.brand else CfColors.textSecondary, modifier = Modifier.size(ICON_SIZE.dp))
        }
    }
}

/** Werkzeugleiste unter einer Kopfzeile: Icons links, Status rechts, 40 dp, Haarlinie unten. */
@Composable
fun CfToolbar(
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
    content: @Composable RowScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().background(CfColors.panel)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = TOOLBAR_HEIGHT.dp).padding(horizontal = CfSpace.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
            Spacer(Modifier.weight(1f))
            trailing()
        }
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    }
}

/** Gruppe von Zeilen in einer Karte, getrennt durch Haarlinien (Einstellungen, Formulare, Listen-Abschnitte). */
@Composable
fun CfGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) CfSectionHeader(title)
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.L),
            shape = RoundedCornerShape(CfRadius.Card),
            color = CfColors.panel,
            border = BorderStroke(CfSize.Hairline, CfColors.border),
        ) {
            Column(content = content)
        }
    }
}

/** Haarlinie zwischen Zeilen einer [CfGroup]. */
@Composable
fun CfGroupDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.padding(start = CfSpace.M), thickness = CfSize.Hairline, color = CfColors.border)
}

/** Einstellungszeile mit Schalter (ganze Zeile tippbar). */
@Composable
fun CfSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LocalCfDensity.current.rowHeight)
            .clickable(enabled = enabled, role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = CfSpace.M),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = CfSpace.S)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Formularfeld-Rahmen: Beschriftung (12 sp) über dem Feld, Hilfe- oder Fehlertext darunter. */
@Composable
fun CfField(
    label: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    error: String? = null,
    field: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = CfColors.textSecondary)
        Spacer(Modifier.height(CfSpace.Xs))
        field()
        val hint = error ?: supporting
        if (hint != null) {
            Spacer(Modifier.height(CfSpace.Xs))
            Text(hint, style = MaterialTheme.typography.labelSmall, color = if (error != null) CfColors.error else CfColors.textSecondary)
        }
    }
}

/** Leer-, Lade- oder Fehlerzustand: gestrichelt wirkende Karte mit Titel, Text und optionaler Aktion. */
@Composable
fun CfEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    icon: ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(CfSpace.L)
            .border(CfSize.Hairline, CfColors.border, RoundedCornerShape(CfRadius.Card))
            .padding(CfSpace.Xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CfSpace.S),
    ) {
        if (icon != null) CfIconTile(icon, size = CfSize.Tile, tint = CfColors.textSecondary)
        Text(title, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
        if (message != null) {
            Text(message, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary, textAlign = TextAlign.Center)
        }
        action?.invoke()
    }
}

/** Kopf des unteren Bereichs (Build, Logcat, Probleme, Debug): Titel, Zähler, Aktionen, Ziehgriff. */
@Composable
fun CfBottomPanelHeader(
    title: String,
    modifier: Modifier = Modifier,
    status: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth().background(CfColors.panel)) {
        Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(width = 32.dp, height = 4.dp).background(CfColors.border, RoundedCornerShape(2.dp)))
        }
        Row(
            Modifier.fillMaxWidth().height(TOOLBAR_HEIGHT.dp).padding(start = CfSpace.L, end = CfSpace.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (status != null) {
                Spacer(Modifier.width(CfSpace.S))
                Text(status, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary, maxLines = 1)
            }
            Spacer(Modifier.weight(1f))
            actions()
        }
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
    }
}

/** Dialog im UI3-Stil (Radius 16 aus dem Theme, kompakte Schrift); [destructive] färbt die Bestätigung rot. */
@Composable
fun CfDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String? = null,
    destructive: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        containerColor = CfColors.panel,
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        text = content,
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, style = MaterialTheme.typography.labelLarge, color = if (destructive) CfColors.error else CfColors.brand)
            }
        },
        dismissButton = dismissLabel?.let {
            {
                TextButton(onClick = onDismiss) {
                    Text(it, style = MaterialTheme.typography.labelLarge, color = CfColors.textSecondary)
                }
            }
        },
    )
}

private const val TAB_HEIGHT = 40
private const val TOOLBAR_HEIGHT = 40
private const val ICON_SIZE = 18
private const val ACTIVE_ALPHA = 0.14f
