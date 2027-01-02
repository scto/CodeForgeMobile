// Modul: :feature:settings
package com.codeforge.feature.settings.outputlog

import androidx.compose.runtime.Immutable
import com.codeforge.core.domain.runtime.OutputPane
import com.codeforge.core.domain.runtime.OutputPaneSettings
import com.codeforge.core.domain.runtime.OutputTone
import com.codeforge.core.domain.runtime.OutputViewSettings

/** Schaltbare Eigenschaft eines Ausgabe-Reiters. */
enum class OutputOption { COLORS, DIM_GRADLE, COLORED_TAGS, LINE_NUMBERS, DATE, TIME, PROCESS_IDS, WRAP }

/** Welche Optionen ein Reiter hat und wie sie gelesen/gesetzt werden (reine Logik, ohne Android). */
object OutputOptions {
    /** Farbrollen, die sich zuweisen lassen (ohne NORMAL = Textfarbe des Themes bleibt wählbar über TEXT). */
    val TONES: List<OutputTone> = listOf(
        OutputTone.ERROR, OutputTone.WARNING, OutputTone.SUCCESS, OutputTone.TASK, OutputTone.HEADER, OutputTone.COMMAND,
        OutputTone.STEP, OutputTone.LINK, OutputTone.ACCENT, OutputTone.MUTED, OutputTone.NORMAL,
    )

    /** Optionen des Reiters [pane] in Anzeigereihenfolge. */
    fun available(pane: OutputPane): List<OutputOption> = when (pane) {
        OutputPane.BUILD -> listOf(
            OutputOption.COLORS, OutputOption.DIM_GRADLE, OutputOption.LINE_NUMBERS, OutputOption.DATE, OutputOption.TIME,
            OutputOption.WRAP,
        )
        OutputPane.LOGCAT -> listOf(
            OutputOption.COLORS, OutputOption.COLORED_TAGS, OutputOption.LINE_NUMBERS, OutputOption.DATE, OutputOption.TIME,
            OutputOption.PROCESS_IDS, OutputOption.WRAP,
        )
        OutputPane.PROBLEMS, OutputPane.TESTS -> listOf(OutputOption.COLORS, OutputOption.WRAP)
    }

    /** Wert von [option] in [settings]. */
    fun value(settings: OutputPaneSettings, option: OutputOption): Boolean = when (option) {
        OutputOption.COLORS -> settings.colors
        OutputOption.DIM_GRADLE -> settings.dimGradleDetails
        OutputOption.COLORED_TAGS -> settings.coloredTags
        OutputOption.LINE_NUMBERS -> settings.lineNumbers
        OutputOption.DATE -> settings.showDate
        OutputOption.TIME -> settings.showTime
        OutputOption.PROCESS_IDS -> settings.showProcessIds
        OutputOption.WRAP -> settings.wrapLines
    }

    /** [settings] mit [option] = [value]. */
    fun with(settings: OutputPaneSettings, option: OutputOption, value: Boolean): OutputPaneSettings = when (option) {
        OutputOption.COLORS -> settings.copy(colors = value)
        OutputOption.DIM_GRADLE -> settings.copy(dimGradleDetails = value)
        OutputOption.COLORED_TAGS -> settings.copy(coloredTags = value)
        OutputOption.LINE_NUMBERS -> settings.copy(lineNumbers = value)
        OutputOption.DATE -> settings.copy(showDate = value)
        OutputOption.TIME -> settings.copy(showTime = value)
        OutputOption.PROCESS_IDS -> settings.copy(showProcessIds = value)
        OutputOption.WRAP -> settings.copy(wrapLines = value)
    }

    /** Ob [option] nur mit eingeschalteten Farben wirkt (wird sonst ausgegraut). */
    fun needsColors(option: OutputOption): Boolean = option == OutputOption.DIM_GRADLE || option == OutputOption.COLORED_TAGS
}

/** UI-Zustand der Seite „Log-Ausgabe“. */
@Immutable
data class OutputLogState(
    val settings: OutputViewSettings = OutputViewSettings(),
    val pane: OutputPane = OutputPane.BUILD,
    /** Rolle, deren Farbauswahl gerade offen ist. */
    val editingTone: OutputTone? = null,
)

/** Aktionen der Seite „Log-Ausgabe“. */
sealed interface OutputLogEvent {
    /** Reiter wählen, dessen Optionen gezeigt werden. */
    data class SelectPane(val pane: OutputPane) : OutputLogEvent

    /** Option [option] des gewählten Reiters setzen. */
    data class SetOption(val option: OutputOption, val value: Boolean) : OutputLogEvent

    /** Farbauswahl für [tone] öffnen (`null` schließt sie). */
    data class EditTone(val tone: OutputTone?) : OutputLogEvent

    /** Eigene Farbe für [tone] setzen; `null` = Theme-Farbe. */
    data class SetToneColor(val tone: OutputTone, val argb: Long?) : OutputLogEvent

    /** Alle eigenen Farben entfernen. */
    data object ResetColors : OutputLogEvent
}
