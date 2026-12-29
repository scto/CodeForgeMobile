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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codeforge.core.domain.runtime.OutputHighlighter
import com.codeforge.core.domain.runtime.OutputLine
import com.codeforge.core.domain.runtime.OutputLink
import com.codeforge.core.domain.runtime.OutputLinks
import com.codeforge.core.domain.runtime.SectionStatus
import com.codeforge.core.resources.R
import com.codeforge.core.ui.appendHighlighted
import com.codeforge.core.ui.highlightedOutput
import com.codeforge.core.ui.outputToneColors
import com.codeforge.ui3.CfColors

/** Zeilentext farbig (einheitliche Färbung aller Ausgaben, siehe [OutputHighlighter]). */
@Composable
@ReadOnlyComposable
internal fun colorize(line: OutputLine): AnnotatedString = highlightedOutput(line.text, line.level)

/**
 * Mehrere Zeilen als **ein** Text (ein markierbares Element): Markieren über mehrere Zeilen bleibt stabil, auch wenn
 * neue Zeilen nachkommen. Mehrere Text-Elemente in einem SelectionContainer stürzten beim Ziehen ab, sobald ein Element
 * wegfiel (NoSuchElementException in SelectionManager). Zeilen mit Datei/Zeile werden antippbare Links ([onOpenLink]).
 */
@Composable
@ReadOnlyComposable
internal fun colorizeBlock(lines: List<OutputLine>, onOpenLink: ((OutputLink) -> Unit)?): AnnotatedString {
    val colors = outputToneColors()
    return buildAnnotatedString {
        lines.forEachIndexed { index, line ->
            if (index > 0) append('\n')
            val link = onOpenLink?.let { OutputLinks.parse(line.text) }
            val highlighted = OutputHighlighter.highlight(line.text, line.level)
            if (link != null) {
                val style = TextLinkStyles(SpanStyle(color = colors.getValue(highlighted.base), textDecoration = TextDecoration.Underline))
                withLink(LinkAnnotation.Clickable(line.seq.toString(), style) { onOpenLink(link) }) { append(highlighted.text) }
            } else {
                appendHighlighted(highlighted, colors)
            }
        }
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
