// Modul: :app
package com.codeforge.app

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

/** Eintrag des ⋮-Menüs. */
@Immutable
data class OverflowAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)
