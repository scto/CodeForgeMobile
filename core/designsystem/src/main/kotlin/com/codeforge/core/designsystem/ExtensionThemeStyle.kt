// Modul: :core:designsystem
package com.codeforge.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.extension.ExtensionShapes
import com.codeforge.core.domain.extension.ExtensionTypography

/**
 * Wendet die Schrift eines Plugin-Farbschemas (Phase 4) auf [base] an: Faktor auf Größe und Zeilenhöhe,
 * Systemschrift-Familie, Strichstärke der Überschriften und Titel. `null` = [base] unverändert.
 */
fun Typography.withExtension(ext: ExtensionTypography?): Typography {
    if (ext == null) return this
    val family = ext.fontFamily?.let(::familyOf)
    val scale = ext.fontScale ?: 1f
    val heading = ext.headingWeight?.let(::FontWeight)
    fun TextStyle.adapt(isHeading: Boolean) = copy(
        fontFamily = family ?: fontFamily,
        fontSize = fontSize * scale,
        lineHeight = lineHeight * scale,
        fontWeight = if (isHeading && heading != null) heading else fontWeight,
    )
    return copy(
        displayLarge = displayLarge.adapt(true), displayMedium = displayMedium.adapt(true),
        displaySmall = displaySmall.adapt(true), headlineLarge = headlineLarge.adapt(true),
        headlineMedium = headlineMedium.adapt(true), headlineSmall = headlineSmall.adapt(true),
        titleLarge = titleLarge.adapt(true), titleMedium = titleMedium.adapt(true), titleSmall = titleSmall.adapt(true),
        bodyLarge = bodyLarge.adapt(false), bodyMedium = bodyMedium.adapt(false), bodySmall = bodySmall.adapt(false),
        labelLarge = labelLarge.adapt(false), labelMedium = labelMedium.adapt(false), labelSmall = labelSmall.adapt(false),
    )
}

/** Ersetzt die Radien aus [ext]; fehlende Stufen bleiben wie in [this]. */
fun Shapes.withExtension(ext: ExtensionShapes?): Shapes {
    if (ext == null) return this
    fun r(dp: Int?, current: androidx.compose.foundation.shape.CornerBasedShape) =
        dp?.let { RoundedCornerShape(it.dp) } ?: current
    return copy(
        extraSmall = r(ext.extraSmall, extraSmall),
        small = r(ext.small, small),
        medium = r(ext.medium, medium),
        large = r(ext.large, large),
        extraLarge = r(ext.extraLarge, extraLarge),
    )
}

private fun familyOf(name: String): FontFamily = when (name) {
    "serif" -> FontFamily.Serif
    "monospace" -> FontFamily.Monospace
    "sans-serif" -> FontFamily.SansSerif
    else -> FontFamily.Default
}
