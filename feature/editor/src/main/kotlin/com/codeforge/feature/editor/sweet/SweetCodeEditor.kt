/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.sweet

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.codeforge.core.domain.model.DiagnosticSeverity
import com.codeforge.core.domain.model.LspDiagnostic
import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.feature.editor.CaretSnapshot
import com.codeforge.feature.editor.EditorDisplaySettings
import com.codeforge.ui3.CfColors
import io.github.lumkit.sweeteditor.Diagnostic
import io.github.lumkit.sweeteditor.EditorDiagnosticSeverity
import io.github.lumkit.sweeteditor.EditorInlayType
import io.github.lumkit.sweeteditor.EditorSettings
import io.github.lumkit.sweeteditor.EditorTheme
import io.github.lumkit.sweeteditor.InlayHint
import io.github.lumkit.sweeteditor.SweetEditor
import io.github.lumkit.sweeteditor.SweetEditorController
import io.github.lumkit.sweeteditor.WrapMode
import io.github.lumkit.sweeteditor.highlight.HighlightDocumentDescriptor
import io.github.lumkit.sweeteditor.highlight.HighlightTheme
import io.github.lumkit.sweeteditor.highlight.SweetAssets
import io.github.lumkit.sweeteditor.highlight.SweetLineHighlight
import io.github.lumkit.sweeteditor.highlight.SweetLineHighlightConfig
import java.io.File

/**
 * Dritter Editor (Vorschau): SweetEditor mit nativem C++-Kern, SweetLine-Hervorhebung nach Dateiname, Farben aus dem
 * App-Theme, Zeilennummern, Faltung und Suche; Diagnosen und Inlay-Hints des Sprachservers werden angezeigt.
 */
@Composable
fun SweetCodeEditor(
    path: String,
    content: String,
    settings: EditorDisplaySettings,
    onContentChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    diagnostics: List<LspDiagnostic> = emptyList(),
    inlayHints: List<LspInlayHint> = emptyList(),
    onCaretChanged: (CaretSnapshot) -> Unit = {},
) {
    val context = LocalContext.current
    remember { SweetAssets.init(context) }
    val controller = remember(path) { SweetEditorController(initialText = content) }
    val lastText = remember(path) { arrayOf(content) }
    val currentOnChange = rememberUpdatedState(onContentChanged)
    val currentOnCaret = rememberUpdatedState(onCaretChanged)
    val dark = MaterialTheme.colorScheme.surface.luminance() < DARK_LUMINANCE
    val theme = sweetTheme(dark)

    val highlight = remember(path, dark) {
        SweetLineHighlight(
            SweetLineHighlightConfig(
                document = HighlightDocumentDescriptor(fileName = File(path).name),
                theme = if (dark) HighlightTheme.dark() else HighlightTheme.light(),
                tabSize = settings.tabSize,
            ),
        )
    }
    DisposableEffect(controller, highlight) {
        val binding = highlight.bind(controller)
        val offText = controller.onTextChanged {
            val text = controller.getDocument().text
            if (text != lastText[0]) {
                lastText[0] = text
                currentOnChange.value(text)
            }
        }
        val offCaret = controller.onCursorChanged { e ->
            val offset = offsetOf(lastText[0], e.cursorPosition.line, e.cursorPosition.column)
            currentOnCaret.value(CaretSnapshot(offset, offset, offset))
        }
        onDispose {
            offText()
            offCaret()
            binding.close()
            highlight.close()
        }
    }
    // Von außen geänderter Inhalt (Formatieren, Neu laden, Plugin) ersetzt das Dokument.
    LaunchedEffect(controller, content) {
        if (content != lastText[0]) {
            lastText[0] = content
            controller.whenReady { controller.loadDocument(content) }
        }
    }
    LaunchedEffect(controller, diagnostics) {
        controller.whenReady { controller.setBatchLineDiagnostics(diagnosticsByLine(diagnostics)) }
    }
    LaunchedEffect(controller, inlayHints, settings.inlayHints) {
        controller.whenReady {
            if (settings.inlayHints) controller.setBatchLineInlayHints(hintsByLine(inlayHints)) else controller.clearInlayHints()
        }
    }
    SweetEditor(
        modifier = modifier,
        controller = controller,
        theme = theme,
        settings = EditorSettings(
            wrapMode = if (settings.wordWrap) WrapMode.WORD_BREAK else WrapMode.NONE,
            tabSize = settings.tabSize,
            fontSizeSp = settings.fontSizeSp,
            gutterVisible = settings.showLineNumbers,
            readOnly = settings.readOnlyDefault,
        ),
    )
}

private const val DARK_LUMINANCE = 0.5f

// Editorfarben aus dem App-Theme (Fläche, Text, Akzent); Hervorhebung kommt aus dem SweetLine-Theme.
@Composable
private fun sweetTheme(dark: Boolean): EditorTheme {
    val bg = CfColors.canvas
    val text = CfColors.text
    val muted = CfColors.textSecondary
    val brand = CfColors.brand
    val line = CfColors.elevated
    return remember(bg, text, muted, brand, line, dark) {
        val base = EditorTheme()
        base.copy(
            backgroundColor = bg.toArgb(),
            textColor = text.toArgb(),
            cursorColor = brand.toArgb(),
            currentLineColor = line.copy(alpha = 0.6f).toArgb(),
            lineNumberColor = muted.copy(alpha = 0.7f).toArgb(),
            currentLineNumberColor = text.toArgb(),
            selectionColor = brand.copy(alpha = 0.3f).toArgb(),
            scrollbarThumbColor = muted.copy(alpha = 0.6f).toArgb(),
            scrollbarTrackColor = Color.Transparent.toArgb(),
            splitLineColor = muted.copy(alpha = 0.2f).toArgb(),
        )
    }
}

private fun diagnosticsByLine(list: List<LspDiagnostic>): Map<Int, List<Diagnostic>> =
    list.groupBy { it.range.start.line }.mapValues { (_, items) ->
        items.map { d ->
            val length = if (d.range.end.line == d.range.start.line) d.range.end.character - d.range.start.character else 1
            Diagnostic(d.range.start.character, length.coerceAtLeast(1), severityOf(d.severity))
        }
    }

private fun severityOf(s: DiagnosticSeverity) = when (s) {
    DiagnosticSeverity.ERROR -> EditorDiagnosticSeverity.ERROR
    DiagnosticSeverity.WARNING -> EditorDiagnosticSeverity.WARNING
    DiagnosticSeverity.INFORMATION -> EditorDiagnosticSeverity.INFO
    DiagnosticSeverity.HINT -> EditorDiagnosticSeverity.HINT
}

private fun hintsByLine(list: List<LspInlayHint>): Map<Int, List<InlayHint>> =
    list.groupBy { it.position.line }.mapValues { (_, items) ->
        items.map { h -> InlayHint(EditorInlayType.TEXT, h.position.character, h.label) }
    }

// Zeichen-Offset aus Zeile/Spalte (für Caret-Meldungen an das ViewModel).
internal fun offsetOf(text: String, line: Int, column: Int): Int {
    var offset = 0
    var current = 0
    while (current < line) {
        val nl = text.indexOf('\n', offset)
        if (nl < 0) return text.length
        offset = nl + 1
        current++
    }
    return (offset + column).coerceAtMost(text.length)
}
