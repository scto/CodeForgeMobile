/**
 * Modul: :libs:ui3-kit
 * @author Thomas Schmid
 *
 * Figma-UI3-Tokens für CodeForgeMobile: Abstände, Radien, Größen und die zwei Statusfarben, die Material 3 nicht
 * kennt. Die Flächen- und Akzentfarben kommen weiter aus dem aktiven ColorScheme (CodeForge-Indigo/Cyan, Nutzer-
 * und Extension-Themes) – siehe [CfColors].
 */
package com.codeforge.ui3

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Abstands-Skala (UI3: 4, 8, 12, 16, 20, 24) plus die zwei Sonderwerte für Chips und Karten. */
object CfSpace {
    /** 4 dp – Icon zu Text, enge Stapel. */
    val Xs: Dp = 4.dp

    /** 8 dp – Standard-Gap in Zeilen. */
    val S: Dp = 8.dp

    /** 12 dp – Gap zwischen Karten, Innenabstand kompakter Zeilen. */
    val M: Dp = 12.dp

    /** 16 dp – Seitenrand, Innenabstand von Panels und Kopfzeilen. */
    val L: Dp = 16.dp

    /** 20 dp – Abstand zwischen Abschnitten. */
    val Xl: Dp = 20.dp

    /** 24 dp – große Abschnitte, Dialog-Ränder. */
    val Xxl: Dp = 24.dp

    /** 6 dp – Gap zwischen Filter-Chips. */
    val ChipGap: Dp = 6.dp

    /** 14 dp – Innenabstand von Karten. */
    val CardPadding: Dp = 14.dp
}

/** Eckenradien (UI3). */
object CfRadius {
    /** 6 dp – Chips, Badges. */
    val Chip: Dp = 6.dp

    /** 8 dp – Buttons, Eingabefelder, kleine Symbolkacheln. */
    val Control: Dp = 8.dp

    /** 12 dp – Karten, App-Symbole. */
    val Card: Dp = 12.dp

    /** 16 dp – Sheets, Dialoge. */
    val Modal: Dp = 16.dp
}

/** Feste Größen der kompakten UI3-Darstellung. */
object CfSize {
    /** 1 dp – Rahmen und Trennlinien. */
    val Hairline: Dp = 1.dp

    /** 32 dp – sichtbare Höhe kompakter Buttons, Suchfelder und Segmente (Touch-Ziel bleibt 48 dp). */
    val Control: Dp = 32.dp

    /** 40 dp – Suchfeld auf Telefonen. */
    val Search: Dp = 40.dp

    /** 48 dp – Kopfzeilen und Touch-Ziele. */
    val Bar: Dp = 48.dp

    /** 56 dp – Listenzeile mit zwei Textzeilen. */
    val Row: Dp = 56.dp

    /** 32 dp – Symbolkachel in kompakten Zeilen. */
    val TileSmall: Dp = 32.dp

    /** 48 dp – App-Symbol in Karten. */
    val Tile: Dp = 48.dp
}

/** Statusfarben, die Material 3 nicht abdeckt (in Hell und Dunkel gleich). */
@Immutable
data class CfStatusColors(
    /** Installiert, aktiv, Build ok. */
    val success: Color = Color(0xFF14AE5C),
    /** Sternbewertung, Hinweise. */
    val rating: Color = Color(0xFFFFCD29),
)

/** Statusfarben im Baum; CodeForgeTheme stellt sie bereit. */
val LocalCfStatusColors = staticCompositionLocalOf { CfStatusColors() }
