/**
 * Modul: :libs:ui3-kit
 * @author Thomas Schmid
 *
 * Darstellungsdichte: „Kompakt“ (Figma UI3, Standard) oder „Standard“ (größere Schrift und Zeilen, wie Material 3
 * heute). Die App setzt sie aus der Einstellung Darstellung → Dichte; Bausteine lesen [LocalCfDensity].
 */
package com.codeforge.ui3

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Dichte der Oberfläche. */
enum class CfDensity(
    /** Mindesthöhe einer zweizeiligen Listenzeile. */
    val rowHeight: Dp,
    /** Höhe von Kopfzeilen. */
    val barHeight: Dp,
    /** Höhe des Suchfelds. */
    val searchHeight: Dp,
) {
    /** UI3: 56/48/40 dp. */
    COMPACT(rowHeight = 56.dp, barHeight = 48.dp, searchHeight = 40.dp),

    /** Größer für große Systemschrift oder Tablets mit Abstand: 64/56/48 dp. */
    STANDARD(rowHeight = 64.dp, barHeight = 56.dp, searchHeight = 48.dp),
}

/** Aktive Dichte; die App stellt sie in CodeForgeTheme bereit. */
val LocalCfDensity = staticCompositionLocalOf { CfDensity.COMPACT }
