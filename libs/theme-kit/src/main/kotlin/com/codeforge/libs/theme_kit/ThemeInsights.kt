// Modul: :libs:theme-kit
package com.codeforge.libs.theme_kit

import com.codeforge.libs.color_utilities.hct.Hct
import com.codeforge.libs.color_utilities.palettes.TonalPalette
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Auswertungen für den Theme-Builder (nach dem Vorbild des MaterialKolor-Builders): HCT-Werte der Grundfarbe,
 * zufällige Grundfarben, Tonalpaletten und Kontrastpaare. Reine Logik ohne Android.
 */
object ThemeInsights {

    /** Hue (0–360), Chroma und Tone (0–100) einer Farbe. */
    data class HctValues(val hue: Int, val chroma: Int, val tone: Int)

    /** Eine Tonalpalette mit ihren Stufen (Ton → ARGB). */
    data class Palette(val key: String, val tones: List<Pair<Int, Int>>)

    /** Ein Kontrastpaar zweier Rollen mit Verhältnis und Stufe. */
    data class ContrastPair(val foreground: ColorRole, val background: ColorRole, val ratio: Double) {
        /** WCAG-Stufe für normalen Text: AAA ≥ 7, AA ≥ 4,5, „AA groß“ ≥ 3, sonst durchgefallen. */
        val level: ContrastLevel
            get() = when {
                ratio >= AAA -> ContrastLevel.AAA
                ratio >= AA -> ContrastLevel.AA
                ratio >= AA_LARGE -> ContrastLevel.AA_LARGE
                else -> ContrastLevel.FAIL
            }
    }

    /** WCAG-Stufen. */
    enum class ContrastLevel { AAA, AA, AA_LARGE, FAIL }

    /** Tonstufen wie im Material Theme Builder. */
    val TONES = listOf(0, 10, 20, 30, 40, 50, 60, 70, 80, 90, 95, 98, 99, 100)

    private const val AAA = 7.0
    private const val AA = 4.5
    private const val AA_LARGE = 3.0
    private const val CALMER_DELTA = 12.0

    private val PAIRS = listOf(
        ColorRole.ON_PRIMARY to ColorRole.PRIMARY,
        ColorRole.ON_PRIMARY_CONTAINER to ColorRole.PRIMARY_CONTAINER,
        ColorRole.ON_SECONDARY to ColorRole.SECONDARY,
        ColorRole.ON_SECONDARY_CONTAINER to ColorRole.SECONDARY_CONTAINER,
        ColorRole.ON_TERTIARY to ColorRole.TERTIARY,
        ColorRole.ON_TERTIARY_CONTAINER to ColorRole.TERTIARY_CONTAINER,
        ColorRole.ON_ERROR to ColorRole.ERROR,
        ColorRole.ON_ERROR_CONTAINER to ColorRole.ERROR_CONTAINER,
        ColorRole.ON_SURFACE to ColorRole.SURFACE,
        ColorRole.ON_SURFACE_VARIANT to ColorRole.SURFACE_VARIANT,
        ColorRole.PRIMARY to ColorRole.SURFACE,
        ColorRole.OUTLINE to ColorRole.SURFACE,
        ColorRole.INVERSE_ON_SURFACE to ColorRole.INVERSE_SURFACE,
    )

    /** HCT-Werte der Farbe `#RRGGBB`; `null`, wenn ungültig. */
    fun hct(hex: String): HctValues? = ColorHex.parse(hex)?.let { argb ->
        val h = Hct.fromInt(argb)
        HctValues(h.hue.roundToInt() % 360, h.chroma.roundToInt(), h.tone.roundToInt())
    }

    /**
     * `true`, wenn die Primärfarbe deutlich ruhiger (weniger bunt) als die Grundfarbe ist – so wie bei Tonal Spot
     * oder Neutral. Dann zeigt der Builder einen Hinweis („Primär ist eine ruhigere Variante deiner Grundfarbe“).
     */
    fun primaryIsCalmer(spec: ThemeSpec, light: ColorRoles): Boolean {
        val seed = ColorHex.parse(spec.seed) ?: return false
        val seedChroma = Hct.fromInt(seed).chroma
        val primaryChroma = Hct.fromInt(light[ColorRole.PRIMARY]).chroma
        return seedChroma - primaryChroma > CALMER_DELTA
    }


    /** Zufällige, gut nutzbare Grundfarbe (Chroma 36–80, Tone 40–65). */
    fun randomSeed(random: Random = Random.Default): String {
        val hct = Hct.from(random.nextDouble(0.0, 360.0), random.nextDouble(36.0, 80.0), random.nextDouble(40.0, 65.0))
        return ColorHex.format(hct.toInt())
    }

    /** Die sechs Tonalpaletten des Schemas (hell). */
    fun palettes(spec: ThemeSpec): List<Palette> {
        val s = ThemeEngine.scheme(spec, isDark = false)
        fun tones(p: TonalPalette) = TONES.map { it to p.tone(it) }
        return listOf(
            Palette("primary", tones(s.primaryPalette)),
            Palette("secondary", tones(s.secondaryPalette)),
            Palette("tertiary", tones(s.tertiaryPalette)),
            Palette("neutral", tones(s.neutralPalette)),
            Palette("neutralVariant", tones(s.neutralVariantPalette)),
            Palette("error", tones(s.errorPalette)),
        )
    }

    /** Die wichtigsten Text-/Flächenpaare des Schemas mit Kontrastverhältnis. */
    fun contrastPairs(roles: ColorRoles): List<ContrastPair> = PAIRS.map { (fg, bg) ->
        ContrastPair(fg, bg, ThemeEngine.contrastRatio(roles[fg], roles[bg]))
    }

    /** Kontrast Primär auf Fläche (für die Kurzanzeige „4.5:1 AA“). */
    fun headlineContrast(roles: ColorRoles): ContrastPair =
        ContrastPair(ColorRole.ON_PRIMARY, ColorRole.PRIMARY, ThemeEngine.contrastRatio(roles[ColorRole.ON_PRIMARY], roles[ColorRole.PRIMARY]))

    /** Vier Musterfarben eines Stils (Primär-, Sekundär-, Tertiär-Container und Fläche) für die Stil-Auswahl. */
    fun styleSwatches(spec: ThemeSpec, style: ThemeStyle): List<Int> {
        val r = ThemeEngine.roles(spec.copy(style = style), isDark = false)
        return listOf(ColorRole.PRIMARY, ColorRole.SECONDARY_CONTAINER, ColorRole.TERTIARY, ColorRole.SURFACE_VARIANT).map { r[it] }
    }
}
