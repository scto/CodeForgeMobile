/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.runtime

/** Sprungziel einer Ausgabezeile. */
sealed interface OutputLink {
    /** Absoluter Pfad mit Zeile/Spalte (1-basiert). */
    data class FilePosition(val path: String, val line: Int, val column: Int = 1) : OutputLink

    /** Nur Dateiname und Zeile, z. B. aus einem Stacktrace (`at a.b.C.f(C.kt:42)`); Datei über den Projektindex suchen. */
    data class FileName(val name: String, val line: Int) : OutputLink
}

/**
 * Erkennt Sprungziele in Ausgabezeilen: Kotlin-Compiler (`e: file:///p/A.kt:12:5 …`, `w: /p/A.kt: (12, 5): …`),
 * javac/aapt (`/p/A.java:12: error: …`, `ERROR: /p/a.xml:12: …`), allgemein `/abs/pfad.ext:zeile[:spalte]` und
 * Stacktrace-Zeilen (`at …(Datei.kt:42)`).
 */
object OutputLinks {
    private val FILE_URI = Regex("""file://(/[^\s:]+\.\w+):(\d+)(?::(\d+))?""")
    private val KOTLIN_OLD = Regex("""(/[^\s:]+\.\w+): \((\d+), (\d+)\)""")
    private val ABSOLUTE = Regex("""(?<![\w/])(/[^\s:()]+\.\w+):(\d+)(?::(\d+))?""")
    private val STACK_FRAME = Regex("""\(([\w$.-]+\.(?:kt|java|kts)):(\d+)\)""")

    /** Erstes Sprungziel in [text] oder `null`. */
    fun parse(text: String): OutputLink? = sequenceOf(
        { FILE_URI.find(text)?.let(::position) },
        { KOTLIN_OLD.find(text)?.let { m -> OutputLink.FilePosition(m.groupValues[1], m.groupValues[2].toInt(), m.groupValues[3].toInt()) } },
        { ABSOLUTE.find(text)?.let(::position) },
        { STACK_FRAME.find(text)?.let { m -> OutputLink.FileName(m.groupValues[1], m.groupValues[2].toInt()) } },
    ).firstNotNullOfOrNull { it() }

    private fun position(m: MatchResult): OutputLink.FilePosition = OutputLink.FilePosition(
        path = m.groupValues[1],
        line = m.groupValues[2].toIntOrNull() ?: 1,
        column = m.groupValues.getOrNull(3)?.toIntOrNull() ?: 1,
    )
}
