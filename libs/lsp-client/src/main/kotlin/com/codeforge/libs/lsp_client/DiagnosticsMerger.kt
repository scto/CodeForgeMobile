/**
 * Modul: :libs:lsp-client
 * @author Thomas Schmid
 */
package com.codeforge.libs.lsp_client

import com.codeforge.core.domain.model.DiagnosticSeverity
import com.codeforge.core.domain.model.LspDiagnostic

/**
 * Führt die Diagnosen mehrerer Sprachserver für eine Datei zusammen (z. B. kmp-lsp + kotlin-language-server,
 * jdtls + Java-Server). Ein zusätzlicher Server kennt oft den Android-/Gradle-Classpath nicht und meldet dann
 * massenhaft „unresolved reference“ / „cannot be resolved“ / „cannot find symbol“, obwohl der Hauptserver den Code
 * versteht. Regeln:
 *
 * - Der **Hauptserver** (erste Liste) wird vollständig übernommen.
 * - Von **zusätzlichen** Servern werden Auflösungsfehler nur übernommen, wenn der Hauptserver in derselben Zeile
 *   ebenfalls einen Fehler meldet; alle anderen Meldungen bleiben (z. B. Stil-/Lint-Hinweise).
 * - Doppelte Meldungen (gleicher Bereich, gleiche Schwere, gleicher Text) erscheinen nur einmal.
 * - Hat der Hauptserver für die Datei noch nichts gemeldet ([primaryReported] = false, z. B. Projekt-Import läuft),
 *   werden Auflösungsfehler der zusätzlichen Server ebenfalls zurückgehalten.
 */
object DiagnosticsMerger {

    private val UNRESOLVED = listOf(
        "unresolved reference", "cannot be resolved", "cannot find symbol", "unresolved_reference",
        "cannot access class", "is not defined", "unknown symbol", "cannot resolve",
    )

    /** Ob [d] ein Auflösungsfehler ist (typisch für fehlenden Classpath). */
    fun isUnresolved(d: LspDiagnostic): Boolean = d.message.lowercase().let { m -> UNRESOLVED.any { it in m } }

    /** [perServer]: Diagnosen je Server, Hauptserver zuerst. */
    fun merge(perServer: List<List<LspDiagnostic>>, primaryReported: Boolean = true): List<LspDiagnostic> {
        if (perServer.isEmpty()) return emptyList()
        val primary = perServer.first()
        if (perServer.size == 1) return primary
        val primaryErrorLines = primary.filter { it.severity == DiagnosticSeverity.ERROR }.map { it.range.start.line }.toSet()
        val result = LinkedHashMap<Triple<Any, DiagnosticSeverity, String>, LspDiagnostic>()
        primary.forEach { result.putIfAbsent(key(it), it) }
        perServer.drop(1).flatten().forEach { d ->
            val suppressed = isUnresolved(d) && (!primaryReported || d.range.start.line !in primaryErrorLines)
            if (!suppressed) result.putIfAbsent(key(d), d)
        }
        return result.values.toList()
    }

    private fun key(d: LspDiagnostic) = Triple<Any, DiagnosticSeverity, String>(d.range, d.severity, d.message.trim().lowercase())
}
