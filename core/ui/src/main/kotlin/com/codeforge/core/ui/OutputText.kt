// Modul: :core:ui
package com.codeforge.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.codeforge.core.domain.runtime.HighlightedLine
import com.codeforge.core.domain.runtime.OutputHighlighter
import com.codeforge.core.domain.runtime.OutputLevel
import com.codeforge.core.domain.runtime.OutputTone
import com.codeforge.core.domain.runtime.ToneSpan
import com.codeforge.ui3.CfColors

/** Theme-Farben der Ausgabe-Rollen; einmal je Komposition holen und an [appendHighlighted] geben. */
@Composable
@ReadOnlyComposable
fun outputToneColors(): Map<OutputTone, Color> = OutputTone.entries.associateWith { outputToneColor(it) }

/** Farbe einer Ausgabe-Rolle (Build-Ausgabe, Logcat, Tests, Probleme, App-Meldungen). */
@Composable
@ReadOnlyComposable
fun outputToneColor(tone: OutputTone): Color = when (tone) {
    OutputTone.ERROR -> CfColors.error
    OutputTone.WARNING -> CfColors.rating
    OutputTone.SUCCESS -> CfColors.success
    OutputTone.HEADER, OutputTone.TASK, OutputTone.COMMAND, OutputTone.ACCENT -> CfColors.brand
    OutputTone.STEP, OutputTone.LINK -> CfColors.blueprint
    OutputTone.MUTED -> CfColors.textSecondary
    OutputTone.NORMAL -> CfColors.text
}

/** Eine Ausgabezeile farbig (Grundfarbe, Task-Pfad, Ergebnis, Prozent, Dauer, URL, ANSI-Farben). */
@Composable
@ReadOnlyComposable
fun highlightedOutput(raw: String, level: OutputLevel = OutputLevel.INFO): AnnotatedString {
    val colors = outputToneColors()
    return buildAnnotatedString { appendHighlighted(OutputHighlighter.highlight(raw, level), colors) }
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
