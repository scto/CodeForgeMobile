/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.extension

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Schrift eines Farbschemas (Plugin-Basis-Plan, Phase 4). Alle Felder optional; `null` = Vorgabe der App.
 *
 * @property fontScale Faktor für Schriftgröße und Zeilenhöhe aller Stile, [ThemeStyleParser.SCALE]
 * @property fontFamily Schriftfamilie der Oberfläche, eine aus [ThemeStyleParser.FAMILIES]
 * @property headingWeight Strichstärke für Überschriften und Titel (100–900)
 */
data class ExtensionTypography(
    val fontScale: Float? = null,
    val fontFamily: String? = null,
    val headingWeight: Int? = null,
)

/**
 * Eckenradien eines Farbschemas in dp (Material-3-Stufen). `null` = Vorgabe der App (6/8/12/16/16).
 *
 * @property extraSmall Chips, Badges
 * @property small Buttons, Felder
 * @property medium Karten
 * @property large Sheets, Dialoge
 * @property extraLarge große Flächen
 */
data class ExtensionShapes(
    val extraSmall: Int? = null,
    val small: Int? = null,
    val medium: Int? = null,
    val large: Int? = null,
    val extraLarge: Int? = null,
)

/**
 * Liest `typography` und `shapes` aus einer Farbschema-Datei oder einem Beitrag. Ungültige oder fehlende Werte
 * fallen weg (das Schema bleibt nutzbar); ganz leere Angaben ergeben `null`.
 *
 * ```jsonc
 * "typography": { "fontScale": 1.1, "fontFamily": "serif", "headingWeight": 700 },
 * "shapes": { "extraSmall": 2, "small": 4, "medium": 6, "large": 8, "extraLarge": 12 }
 * ```
 */
object ThemeStyleParser {
    /** Erlaubte Schriftfamilien (Systemschriften, keine Downloads). */
    val FAMILIES: Set<String> = setOf("default", "sans-serif", "serif", "monospace")

    /** Erlaubter Schriftfaktor. */
    val SCALE: ClosedFloatingPointRange<Float> = 0.8f..1.4f

    /** Erlaubte Radien in dp. */
    val RADIUS: IntRange = 0..32

    private val WEIGHT = 100..900
    private val SHAPE_KEYS = listOf("extraSmall", "small", "medium", "large", "extraLarge")

    /** Schrift aus [obj] oder `null`. */
    fun typography(obj: JsonObject?): ExtensionTypography? {
        obj ?: return null
        val scale = (obj["fontScale"] as? JsonPrimitive)?.floatOrNull?.takeIf { it in SCALE }
        val family = (obj["fontFamily"] as? JsonPrimitive)?.contentOrNull?.lowercase()?.takeIf { it in FAMILIES }
        val weight = (obj["headingWeight"] as? JsonPrimitive)?.intOrNull?.takeIf { it in WEIGHT }
        return typography(scale, family, weight)
    }

    /** Schrift aus Einzelwerten (geprüft) oder `null`, wenn keiner gültig ist. */
    fun typography(fontScale: Float?, fontFamily: String?, headingWeight: Int?): ExtensionTypography? {
        val t = ExtensionTypography(
            fontScale?.takeIf { it in SCALE },
            fontFamily?.lowercase()?.takeIf { it in FAMILIES },
            headingWeight?.takeIf { it in WEIGHT },
        )
        return t.takeIf { it != ExtensionTypography() }
    }

    /** Radien aus [obj] oder `null`. */
    fun shapes(obj: JsonObject?): ExtensionShapes? {
        obj ?: return null
        val v = SHAPE_KEYS.map { (obj[it] as? JsonPrimitive)?.intOrNull }
        return shapes(v[0], v[1], v[2], v[3], v[4])
    }

    /** Radien aus Einzelwerten (geprüft) oder `null`, wenn keiner gültig ist. */
    fun shapes(extraSmall: Int?, small: Int?, medium: Int?, large: Int?, extraLarge: Int?): ExtensionShapes? {
        fun ok(v: Int?) = v?.takeIf { it in RADIUS }
        val s = ExtensionShapes(ok(extraSmall), ok(small), ok(medium), ok(large), ok(extraLarge))
        return s.takeIf { it != ExtensionShapes() }
    }
}
