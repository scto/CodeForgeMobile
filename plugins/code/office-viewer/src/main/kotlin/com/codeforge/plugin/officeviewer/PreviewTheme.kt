// Hell/Dunkel-Umschalter der Vorschau: Automatisch (App-Theme), Hell oder Dunkel – gilt für alle Dateien bis zum Neustart.
package com.codeforge.plugin.officeviewer

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfIconButton

/** Darstellung der Vorschau. */
enum class PreviewThemeMode { AUTO, LIGHT, DARK }

/** Gewählte Darstellung (für alle Vorschauen dieses Plugins). */
object PreviewTheme {
    var mode by mutableStateOf(PreviewThemeMode.AUTO)

    /** Nächste Darstellung: Automatisch → Hell → Dunkel → Automatisch. */
    fun cycle() {
        mode = PreviewThemeMode.entries[(mode.ordinal + 1) % PreviewThemeMode.entries.size]
    }
}

// Feste Vorschau-Schemata mit den CodeForge-Akzenten (Indigo, Cyan).
private val LightPreview = lightColorScheme(primary = Color(0xFF4F46E5), tertiary = Color(0xFF0E7490))
private val DarkPreview = darkColorScheme(primary = Color(0xFFA5B4FC), tertiary = Color(0xFF67E8F9))

/** Knopf im Kopf der Vorschau, wechselt Automatisch/Hell/Dunkel. */
@Composable
fun PreviewThemeButton() {
    val (icon, label) = when (PreviewTheme.mode) {
        PreviewThemeMode.AUTO -> Icons.Filled.BrightnessAuto to "Darstellung: automatisch"
        PreviewThemeMode.LIGHT -> Icons.Filled.LightMode to "Darstellung: hell"
        PreviewThemeMode.DARK -> Icons.Filled.DarkMode to "Darstellung: dunkel"
    }
    CfIconButton(icon, label, { PreviewTheme.cycle() })
}

/** Inhalt in der gewählten Darstellung; Automatisch übernimmt das App-Theme unverändert. */
@Composable
fun PreviewThemed(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scheme = when (PreviewTheme.mode) {
        PreviewThemeMode.AUTO -> null
        PreviewThemeMode.LIGHT -> LightPreview
        PreviewThemeMode.DARK -> DarkPreview
    }
    if (scheme == null) {
        content()
        return
    }
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        Surface(modifier = modifier, color = CfColors.panel, contentColor = CfColors.text) { content() }
    }
}

/** Ob die Vorschau gerade dunkel dargestellt wird. */
@Composable
fun isPreviewDark(): Boolean = MaterialTheme.colorScheme.surface.luminance() < DARK_LUMINANCE

private const val DARK_LUMINANCE = 0.5f
