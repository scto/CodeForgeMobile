// Modul: :libs:ui3-kit
package com.codeforge.ui3

/** Ein Tab mit optionalem Zähler. */
data class CfTab(
    /** Beschriftung. */
    val label: String,
    /** Zähler hinter der Beschriftung oder `null`. */
    val count: Int? = null,
)
