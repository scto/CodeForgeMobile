/**
 * Modul: :code-plugins:conventional-commits
 *
 * Commit-Nachricht nach https://www.conventionalcommits.org/de/v1.0.0/ bauen und prüfen (CommitMessageTest).
 */
package com.codeforge.plugin.conventionalcommits

/** Angaben des Formulars. */
data class CommitForm(
    val type: String = "feat",
    val scope: String = "",
    val breaking: Boolean = false,
    val summary: String = "",
    val body: String = "",
    val breakingText: String = "",
    val footer: String = "",
)

object CommitMessage {
    /** Typen mit Kurzbeschreibung. */
    val TYPES = listOf(
        "feat" to "Neue Funktion",
        "fix" to "Fehlerbehebung",
        "docs" to "Dokumentation",
        "style" to "Formatierung",
        "refactor" to "Umbau ohne Verhaltensänderung",
        "perf" to "Geschwindigkeit",
        "test" to "Tests",
        "build" to "Build/Abhängigkeiten",
        "ci" to "CI",
        "chore" to "Sonstiges",
        "revert" to "Zurücknehmen",
    )
    const val MAX_HEADER = 72
    private val SCOPE = Regex("^[A-Za-z0-9._/-]+$")

    /** Kopfzeile: `typ(bereich)!: zusammenfassung`. */
    fun header(f: CommitForm): String {
        val scope = f.scope.trim().takeIf { it.isNotEmpty() }?.let { "($it)" }.orEmpty()
        return "${f.type}$scope${if (f.breaking) "!" else ""}: ${f.summary.trim()}"
    }

    /** Ganze Nachricht mit Leerzeilen zwischen Kopf, Text und Fußzeilen. */
    fun build(f: CommitForm): String {
        val footers = buildList {
            if (f.breaking && f.breakingText.isNotBlank()) add("BREAKING CHANGE: ${f.breakingText.trim()}")
            f.footer.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach(::add)
        }
        return listOf(header(f), f.body.trim(), footers.joinToString("\n"))
            .filter { it.isNotEmpty() }
            .joinToString("\n\n") + "\n"
    }

    /** Probleme (leer = in Ordnung). */
    fun problems(f: CommitForm): List<String> = buildList {
        if (f.summary.isBlank()) add("Zusammenfassung fehlt")
        if (f.summary.trim().endsWith(".")) add("Zusammenfassung ohne Punkt am Ende")
        if (f.scope.isNotBlank() && !SCOPE.matches(f.scope.trim())) add("Bereich nur aus Buchstaben, Ziffern, . _ / -")
        if (header(f).length > MAX_HEADER) add("Kopfzeile länger als $MAX_HEADER Zeichen (${header(f).length})")
        if (f.summary.isNotBlank() && f.summary.trim().first().isUpperCase()) add("Hinweis: üblich ist ein kleiner Anfangsbuchstabe")
    }

    /** Blockierende Probleme (Hinweise ausgenommen). */
    fun blocking(f: CommitForm): List<String> = problems(f).filterNot { it.startsWith("Hinweis") }
}
