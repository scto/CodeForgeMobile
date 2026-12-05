/**
 * Modul: :core:domain
 * @author Thomas Schmid
 */
package com.codeforge.core.domain.runtime

/** Zustand einer Gruppe in der Meldungsleiste. */
enum class SectionStatus { RUNNING, SUCCESS, FAILED, WARNING, DONE }

/** Alle Ausgabezeilen eines Vorgangs (Installation eines Werkzeugs, Plugin, Sprachserver) als aufklappbare Gruppe. */
data class OutputSection(
    val sourceId: Long,
    val title: String,
    val kind: IdeProgressKind,
    /** Zeilen, älteste zuerst. */
    val lines: List<OutputLine>,
    val status: SectionStatus,
    /** Fortschritt des laufenden Vorgangs in Prozent, sonst `null`. */
    val percent: Int?,
    /** Aktueller Schritt des laufenden Vorgangs. */
    val detail: String,
    val errors: Int,
    val warnings: Int,
) {
    /** Laufende Nummer der ersten Zeile (Reihenfolge, „neu seit“). */
    val firstSeq: Long get() = lines.firstOrNull()?.seq ?: 0L
}

/** Ganze Gruppe als Text (Kopieren, Teilen). */
fun OutputSection.asText(): String = lines.joinToString("\n") { it.text }

/** Gruppiert das Ausgabeprotokoll je Vorgang für die Meldungsleiste. Reine Funktion, testbar ohne Android. */
object OutputSections {

    /**
     * Gruppen in der Reihenfolge ihrer ersten Zeile. Nur App-Meldungen ([IdeProgressKind.isAppMessage]);
     * [running] liefert Fortschritt und Laufzustand.
     */
    fun group(lines: List<OutputLine>, running: List<IdeProgress>): List<OutputSection> {
        val active = running.associateBy { it.id }
        return lines.asSequence()
            .filter { it.kind.isAppMessage }
            .groupBy { it.sourceId }
            .map { (id, group) -> section(id, group, active[id]) }
            .sortedBy { it.firstSeq }
    }

    /** Ganze Gruppenliste als Text mit Überschrift je Gruppe. */
    fun asText(sections: List<OutputSection>): String =
        sections.joinToString("\n\n") { "## ${it.title}\n${it.asText()}" }

    private fun section(id: Long, lines: List<OutputLine>, progress: IdeProgress?): OutputSection {
        val errors = lines.count { it.level == OutputLevel.ERROR }
        val warnings = lines.count { it.level == OutputLevel.WARNING }
        val status = when {
            progress != null -> SectionStatus.RUNNING
            lines.last().level == OutputLevel.ERROR -> SectionStatus.FAILED
            lines.last().level == OutputLevel.SUCCESS -> SectionStatus.SUCCESS
            warnings > 0 -> SectionStatus.WARNING
            else -> SectionStatus.DONE
        }
        val first = lines.first()
        return OutputSection(
            sourceId = id,
            title = progress?.title ?: first.source,
            kind = first.kind,
            lines = lines,
            status = status,
            percent = progress?.percent,
            detail = progress?.detail.orEmpty(),
            errors = errors,
            warnings = warnings,
        )
    }
}
