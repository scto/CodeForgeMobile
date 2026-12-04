/**
 * Modul: :libs:ui3-kit
 * @author Thomas Schmid
 *
 * UI3-Farbrollen als Namen über dem Material-3-ColorScheme. Damit bleiben die CodeForge-Farben (und jedes
 * Nutzer-/Extension-Theme) erhalten, während alle Screens dieselbe Flächen-Hierarchie wie Figma UI3 nutzen:
 * canvas < panel < elevated < hover, 1-dp-Rahmen statt Schatten.
 */
package com.codeforge.ui3

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Zugriff auf die UI3-Rollen: `CfColors.panel` usw. */
object CfColors {
    /** Arbeitsfläche (Editor, Hintergrund hinter Panels). */
    val canvas: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.cfCanvas

    /** Panels, Sheets, Kopfzeilen, Karten. */
    val panel: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.cfPanel

    /** Eingabefelder, Chips, aktives Segment. */
    val elevated: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.cfElevated

    /** Gedrückt/ausgewählt. */
    val hover: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.cfHover

    /** 1-dp-Rahmen und Trennlinien. */
    val border: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outlineVariant

    /** Haupttext. */
    val text: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface

    /** Metadaten, Platzhalter. */
    val textSecondary: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant

    /** Primäre Aktion (CodeForge-Indigo). */
    val brand: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary

    /** Entwickler-/Spec-Akzent (CodeForge-Cyan). */
    val blueprint: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.tertiary

    /** Fehler, roter Problem-Marker. */
    val error: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.error

    /** Erfolg / installiert. */
    val success: Color @Composable @ReadOnlyComposable get() = LocalCfStatusColors.current.success

    /** Sternbewertung. */
    val rating: Color @Composable @ReadOnlyComposable get() = LocalCfStatusColors.current.rating
}

// Dunkles Schema: Fläche dunkler als der Text. Hell: Panels sind die hellste Ebene, die Arbeitsfläche liegt darunter
// (UI3 #F5F5F5 unter #FFFFFF); dunkel ist es umgekehrt (#1E1E1E unter #2C2C2C).
private val ColorScheme.isDarkScheme: Boolean get() = surface.luminance() < onSurface.luminance()

/** UI3 bg/canvas. */
val ColorScheme.cfCanvas: Color get() = if (isDarkScheme) surfaceContainerLowest else surfaceContainer

/** UI3 bg/panel. */
val ColorScheme.cfPanel: Color get() = if (isDarkScheme) surfaceContainer else surfaceContainerLowest

/** UI3 bg/elevated. */
val ColorScheme.cfElevated: Color get() = surfaceContainerHigh

/** UI3 bg/hover. */
val ColorScheme.cfHover: Color get() = surfaceContainerHighest
