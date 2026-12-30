// Modul: :core:common
package com.codeforge.core.common.text

/** Quoting für POSIX-Shells (`sh`, `bash`), damit Pfade und Argumente unverändert ankommen. */
object Shell {

    private val SAFE = Regex("[A-Za-z0-9_./:@=+%,-]+")

    /** Setzt [s] immer in einfache Anführungszeichen (`it's` → `'it'\''s'`). */
    fun quote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    /** Wie [quote], lässt aber unkritische Argumente (Buchstaben, Ziffern, `_./:@=+%,-`) unverändert. */
    fun quoteIfNeeded(s: String): String = if (s.isNotEmpty() && SAFE.matches(s)) s else quote(s)

    /** Baut eine Befehlszeile aus [args] (jedes Argument nach [quoteIfNeeded]). */
    fun join(args: List<String>): String = args.joinToString(" ", transform = ::quoteIfNeeded)
}
