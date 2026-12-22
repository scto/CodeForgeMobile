// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfChip
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconTile
import com.codeforge.ui3.CfSpace

/**
 * Gerüst eines Einrichtungsschritts: Kopf (Kachel, Titel, Text), scrollbarer Inhalt, unten fixierte Aktionen.
 */
@Composable
internal fun StepScaffold(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    bottom: @Composable ColumnScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = CfSpace.L, vertical = CfSpace.L),
            verticalArrangement = Arrangement.spacedBy(CfSpace.M),
        ) {
            item(key = "head") { StepHeader(icon, title, subtitle) }
            content()
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = CfSpace.M),
            verticalArrangement = Arrangement.spacedBy(CfSpace.S),
            content = bottom,
        )
    }
}

/** Kopf eines Schritts. */
@Composable
internal fun StepHeader(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CfSpace.S)) {
        CfIconTile(icon, size = HEAD_TILE)
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary)
    }
}

/** Großes rundes Symbol für Begrüßung und Abschluss. */
@Composable
internal fun HeroIcon(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(
        modifier.size(HERO).clip(CircleShape).background(CfColors.brand),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(HERO_ICON))
    }
}

/** Aufzählungspunkt mit Haken. */
@Composable
internal fun CheckLine(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(Icons.Filled.Check, contentDescription = null, tint = CfColors.brand, modifier = Modifier.padding(top = 2.dp).size(16.dp))
        Spacer(Modifier.width(CfSpace.S))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Seitenpunkte der Begrüßung. */
@Composable
internal fun PageDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        repeat(count) { i ->
            Box(
                Modifier.padding(horizontal = 3.dp)
                    .height(6.dp)
                    .width(if (i == current) 18.dp else 6.dp)
                    .clip(CircleShape)
                    .background(if (i == current) CfColors.brand else CfColors.border),
            )
        }
    }
}

/** Farbwahl als Chips (System, Dunkel, Hell, Dynamisch). */
@Composable
internal fun ThemeChips(selected: ThemeChoice, onSelect: (ThemeChoice) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
        Text(stringRes(R.string.ob_theme), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(CfSpace.S)) {
            listOf(
                ThemeChoice.SYSTEM to R.string.ob_theme_system,
                ThemeChoice.DARK to R.string.ob_theme_dark,
                ThemeChoice.LIGHT to R.string.ob_theme_light,
                ThemeChoice.DYNAMIC to R.string.ob_theme_dynamic,
            ).forEach { (choice, label) ->
                CfChip(label = stringRes(label), selected = choice == selected, onClick = { onSelect(choice) })
            }
        }
    }
}

/** Symbol für den Zustand eines Eintrags der Warteschlange. */
@Composable
internal fun QueueStateIcon(state: QueueState, modifier: Modifier = Modifier) {
    val m = modifier.size(18.dp)
    when (state) {
        QueueState.RUNNING -> CircularProgressIndicator(m, strokeWidth = 2.dp, color = CfColors.brand)
        QueueState.DONE -> Icon(Icons.Filled.Check, null, m, tint = CfColors.success)
        QueueState.SKIPPED -> Icon(Icons.Filled.Remove, null, m, tint = CfColors.textSecondary)
        QueueState.FAILED -> Icon(Icons.Filled.Warning, null, m, tint = CfColors.error)
        QueueState.PENDING -> Icon(Icons.Filled.Download, null, m, tint = CfColors.textSecondary)
    }
}

/** Fehlerzeile mit Symbol. */
@Composable
internal fun ErrorLine(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(Icons.Filled.Close, null, Modifier.padding(top = 2.dp).size(16.dp), tint = CfColors.error)
        Spacer(Modifier.width(CfSpace.S))
        Text(text, style = MaterialTheme.typography.bodySmall, color = CfColors.error)
    }
}

/** Größe in MB/GB lesbar. */
internal fun formatMb(mb: Long): String =
    if (mb >= GB) String.format(java.util.Locale.ROOT, "%.1f GB", mb / GB.toDouble()) else "$mb MB"

private const val GB = 1_024L
private val HEAD_TILE = 44.dp
private val HERO = 88.dp
private val HERO_ICON = 40.dp
