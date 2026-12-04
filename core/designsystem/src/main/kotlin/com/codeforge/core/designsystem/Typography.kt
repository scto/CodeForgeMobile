// Modul: :core:designsystem
package com.codeforge.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.codeforge.ui3.CfDensity

// UI3-Hierarchie (18/15/13/12/11) auf die M3-Slots verteilt; Telefon-tauglich nie unter 11 sp.
private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.em,
)

/** Typografie im Figma-UI3-Stil (Dichte „Kompakt“, Standard der App). */
val CodeForgeTypography = Typography(
    displayLarge = style(40, 48, FontWeight.Bold, -0.02),
    displayMedium = style(32, 40, FontWeight.Bold, -0.02),
    displaySmall = style(26, 32, FontWeight.Bold, -0.02),
    headlineLarge = style(24, 30, FontWeight.Bold, -0.02),
    headlineMedium = style(20, 26, FontWeight.Bold, -0.02),
    headlineSmall = style(18, 24, FontWeight.Bold, -0.02),
    titleLarge = style(18, 24, FontWeight.Bold, -0.02),
    titleMedium = style(15, 20, FontWeight.SemiBold, -0.01),
    titleSmall = style(13, 18, FontWeight.SemiBold, -0.01),
    bodyLarge = style(15, 22, FontWeight.Normal),
    bodyMedium = style(13, 19, FontWeight.Normal),
    bodySmall = style(12, 17, FontWeight.Normal),
    labelLarge = style(13, 18, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.Medium, 0.01),
    labelSmall = style(11, 14, FontWeight.Medium, 0.01),
)

/** Dichte „Standard“: Größen wie Material 3 (bisheriges Aussehen), aber mit den UI3-Gewichten. */
val CodeForgeTypographyStandard = Typography(
    titleLarge = style(22, 28, FontWeight.Bold, -0.01),
    titleMedium = style(16, 24, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.Medium),
    labelSmall = style(11, 16, FontWeight.Medium),
)

/** Typografie zur [density]. */
fun codeForgeTypography(density: CfDensity): Typography = when (density) {
    CfDensity.COMPACT -> CodeForgeTypography
    CfDensity.STANDARD -> CodeForgeTypographyStandard
}
