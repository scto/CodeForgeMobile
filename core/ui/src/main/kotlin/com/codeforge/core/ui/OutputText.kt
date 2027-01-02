// Modul: :core:ui
package com.codeforge.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.codeforge.core.domain.runtime.HighlightedLine
import com.codeforge.core.domain.runtime.LogTagColors
import com.codeforge.core.domain.runtime.OutputPane
import com.codeforge.core.domain.runtime.OutputPaneSettings
import com.codeforge.core.domain.runtime.OutputViewSettings
import com.codeforge.core.domain.runtime.pane
import com.codeforge.core.domain.runtime.OutputHighlighter
import com.codeforge.core.domain.runtime.OutputLevel
import com.codeforge.core.domain.runtime.OutputTone
import com.codeforge.core.domain.runtime.ToneSpan
import com.codeforge.ui3.CfColors

/** Darstellung der Ausgabe-Reiter (Einstellungen → Build & Ausführen → Log-Ausgabe); gesetzt in der App-Wurzel. */
val LocalOutputViewSettings = compositionLocalOf { OutputViewSettings() }

/** Einstellungen des Ausgabe-Reiters [pane]. */
@Composable
@ReadOnlyComposable
fun outputPaneSettings(pane: OutputPane): OutputPaneSettings = LocalOutputViewSettings.current.pane(pane)

/**
 * Farben der Ausgabe-Rollen: Theme-Farben, überschrieben durch eigene Farben aus den Einstellungen. Mit [pane] und
 * ausgeschalteten Farben dieses Reiters bekommen alle Rollen die Textfarbe. Einmal je Komposition holen und an
 * [appendHighlighted] geben.
 */
@Composable
@ReadOnlyComposable
fun outputToneColors(pane: OutputPane? = null): Map<OutputTone, Color> {
    if (pane != null && !outputPaneSettings(pane).colors) {
        val text = CfColors.text
        return OutputTone.entries.associateWith { text }
    }
    return OutputTone.entries.associateWith { outputToneColor(it) }
}

/** Farbe einer Ausgabe-Rolle (Build-Ausgabe, Logcat, Tests, Probleme, App-Meldungen), eigene Farbe zuerst. */
@Composable
@ReadOnlyComposable
fun outputToneColor(tone: OutputTone): Color =
    LocalOutputViewSettings.current.toneColors[tone]?.let { Color(it.toInt()) } ?: themeToneColor(tone)

/** Theme-Farbe einer Ausgabe-Rolle ohne eigene Farben (Vorgabe in den Einstellungen). */
@Composable
@ReadOnlyComposable
fun themeToneColor(tone: OutputTone): Color = when (tone) {
    OutputTone.ERROR -> CfColors.error
    OutputTone.WARNING -> CfColors.rating
    OutputTone.SUCCESS -> CfColors.success
    OutputTone.HEADER, OutputTone.TASK, OutputTone.COMMAND, OutputTone.ACCENT -> CfColors.brand
    OutputTone.STEP, OutputTone.LINK -> CfColors.blueprint
    OutputTone.MUTED -> CfColors.textSecondary
    OutputTone.NORMAL -> CfColors.text
}

/** [color] oder, wenn der Reiter [pane] ohne Farben eingestellt ist, die Textfarbe (Status-Symbole, Abzeichen). */
@Composable
@ReadOnlyComposable
fun paneColor(pane: OutputPane, color: Color): Color = if (outputPaneSettings(pane).colors) color else CfColors.text

/**
 * Feste Farbe für den Logcat-Tag [tag] (gleicher Tag = gleiche Farbe). Kräftige Mitteltöne wie bei Terminal-Farben,
 * lesbar auf hellem und dunklem Grund; bewusst keine Theme-Farben, damit sich viele Tags unterscheiden.
 */
fun logTagColor(tag: String): Color = LOG_TAG_PALETTE[LogTagColors.slot(tag, LOG_TAG_PALETTE.size)]

/** Auswahl für eigene Farben in den Einstellungen (dieselben Töne wie die Tag-Farben plus Rot und Gelb). */
val OUTPUT_COLOR_CHOICES: List<Long> = listOf(
    0xFFEF5350, 0xFFFFA726, 0xFFFFEE58, 0xFF66BB6A, 0xFF26A69A, 0xFF26C6DA,
    0xFF42A5F5, 0xFF7E57C2, 0xFFAB47BC, 0xFFEC407A, 0xFF8D6E63, 0xFFBDBDBD,
)

private val LOG_TAG_PALETTE = listOf(
    Color(0xFF42A5F5), Color(0xFF26A69A), Color(0xFF66BB6A), Color(0xFFAB47BC),
    Color(0xFFFFA726), Color(0xFFEC407A), Color(0xFF26C6DA), Color(0xFF8D6E63),
)

/** Eine Ausgabezeile farbig (Grundfarbe, Task-Pfad, Ergebnis, Prozent, Dauer, URL, ANSI-Farben). */
@Composable
@ReadOnlyComposable
fun highlightedOutput(raw: String, level: OutputLevel = OutputLevel.INFO, pane: OutputPane? = null): AnnotatedString {
    val colors = outputToneColors(pane)
    val dim = pane == null || outputPaneSettings(pane).dimGradleDetails
    return buildAnnotatedString { appendHighlighted(OutputHighlighter.highlight(raw, level, dim), colors) }
}

/** Hängt [line] mit den Farben aus [colors] an; [underline] unterstreicht die ganze Zeile (Datei-Link). */
fun AnnotatedString.Builder.appendHighlighted(line: HighlightedLine, colors: Map<OutputTone, Color>, underline: Boolean = false) {
    val text = line.text
    val baseStyle = SpanStyle(
        color = colors.getValue(line.base),
        fontWeight = if (line.bold) FontWeight.SemiBold else null,
        textDecoration = if (underline) TextDecoration.Underline else null,
    )
    val start = length
    withStyleRange(baseStyle) { append(text) }
    for (span in line.spans) {
        val from = span.start.coerceIn(0, text.length)
        val to = span.end.coerceIn(from, text.length)
        if (from == to) continue
        addStyle(spanStyle(span, colors), start + from, start + to)
    }
}

private fun spanStyle(span: ToneSpan, colors: Map<OutputTone, Color>) = SpanStyle(
    color = if (span.tone == OutputTone.NORMAL) Color.Unspecified else colors.getValue(span.tone),
    fontWeight = if (span.bold) FontWeight.Bold else null,
    textDecoration = if (span.tone == OutputTone.LINK) TextDecoration.Underline else null,
)

private inline fun AnnotatedString.Builder.withStyleRange(style: SpanStyle, block: AnnotatedString.Builder.() -> Unit) {
    val index = pushStyle(style)
    try {
        block()
    } finally {
        pop(index)
    }
}

/** Mehrzeiliger Ausgabetext (Stacktrace, stdout/stderr) zeilenweise farbig; [level] gilt für jede Zeile. */
@Composable
@ReadOnlyComposable
fun highlightedOutputBlock(text: String, level: OutputLevel = OutputLevel.INFO): AnnotatedString {
    val colors = outputToneColors()
    return buildAnnotatedString {
        text.lineSequence().forEachIndexed { index, line ->
            if (index > 0) append('\n')
            appendHighlighted(OutputHighlighter.highlight(line, level), colors)
        }
    }
}
