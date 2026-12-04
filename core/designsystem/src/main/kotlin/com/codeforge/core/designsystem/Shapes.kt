// Modul: :core:designsystem
package com.codeforge.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import com.codeforge.ui3.CfRadius

/**
 * UI3-Radien als Material-3-Shapes: Chips 6, Buttons/Felder 8, Karten 12, Sheets/Dialoge 16.
 * Alle M3-Komponenten (Card, Button, TextField, Dialog, BottomSheet) übernehmen sie ohne Code-Änderung.
 */
val CodeForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(CfRadius.Chip),
    small = RoundedCornerShape(CfRadius.Control),
    medium = RoundedCornerShape(CfRadius.Card),
    large = RoundedCornerShape(CfRadius.Modal),
    extraLarge = RoundedCornerShape(CfRadius.Modal),
)
