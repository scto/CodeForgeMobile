// Modul: :app
package com.codeforge.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.runtime.OutputLevel
import com.codeforge.core.domain.runtime.OutputLine
import com.codeforge.core.domain.runtime.OutputLink
import com.codeforge.core.domain.runtime.OutputLinks
import com.codeforge.core.domain.runtime.SectionStatus
import com.codeforge.core.resources.R
import com.codeforge.ui3.CfColors

/** Farbrolle einer Ausgabezeile: nach Stufe, bei normalen Zeilen nach typischen Präfixen (apt, Downloads, Befehle). */
private enum class LineTone { ERROR, WARNING, SUCCESS, HEADER, COMMAND, STEP, MUTED, NORMAL }

// Präfixe normaler Zeilen → Farbrolle (apt/dpkg, Downloads, Skripte). Reihenfolge = Vorrang.
private val PREFIX_TONES = listOf(
    listOf("$ ", "> ", "+ ") to LineTone.COMMAND,
    listOf("Setting up", "Unpacking", "Preparing", "Selecting", "Installing", "Extracting", "Entpacke", "Installiere") to LineTone.STEP,
    listOf("Get:", "Hit:", "Ign:", "Fetched", "Reading", "Building", "Download", "Lade") to LineTone.MUTED,
)

private val PERCENT = Regex("""\b\d{1,3}(?:[.,]\d)? ?%""")

// Farbrolle einer Zeile.
private fun toneOf(line: OutputLine): LineTone = when (line.level) {
    OutputLevel.ERROR -> LineTone.ERROR
    OutputLevel.WARNING -> LineTone.WARNING
    OutputLevel.SUCCESS -> LineTone.SUCCESS
    OutputLevel.HEADER -> LineTone.HEADER
    OutputLevel.INFO -> infoTone(line.text.trimStart())
}

private fun infoTone(text: String): LineTone =
    PREFIX_TONES.firstOrNull { (prefixes, _) -> prefixes.any { text.startsWith(it) } }?.second ?: LineTone.NORMAL

@Composable
@ReadOnlyComposable
private fun toneColor(tone: LineTone): Color = when (tone) {
    LineTone.ERROR -> CfColors.error
    LineTone.WARNING -> CfColors.rating
    LineTone.SUCCESS -> CfColors.success
    LineTone.HEADER, LineTone.COMMAND -> CfColors.brand
    LineTone.STEP -> CfColors.blueprint
    LineTone.MUTED -> CfColors.textSecondary
    LineTone.NORMAL -> CfColors.text
}

/** Zeilentext in seiner Farbe; Prozentangaben fett hervorgehoben. */
@Composable
@ReadOnlyComposable
internal fun colorize(line: OutputLine): AnnotatedString {
    val base = toneColor(toneOf(line))
    val accent = CfColors.brand
    return buildAnnotatedString { appendColored(line.text, base, accent) }
}

/**
 * Mehrere Zeilen als **ein** Text (ein markierbares Element): Markieren über mehrere Zeilen bleibt stabil, auch wenn
 * neue Zeilen nachkommen. Mehrere Text-Elemente in einem SelectionContainer stürzten beim Ziehen ab, sobald ein Element
 * wegfiel (NoSuchElementException in SelectionManager). Zeilen mit Datei/Zeile werden antippbare Links ([onOpenLink]).
 */
@Composable
@ReadOnlyComposable
internal fun colorizeBlock(lines: List<OutputLine>, onOpenLink: ((OutputLink) -> Unit)?): AnnotatedString {
    val accent = CfColors.brand
    val colors = LineTone.entries.associateWith { toneColor(it) }
    return buildAnnotatedString {
        lines.forEachIndexed { index, line ->
            if (index > 0) append('\n')
            val link = onOpenLink?.let { OutputLinks.parse(line.text) }
            val color = colors.getValue(toneOf(line))
            if (link != null) {
                val style = TextLinkStyles(SpanStyle(color = color, textDecoration = TextDecoration.Underline))
                withLink(LinkAnnotation.Clickable(line.seq.toString(), style) { onOpenLink(link) }) { append(line.text) }
            } else {
                appendColored(line.text, color, accent)
            }
        }
    }
}

// Text in [base], Prozentangaben fett in [accent].
private fun AnnotatedString.Builder.appendColored(text: String, base: Color, accent: Color) {
    withStyle(SpanStyle(color = base)) {
        var last = 0
        PERCENT.findAll(text).forEach { m ->
            append(text, last, m.range.first)
            withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) { append(m.value) }
            last = m.range.last + 1
        }
        append(text, last, text.length)
    }
}

/** Symbol je Gruppenzustand; laufend = Kreisel. */
@Composable
internal fun StatusIcon(status: SectionStatus, size: Dp = 16.dp) {
    val modifier = Modifier.size(size)
    when (status) {
        SectionStatus.RUNNING -> CircularProgressIndicator(modifier = modifier, strokeWidth = 2.dp, color = CfColors.brand)
        SectionStatus.SUCCESS -> Icon(Icons.Filled.CheckCircle, null, tint = CfColors.success, modifier = modifier)
        SectionStatus.FAILED -> Icon(Icons.Filled.Error, null, tint = CfColors.error, modifier = modifier)
        SectionStatus.WARNING -> Icon(Icons.Filled.Warning, null, tint = CfColors.rating, modifier = modifier)
        SectionStatus.DONE -> Icon(Icons.Filled.Info, null, tint = CfColors.textSecondary, modifier = modifier)
    }
}

/** Kopiert [text] (gekürzt auf das Ende) in die Zwischenablage. */
internal fun copyText(context: Context, text: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("CodeForge", text.takeLast(MAX_TRANSFER_CHARS)))
        Toast.makeText(context, context.getString(R.string.output_window_copied), Toast.LENGTH_SHORT).show()
    }
}

/** Teilt [text] (gekürzt auf das Ende) über das System-Teilen-Menü. */
internal fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text.takeLast(MAX_TRANSFER_CHARS))
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(send, context.getString(R.string.output_window_title)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

// Zwischenablage/Teilen vertragen keine beliebig großen Texte (Binder-Limit); das Ende ist das Wichtigste.
private const val MAX_TRANSFER_CHARS = 400_000
