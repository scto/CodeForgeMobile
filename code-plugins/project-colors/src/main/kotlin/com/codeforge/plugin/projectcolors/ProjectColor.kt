package com.codeforge.plugin.projectcolors

import org.json.JSONObject

/** Farbe eines Projekts mit Marke für die Statusleiste. */
enum class Swatch(val label: String, val mark: String) {
    RED("Rot", "\uD83D\uDFE5"),
    ORANGE("Orange", "\uD83D\uDFE7"),
    YELLOW("Gelb", "\uD83D\uDFE8"),
    GREEN("Grün", "\uD83D\uDFE9"),
    BLUE("Blau", "\uD83D\uDFE6"),
    PURPLE("Lila", "\uD83D\uDFEA"),
    BROWN("Braun", "\uD83D\uDFEB"),
    BLACK("Schwarz", "\u2B1B"),
    WHITE("Weiß", "\u2B1C"),
}

/** Inhalt von `.codeforge/project-color.json`. */
data class ProjectColor(val swatch: Swatch? = null, val scheme: String? = null)

/** Lesen und Schreiben von `.codeforge/project-color.json`. */
object ProjectColorFile {
    /** Pfad relativ zur Projektwurzel. */
    const val PATH = ".codeforge/project-color.json"

    /** Liest [json]; Unbekanntes wird ignoriert. */
    fun parse(json: String): ProjectColor = runCatching {
        val o = JSONObject(json)
        ProjectColor(
            swatch = o.optString("color").takeIf { it.isNotEmpty() }?.let { n -> Swatch.entries.firstOrNull { it.name.equals(n, true) } },
            scheme = o.optString("colorScheme").takeIf { it.isNotEmpty() },
        )
    }.getOrDefault(ProjectColor())

    /** Schreibt [c] als JSON. */
    fun format(c: ProjectColor): String = JSONObject().apply {
        c.swatch?.let { put("color", it.name.lowercase()) }
        c.scheme?.let { put("colorScheme", it) }
    }.toString(2) + "\n"

    /** Text für die Statusleiste. */
    fun status(c: ProjectColor, projectName: String): String? = c.swatch?.let { "${it.mark} $projectName" }
}
