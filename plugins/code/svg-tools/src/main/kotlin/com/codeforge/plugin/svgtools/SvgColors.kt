/**
 * Modul: :plugins:code:svg-tools
 *
 * Farben in SVG: lesen (#rgb, #rgba, #rrggbb, #rrggbbaa, rgb()/rgba(), CSS-Namen), alle verwendeten Farben auflisten
 * und eine Farbe überall ersetzen – in Attributen, `style="…"` und `<style>`-Regeln.
 */
package com.codeforge.plugin.svgtools

import java.util.Locale
import kotlin.math.roundToInt

/** Eine verwendete Farbe: [argb] normalisiert, [count] Vorkommen, [sample] wie sie zuerst im Quelltext steht. */
data class ColorUse(val argb: Int, val count: Int, val sample: String)

object SvgColors {
    private val COLOR_PROP = Regex(
        """\b(fill|stroke|stop-color|flood-color|lighting-color|color)(\s*=\s*["']\s*|\s*:\s*)(#[0-9a-fA-F]{3,8}\b|rgba?\([^)]*\)|[a-zA-Z]+)""",
    )
    private val RGB = Regex("""rgba?\(([^)]*)\)""")
    private val SKIP = setOf("none", "currentcolor", "inherit", "transparent", "url", "initial", "unset")

    // Häufige CSS-Farbnamen (Rest selten in SVG-Dateien).
    private val NAMED = mapOf(
        "black" to 0x000000, "white" to 0xFFFFFF, "red" to 0xFF0000, "green" to 0x008000, "blue" to 0x0000FF,
        "yellow" to 0xFFFF00, "orange" to 0xFFA500, "purple" to 0x800080, "gray" to 0x808080, "grey" to 0x808080,
        "silver" to 0xC0C0C0, "maroon" to 0x800000, "olive" to 0x808000, "lime" to 0x00FF00, "aqua" to 0x00FFFF,
        "cyan" to 0x00FFFF, "teal" to 0x008080, "navy" to 0x000080, "fuchsia" to 0xFF00FF, "magenta" to 0xFF00FF,
        "pink" to 0xFFC0CB, "brown" to 0xA52A2A, "gold" to 0xFFD700, "indigo" to 0x4B0082, "violet" to 0xEE82EE,
        "darkgray" to 0xA9A9A9, "darkgrey" to 0xA9A9A9, "lightgray" to 0xD3D3D3, "lightgrey" to 0xD3D3D3,
        "darkblue" to 0x00008B, "darkgreen" to 0x006400, "darkred" to 0x8B0000, "lightblue" to 0xADD8E6,
        "lightgreen" to 0x90EE90, "coral" to 0xFF7F50, "salmon" to 0xFA8072, "tomato" to 0xFF6347,
        "crimson" to 0xDC143C, "skyblue" to 0x87CEEB, "steelblue" to 0x4682B4, "royalblue" to 0x4169E1,
        "dodgerblue" to 0x1E90FF, "turquoise" to 0x40E0D0, "khaki" to 0xF0E68C, "beige" to 0xF5F5DC,
        "ivory" to 0xFFFFF0, "whitesmoke" to 0xF5F5F5, "gainsboro" to 0xDCDCDC, "slategray" to 0x708090,
        "orangered" to 0xFF4500, "chocolate" to 0xD2691E, "tan" to 0xD2B48C, "plum" to 0xDDA0DD,
    )

    /** Liest [raw] als ARGB; `null` für `none`, `url(#…)`, unbekannte Namen und kaputte Werte. */
    fun parse(raw: String): Int? {
        val value = raw.trim().lowercase(Locale.ROOT)
        return when {
            value.startsWith("#") -> hex(value.substring(1))
            value.startsWith("rgb") -> RGB.find(value)?.groupValues?.get(1)?.let(::rgb)
            else -> NAMED[value]?.let { OPAQUE or it }
        }
    }

    /** Alle Farben in [svg], häufigste zuerst. */
    fun list(svg: String): List<ColorUse> =
        matches(svg).groupBy { it.second }
            .map { (argb, hits) -> ColorUse(argb, hits.size, hits.first().first.value) }
            .sortedByDescending { it.count }

    /** Ersetzt jede Farbe gleich [from] durch [to]; die Deckkraft eines Vorkommens mit Alpha bleibt erhalten. */
    fun replace(svg: String, from: Int, to: Int): String {
        val hits = matches(svg).filter { it.second == from }
        if (hits.isEmpty()) return svg
        val out = StringBuilder(svg)
        hits.sortedByDescending { it.first.range.first }.forEach { (range, argb) ->
            val alpha = argb ushr ALPHA_SHIFT
            val color = (to and RGB_MASK) or (alpha shl ALPHA_SHIFT)
            out.replace(range.range.first, range.range.last + 1, toHex(color))
        }
        return out.toString()
    }

    /** `#RRGGBB`, bei Transparenz `#RRGGBBAA` (SVG-Schreibweise). */
    fun toHex(argb: Int): String {
        val rgb = String.format(Locale.ROOT, "#%06X", argb and RGB_MASK)
        val alpha = argb ushr ALPHA_SHIFT
        return if (alpha == FULL) rgb else rgb + String.format(Locale.ROOT, "%02X", alpha)
    }

    /** `#AARRGGBB` für Android (Vector Drawable). */
    fun toAndroid(argb: Int): String = String.format(Locale.ROOT, "#%08X", argb)

    private fun matches(svg: String): List<Pair<MatchGroup, Int>> = COLOR_PROP.findAll(svg).mapNotNull { m ->
        val group = m.groups[VALUE_GROUP] ?: return@mapNotNull null
        if (group.value.lowercase(Locale.ROOT) in SKIP) return@mapNotNull null
        parse(group.value)?.let { group to it }
    }.toList()

    private fun hex(digits: String): Int? {
        val full = when (digits.length) {
            SHORT, SHORT_ALPHA -> digits.map { "$it$it" }.joinToString("")
            LONG, LONG_ALPHA -> digits
            else -> return null
        }
        val value = full.toLongOrNull(HEX) ?: return null
        return if (full.length == LONG) OPAQUE or value.toInt() else {
            // #RRGGBBAA → ARGB
            val rgb = (value ushr BYTE).toInt() and RGB_MASK
            val alpha = (value and BYTE_MASK).toInt()
            (alpha shl ALPHA_SHIFT) or rgb
        }
    }

    private fun rgb(args: String): Int? {
        val parts = args.split(',', ' ', '/').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < RGB_PARTS) return null
        val channels = parts.take(RGB_PARTS).map { channel(it) ?: return null }
        val alpha = parts.getOrNull(RGB_PARTS)?.let(::alpha) ?: FULL
        return (alpha shl ALPHA_SHIFT) or (channels[0] shl RED_SHIFT) or (channels[1] shl BYTE) or channels[2]
    }

    private fun channel(value: String): Int? = if (value.endsWith("%")) {
        value.dropLast(1).toFloatOrNull()?.let { (it / PERCENT * FULL).roundToInt().coerceIn(0, FULL) }
    } else {
        value.toFloatOrNull()?.roundToInt()?.coerceIn(0, FULL)
    }

    private fun alpha(value: String): Int? = if (value.endsWith("%")) {
        value.dropLast(1).toFloatOrNull()?.let { (it / PERCENT * FULL).roundToInt().coerceIn(0, FULL) }
    } else {
        value.toFloatOrNull()?.let { (it * FULL).roundToInt().coerceIn(0, FULL) }
    }

    private const val VALUE_GROUP = 3
    private const val OPAQUE = -0x1000000
    private const val RGB_MASK = 0xFFFFFF
    private const val ALPHA_SHIFT = 24
    private const val RED_SHIFT = 16
    private const val BYTE = 8
    private const val BYTE_MASK = 0xFFL
    private const val FULL = 255
    private const val PERCENT = 100f
    private const val HEX = 16
    private const val SHORT = 3
    private const val SHORT_ALPHA = 4
    private const val LONG = 6
    private const val LONG_ALPHA = 8
    private const val RGB_PARTS = 3
}
