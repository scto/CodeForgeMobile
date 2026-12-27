// Modul: :libs:theme-kit
package com.codeforge.libs.theme_kit

import com.codeforge.libs.color_utilities.contrast.Contrast
import com.codeforge.libs.color_utilities.dynamiccolor.ColorSpec
import com.codeforge.libs.color_utilities.dynamiccolor.ColorSpecs
import com.codeforge.libs.color_utilities.dynamiccolor.DynamicScheme
import com.codeforge.libs.color_utilities.hct.Hct
import com.codeforge.libs.color_utilities.palettes.TonalPalette
import com.codeforge.libs.color_utilities.scheme.SchemeCmf
import com.codeforge.libs.color_utilities.utils.ColorUtils

/** Alle Farbrollen eines Schemas als ARGB, in der Reihenfolge von [ColorRole]. */
data class ColorRoles(val isDark: Boolean, val values: Map<ColorRole, Int>) {
    /** ARGB-Wert der Rolle. */
    operator fun get(role: ColorRole): Int = values.getValue(role)

    /** Rollen-Schlüssel → `#RRGGBB` (Format der Plugin-Farbschemata). */
    fun toHexMap(): Map<String, String> = ColorRole.entries.associate { it.key to ColorHex.format(get(it)) }
}

/** Erzeugt Material-3-Farbschemata aus einer [ThemeSpec] mit Googles material-color-utilities. */
object ThemeEngine {

    private const val BLACK = 0xFF000000.toInt()
    private const val ALPHA = 0xFF000000.toInt()
    private const val CHANNEL = 0xFF
    private const val RED = 16
    private const val GREEN = 8
    private const val AMOLED_LOW = 0.45f
    private const val AMOLED_MID = 0.6f
    private const val AMOLED_HIGH = 0.75f

    /** Spezifikation der Farbbibliothek für eine [ThemeSpec] (CMF verlangt 2026). */
    fun specVersionOf(spec: ThemeSpec): ColorSpec.SpecVersion = when {
        spec.style == ThemeStyle.CMF -> ColorSpec.SpecVersion.SPEC_2026
        spec.specVersion == ThemeSpecVersion.SPEC_2025 -> ColorSpec.SpecVersion.SPEC_2025
        else -> ColorSpec.SpecVersion.SPEC_2021
    }

    /** Schema für hell oder dunkel. Ungültige Grundfarbe → CodeForge-Indigo. */
    fun scheme(spec: ThemeSpec, isDark: Boolean): DynamicScheme {
        val sourceArgb = ColorHex.parse(spec.seed) ?: ColorHex.parse(ThemeSpec.CODEFORGE_SEED)!!
        val source = Hct.fromInt(sourceArgb)
        val variant = spec.style.variant
        val level = spec.contrast.level
        val version = specVersionOf(spec)
        val platform = DynamicScheme.DEFAULT_PLATFORM
        // CMF hat eigene Paletten (SchemeCmf); alle anderen Stile kommen aus der ColorSpec.
        val base: DynamicScheme? = if (spec.style == ThemeStyle.CMF) SchemeCmf(listOf(source), isDark, level, version, platform) else null
        val colorSpec = ColorSpecs.get(version)
        fun palette(override: String?, derived: () -> TonalPalette): TonalPalette =
            ColorHex.parse(override)?.let { TonalPalette.fromInt(it) } ?: derived()
        return DynamicScheme(
            sourceColorHct = source,
            variant = variant,
            isDark = isDark,
            contrastLevel = level,
            platform = platform,
            specVersion = version,
            primaryPalette = base?.primaryPalette ?: colorSpec.getPrimaryPalette(variant, source, isDark, platform, level),
            secondaryPalette = palette(spec.secondary) {
                base?.secondaryPalette ?: colorSpec.getSecondaryPalette(variant, source, isDark, platform, level)
            },
            tertiaryPalette = palette(spec.tertiary) {
                base?.tertiaryPalette ?: colorSpec.getTertiaryPalette(variant, source, isDark, platform, level)
            },
            neutralPalette = palette(spec.neutral) {
                base?.neutralPalette ?: colorSpec.getNeutralPalette(variant, source, isDark, platform, level)
            },
            neutralVariantPalette = palette(spec.neutralVariant ?: spec.neutral) {
                base?.neutralVariantPalette ?: colorSpec.getNeutralVariantPalette(variant, source, isDark, platform, level)
            },
            errorPalette = palette(spec.error) {
                base?.errorPalette ?: colorSpec.getErrorPalette(variant, source, isDark, platform, level)
            },
        )
    }

    /** Alle 36 Rollen für hell oder dunkel. */
    fun roles(spec: ThemeSpec, isDark: Boolean): ColorRoles {
        val s = scheme(spec, isDark)
        val values = ColorRole.entries.associateWith { it.read(s) }
        return ColorRoles(isDark, if (isDark && spec.amoled) amoled(values) else values)
    }

    /** OLED-Schwarz: Hintergrund und tiefste Flächen schwarz, Container-Stufen dicht darüber (Farbstich bleibt). */
    fun amoled(values: Map<ColorRole, Int>): Map<ColorRole, Int> = values + mapOf(
        ColorRole.BACKGROUND to BLACK,
        ColorRole.SURFACE to BLACK,
        ColorRole.SURFACE_DIM to BLACK,
        ColorRole.SURFACE_CONTAINER_LOWEST to BLACK,
        ColorRole.SURFACE_CONTAINER_LOW to darken(values.getValue(ColorRole.SURFACE_CONTAINER_LOW), AMOLED_LOW),
        ColorRole.SURFACE_CONTAINER to darken(values.getValue(ColorRole.SURFACE_CONTAINER), AMOLED_MID),
        ColorRole.SURFACE_CONTAINER_HIGH to darken(values.getValue(ColorRole.SURFACE_CONTAINER_HIGH), AMOLED_HIGH),
    )

    // Farbe Richtung Schwarz mischen (Anteil [keep] der Farbe bleibt).
    private fun darken(argb: Int, keep: Float): Int {
        fun ch(shift: Int) = (((argb shr shift) and CHANNEL) * keep).toInt().coerceIn(0, CHANNEL) shl shift
        return (argb and ALPHA) or ch(RED) or ch(GREEN) or ch(0)
    }

    /** Kontrastverhältnis zweier Farben (1 bis 21; 4,5 = WCAG AA für Text). */
    fun contrastRatio(foreground: Int, background: Int): Double =
        Contrast.ratioOfTones(ColorUtils.lstarFromArgb(foreground), ColorUtils.lstarFromArgb(background))
}
