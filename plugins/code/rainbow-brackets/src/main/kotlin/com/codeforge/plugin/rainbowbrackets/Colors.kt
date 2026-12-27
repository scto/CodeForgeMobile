package com.codeforge.plugin.rainbowbrackets

/** Farbangaben aus Einstellungen: `#RRGGBB` oder `#AARRGGBB`, Liste durch Komma getrennt. */
internal object Colors {
    fun parse(value: String): Int? {
        val hex = value.trim().removePrefix("#")
        val v = hex.toLongOrNull(16) ?: return null
        return when (hex.length) {
            6 -> (0xFF000000 or v).toInt()
            8 -> v.toInt()
            else -> null
        }
    }

    fun list(value: String, fallback: List<Int>): List<Int> =
        value.split(',').mapNotNull { parse(it) }.ifEmpty { fallback }

    /** [rgb] mit Deckkraft [alpha] (0–255). */
    fun withAlpha(rgb: Int, alpha: Int): Int = (rgb and 0xFFFFFF) or (alpha.coerceIn(0, 255) shl 24)
}
