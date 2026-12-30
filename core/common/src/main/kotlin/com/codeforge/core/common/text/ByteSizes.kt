// Modul: :core:common
package com.codeforge.core.common.text

import java.util.Locale

/** Menschenlesbare Größenangaben mit Binär-Einheiten (1 KiB = 1024 B). */
object ByteSizes {

    private const val UNIT = 1024.0
    private val UNITS = listOf("B", "KiB", "MiB", "GiB", "TiB")

    /** `512 B`, `1.5 KiB`, `12.3 MiB`, `1.5 GiB` (eine Nachkommastelle, Dezimalzeichen nach [locale]). */
    fun format(bytes: Long, locale: Locale = Locale.getDefault()): String {
        var value = bytes.toDouble()
        var unit = 0
        while (kotlin.math.abs(value) >= UNIT && unit < UNITS.lastIndex) {
            value /= UNIT
            unit++
        }
        return if (unit == 0) "$bytes B" else String.format(locale, "%.1f %s", value, UNITS[unit])
    }

    /** Wie [format], aber für Angaben in KiB (z. B. `Installed-Size` von Debian-Paketen); `0` → leer. */
    fun formatKib(kib: Long, locale: Locale = Locale.getDefault()): String = when {
        kib <= 0L -> ""
        kib < UNIT -> "$kib KiB"
        else -> format(kib * UNIT.toLong(), locale)
    }
}
