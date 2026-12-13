// Modul: :libs:theme-kit
package com.codeforge.libs.theme_kit

import com.codeforge.libs.color_utilities.blend.Blend
import com.codeforge.libs.color_utilities.palettes.TonalPalette
import kotlinx.serialization.Serializable

/** Eingebaute Schriftfamilie von Compose (ohne Schriftdateien). */
@Serializable
enum class FontChoice(val composeName: String) {
    DEFAULT("Default"),
    SANS("SansSerif"),
    SERIF("Serif"),
    MONO("Monospace"),
    CURSIVE("Cursive"),
}

/**
 * Typografie: Schrift für Überschriften (display/headline/title) und Fließtext (body/label), Skalierung der
 * Material-Grundgrößen, Strichstärken und zusätzlicher Buchstabenabstand.
 */
@Serializable
data class TypographySpec(
    val headingFont: FontChoice = FontChoice.DEFAULT,
    val bodyFont: FontChoice = FontChoice.DEFAULT,
    val scale: Float = 1f,
    val headingWeight: Int = 400,
    val bodyWeight: Int = 400,
    val letterSpacing: Float = 0f,
) {
    /** Ob alles der Material-Vorgabe entspricht. */
    val isDefault: Boolean get() = this == TypographySpec()

    companion object {
        /** Erlaubte Strichstärken (wie `FontWeight.W100` … `W900`). */
        val WEIGHTS = (100..900 step 100).toList()

        /** Bereich der Skalierung. */
        val SCALE_RANGE = 0.85f..1.3f
    }
}

/** Ecken: abgerundet oder abgeschrägt. */
@Serializable
enum class CornerStyle { ROUNDED, CUT }

/** Eckenradien der Material-Formstufen in dp. */
@Serializable
data class ShapeSpec(
    val extraSmall: Int = 4,
    val small: Int = 8,
    val medium: Int = 12,
    val large: Int = 16,
    val extraLarge: Int = 28,
    val style: CornerStyle = CornerStyle.ROUNDED,
) {
    /** Werte als Liste (extraSmall … extraLarge). */
    val values: List<Int> get() = listOf(extraSmall, small, medium, large, extraLarge)

    companion object {
        /** Größter Radius in dp. */
        const val MAX_RADIUS = 48

        /** Namen der Stufen in `Shapes(…)`. */
        val NAMES = listOf("extraSmall", "small", "medium", "large", "extraLarge")
    }
}

/** Art eines Verlaufs. */
@Serializable
enum class GradientType { LINEAR, RADIAL, SWEEP }

/**
 * Benannter Verlauf. [colors] sind Rollen (`primary`, `tertiaryContainer` …), Namen eigener Farben oder `#RRGGBB`;
 * [angle] in Grad (nur linear, 0 = von links nach rechts, 90 = von oben nach unten).
 */
@Serializable
data class GradientSpec(
    val name: String,
    val colors: List<String>,
    val type: GradientType = GradientType.LINEAR,
    val angle: Int = 135,
)

/** Eigene Farbe (z. B. `success`); [harmonize] verschiebt den Farbton leicht zur Grundfarbe (wie Material). */
@Serializable
data class CustomColorSpec(val name: String, val hex: String, val harmonize: Boolean = true)

/** Optionen der erzeugten `Theme.kt`. */
@Serializable
data class CodegenOptions(
    val themeName: String = "AppTheme",
    val extensionName: String = "ExtendedTheme",
    val dynamicColor: Boolean = false,
    val typography: Boolean = true,
    val shapes: Boolean = true,
    val gradients: Boolean = true,
    val customColors: Boolean = true,
)

/** Vier Rollen einer eigenen Farbe (wie Material „custom color group“). */
data class CustomColorRoles(val color: Int, val onColor: Int, val container: Int, val onContainer: Int)

/** Berechnungen für Typografie, Formen, Verläufe und eigene Farben. Reine Logik. */
object ThemeDesign {

    private const val HALF = 0.5f
    private const val TONE_10 = 10
    private const val TONE_20 = 20
    private const val TONE_30 = 30
    private const val TONE_40 = 40
    private const val TONE_80 = 80
    private const val TONE_90 = 90
    private const val TONE_100 = 100

    private val IDENTIFIER = Regex("^[a-z][A-Za-z0-9]*$")
    private val TYPE_NAME = Regex("^[A-Z][A-Za-z0-9]*$")

    /** Vorgabe-Verläufe. */
    val DEFAULT_GRADIENTS = listOf(
        GradientSpec("brand", listOf("primary", "tertiary"), GradientType.LINEAR, 135),
        GradientSpec("surface", listOf("surface", "surfaceContainerHigh"), GradientType.LINEAR, 90),
    )

    /** Vorschläge für eigene Farben. */
    val SUGGESTED_COLORS = listOf(
        CustomColorSpec("success", "#14AE5C"),
        CustomColorSpec("warning", "#F59E0B"),
        CustomColorSpec("info", "#0EA5E9"),
    )

    /** Ersetzt in [shapes] die Stufe [index] (0 = extraSmall). */
    fun withRadius(shapes: ShapeSpec, index: Int, value: Int): ShapeSpec {
        val v = value.coerceIn(0, ShapeSpec.MAX_RADIUS)
        return when (index) {
            0 -> shapes.copy(extraSmall = v)
            1 -> shapes.copy(small = v)
            2 -> shapes.copy(medium = v)
            3 -> shapes.copy(large = v)
            else -> shapes.copy(extraLarge = v)
        }
    }

    /** Ob [name] ein gültiger Kotlin-Bezeichner in camelCase ist. */
    fun isIdentifier(name: String): Boolean = IDENTIFIER.matches(name)

    /** Ob [name] ein gültiger Typname (PascalCase) ist. */
    fun isTypeName(name: String): Boolean = TYPE_NAME.matches(name)

    /** Rollen einer eigenen Farbe für hell/dunkel; `null` bei ungültiger Farbe. */
    fun customRoles(color: CustomColorSpec, seed: Int, isDark: Boolean): CustomColorRoles? {
        val source = ColorHex.parse(color.hex) ?: return null
        val base = if (color.harmonize) Blend.harmonize(source, seed) else source
        val p = TonalPalette.fromInt(base)
        return if (isDark) {
            CustomColorRoles(p.tone(TONE_80), p.tone(TONE_20), p.tone(TONE_30), p.tone(TONE_90))
        } else {
            CustomColorRoles(p.tone(TONE_40), p.tone(TONE_100), p.tone(TONE_90), p.tone(TONE_10))
        }
    }

    /**
     * Farbe eines Verlaufseintrags: Rolle, eigene Farbe (`name`, `onName`, `nameContainer`, `onNameContainer`) oder Hex;
     * `null`, wenn unbekannt.
     */
    fun resolve(ref: String, roles: ColorRoles, spec: ThemeSpec): Int? {
        val role = ColorRole.entries.firstOrNull { it.key == ref }
        return when {
            role != null -> roles[role]
            ref.startsWith("#") -> ColorHex.parse(ref)
            else -> customValue(ref, roles.isDark, spec)
        }
    }

    private fun customValue(ref: String, isDark: Boolean, spec: ThemeSpec): Int? {
        val seed = ColorHex.parse(spec.seed) ?: return null
        return spec.customColors.firstNotNullOfOrNull { c ->
            customRoles(c, seed, isDark)?.let { r ->
                customRefs(c.name).zip(listOf(r.color, r.onColor, r.container, r.onContainer)).firstOrNull { it.first == ref }?.second
            }
        }
    }

    /** Namen der vier Rollen einer eigenen Farbe. */
    fun customRefs(name: String): List<String> {
        val cap = name.replaceFirstChar { it.uppercase() }
        return listOf(name, "on$cap", "${name}Container", "on${cap}Container")
    }

    /** Alle wählbaren Verlaufsfarben: Rollen und eigene Farben. */
    fun gradientChoices(spec: ThemeSpec): List<String> =
        ColorRole.entries.map { it.key } + spec.customColors.flatMap { customRefs(it.name) }

    /** Start- und Endpunkt (Anteile 0–1) eines linearen Verlaufs für [angle] Grad. */
    fun linearPoints(angle: Int): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val rad = Math.toRadians(angle.toDouble())
        val dx = (kotlin.math.cos(rad) / 2).toFloat()
        val dy = (kotlin.math.sin(rad) / 2).toFloat()
        return (HALF - dx to HALF - dy) to (HALF + dx to HALF + dy)
    }

}
