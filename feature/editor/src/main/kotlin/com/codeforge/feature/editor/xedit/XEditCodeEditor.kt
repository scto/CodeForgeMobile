/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import com.codeforge.feature.editor.lsp.LspCompletionProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import com.codeforge.core.domain.model.Breakpoint
import com.codeforge.core.domain.model.DiagnosticSeverity
import com.codeforge.core.domain.model.GitLineChange
import com.codeforge.core.domain.model.LspDiagnostic
import com.codeforge.core.domain.model.LspInlayHint
import com.codeforge.feature.editor.overlay.HoverPopupLayer
import com.codeforge.feature.editor.overlay.HoverPopupState
import com.codeforge.ui3.CfColors
import x.github.module.editor.view.PopupPalette
import androidx.compose.ui.viewinterop.AndroidView
import com.codeforge.feature.editor.CaretSnapshot
import com.codeforge.feature.editor.EditorController
import com.codeforge.feature.editor.EditorDisplaySettings
import com.codeforge.feature.editor.EditorLanguageType
import com.codeforge.feature.editor.textmate.BundledGrammars
import com.codeforge.feature.editor.textmate.TextMateAssetLoader
import io.github.rosemoe.sora.langs.textmate.TextMateColorScheme
import io.github.rosemoe.sora.langs.textmate.registry.GrammarRegistry
import io.github.rosemoe.sora.langs.textmate.registry.ThemeRegistry
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme

/**
 * Zweiter Editor auf Basis von scto/xedit-app (Plugin-Basis-Plan, Phase 3c). Gleiche Grammatiken, Themes und
 * Einstellungen wie Sora; Toolbar-Aktionen laufen über [EditorController]. Diagnosen werden unterstrichen,
 * Inlay-Hinweise stehen im Text wie in Sora (Typ, Parameter, Ressourcenwert), ein Tipp zeigt die Hover-Karte.
 */
@Composable
fun XEditCodeEditor(
    path: String,
    content: String,
    language: EditorLanguageType,
    settings: EditorDisplaySettings,
    onContentChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    diagnostics: List<LspDiagnostic> = emptyList(),
    inlayHints: List<LspInlayHint> = emptyList(),
    hoverPopup: HoverPopupState? = null,
    onCaretChanged: (CaretSnapshot) -> Unit = {},
    onTapAt: (line: Int, col: Int) -> Unit = { _, _ -> },
    onExpandHover: () -> Unit = {},
    onInsertHover: () -> Unit = {},
    onInlayHintClick: (LspInlayHint) -> Unit = {},
    completionProvider: LspCompletionProvider? = null,
    breakpointsEnabled: Boolean = false,
    breakpoints: List<Breakpoint> = emptyList(),
    gitChanges: List<GitLineChange> = emptyList(),
    pausedLine: Int? = null,
    onToggleBreakpoint: (Int) -> Unit = {},
    onEditBreakpoint: (Int) -> Unit = {},
    onControllerReady: (EditorController) -> Unit = {},
) {
    val controller = remember(path) { EditorController() }
    val currentOnChange = rememberUpdatedState(onContentChanged)
    val currentOnCaret = rememberUpdatedState(onCaretChanged)
    val viewHolder = remember(path) { arrayOfNulls<CfXEditView>(1) }
    val applied = remember(path) { arrayOfNulls<EditorDisplaySettings>(1) }
    val styler = remember(path) { arrayOfNulls<TextMateLineStyler>(1) }
    val ready = remember(path) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val gutter = remember(path) { arrayOfNulls<XEditGutter>(1) }
    val currentToggle = rememberUpdatedState(onToggleBreakpoint)
    val currentEdit = rememberUpdatedState(onEditBreakpoint)
    val currentBreakpointsEnabled = rememberUpdatedState(breakpointsEnabled)
    val completion = remember(path) { arrayOfNulls<XEditCompletion>(1) }
    val currentOnTap = rememberUpdatedState(onTapAt)
    val currentOnInlay = rememberUpdatedState(onInlayHintClick)
    val popupColors = intArrayOf(
        CfColors.panel.toArgb(), CfColors.border.toArgb(), CfColors.text.toArgb(),
        CfColors.textSecondary.toArgb(), CfColors.brand.copy(alpha = SELECTED_ALPHA).toArgb(), CfColors.brand.toArgb(),
    )
    SideEffect { applyPopupPalette(popupColors) }

    Box(modifier) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            createView(context, content, controller, XEditCallbacks(currentOnChange, currentOnCaret, currentOnTap, currentOnInlay)).also {
                completion[0] = attachHelpers(it, scope, language, popupColors[POPUP_ACCENT], GutterTap(currentBreakpointsEnabled, currentToggle, currentEdit))
                gutter[0] = it.gutterDecoration
                styler[0] = highlighterFor(path, language)
                it.setSyntaxHighlighter(styler[0])
                viewHolder[0] = it
                it.post { ready.value = true }
                onControllerReady(controller)
            }
        },
        update = { view ->
            if (applied[0] != settings) {
                applied[0] = settings
                applySettings(view, settings)
            }
            completion[0]?.provider = completionProvider
            if (view.getText() != content) controller.applyTextChange(content)
        },
    )
    HoverPopupLayer(
        state = hoverPopup,
        palette = remember(settings.textmateTheme) { controller.hoverPalette() },
        onExpand = onExpandHover,
        frameKey = { viewHolder[0]?.let { (it.scrollX.toLong() * 31 + it.scrollY) * 31 + it.getLineHeight() } ?: 0L },
        anchorOf = { line, col ->
            viewHolder[0]?.pointOf(line + 1, col + 1)?.let { Triple(it[0], it[1], it[2]) }
        },
        onInsert = onInsertHover,
    )
    }

    DecorationEffects(
        XEditParts(viewHolder, styler, gutter), ready.value, controller, settings,
        XEditMarks(diagnostics, inlayHints, if (breakpointsEnabled) breakpoints else emptyList(), gitChanges, pausedLine),
    )

    LaunchedEffect(settings.textmateTheme, language) {
        viewHolder[0]?.let { view ->
            TextMateAssetLoader.setActiveTheme(settings.textmateTheme)
            view.setSyntaxHighlighter(null)
            val next = highlighterFor(path, language)
            next?.squiggles = styler[0]?.squiggles.orEmpty()
            styler[0] = next
            view.setSyntaxHighlighter(next)
            applyColors(view)
        }
    }

    DisposableEffect(path) {
        onDispose {
            completion[0]?.cancel()
            controller.detach()
            viewHolder[0] = null
        }
    }
}

// Referenzen auf View und Helfer eines Editors (keine Compose-Zustände).
private class XEditParts(
    val view: Array<CfXEditView?>,
    val styler: Array<TextMateLineStyler?>,
    val gutter: Array<XEditGutter?>,
)

// Was der Editor aus dem Zustand anzeigt: Diagnosen, Hinweise und Randmarken.
private class XEditMarks(
    val diagnostics: List<LspDiagnostic>,
    val inlayHints: List<LspInlayHint>,
    val breakpoints: List<Breakpoint>,
    val gitChanges: List<GitLineChange>,
    val pausedLine: Int?,
)

// Diagnosen, Inlay-Hinweise und Randmarken in die View übernehmen, wenn sie sich ändern.
@Composable
private fun DecorationEffects(
    parts: XEditParts,
    ready: Boolean,
    controller: EditorController,
    settings: EditorDisplaySettings,
    marks: XEditMarks,
) {
    val gutterColors = GutterColors(
        breakpoint = CfColors.error.toArgb(), disabled = CfColors.textSecondary.toArgb(), paused = CfColors.rating.toArgb(),
        added = CfColors.success.toArgb(), modified = CfColors.blueprint.toArgb(), deleted = CfColors.error.toArgb(),
    )
    val severityColors = SeverityColors(
        error = CfColors.error.toArgb(), warning = CfColors.rating.toArgb(),
        info = CfColors.blueprint.toArgb(), hint = CfColors.textSecondary.toArgb(),
    )
    val inlayColors = Triple(
        CfColors.textSecondary.toArgb(), CfColors.blueprint.toArgb(), CfColors.textSecondary.copy(alpha = INLAY_ALPHA).toArgb(),
    )

    LaunchedEffect(marks.diagnostics, settings.diagnosticStyle, ready, settings.textmateTheme) {
        val view = parts.view[0] ?: return@LaunchedEffect
        parts.styler[0]?.squiggles = XEditDecorations.squiggles(
            marks.diagnostics, settings.diagnosticStyle, { view.getLineLength(it + 1) }, severityColors::colorOf,
        )
    }

    LaunchedEffect(marks.breakpoints, marks.gitChanges, marks.pausedLine, ready) {
        val deco = parts.gutter[0] ?: return@LaunchedEffect
        deco.colors = gutterColors
        deco.marks = GutterMarks.build(marks.breakpoints, marks.gitChanges, marks.pausedLine)
        parts.view[0]?.invalidate()
        marks.pausedLine?.takeIf { it > 0 }?.let { controller.jumpToLine(it - 1) }
    }

    LaunchedEffect(marks.inlayHints, settings.inlayHints, ready) {
        val view = parts.view[0] ?: return@LaunchedEffect
        view.setInlayColors(inlayColors.first, inlayColors.second, inlayColors.third)
        view.setInlays(if (settings.inlayHints) XEditDecorations.inlays(marks.inlayHints) else emptyMap())
    }
}

private fun applySettings(view: CfXEditView, settings: EditorDisplaySettings) {
    view.setTabSize(settings.tabSize)
    view.setTextSize(settings.fontSizeSp * view.resources.displayMetrics.scaledDensityCompat())
    view.setTypeface(typefaceFor(view.context, settings.fontFamilyAssetPath))
    if (view.isWordwrap() != settings.wordWrap) view.setWordwrap(settings.wordWrap)
    view.setLineNumbersVisible(settings.showLineNumbers)
    // feste Randspalte (Haltepunkte, Git-Änderungen), wie die Zeilennummern in Sora
    view.setGutterEnabled(settings.showLineNumbers)
    view.setEditable(!settings.readOnlyDefault)
    applyColors(view)
}

private fun applyColors(view: CfXEditView) {
    val scheme = runCatching { TextMateColorScheme.create(ThemeRegistry.getInstance()) }.getOrNull() ?: return
    fun color(id: Int) = scheme.getColor(id)
    view.setBackgroundColor(color(EditorColorScheme.WHOLE_BACKGROUND))
    view.setTextColor(color(EditorColorScheme.TEXT_NORMAL))
    view.setCurrentLineColor(color(EditorColorScheme.CURRENT_LINE))
    view.setSelectionColor(color(EditorColorScheme.SELECTED_TEXT_BACKGROUND))
    view.setLineNumberColor(color(EditorColorScheme.LINE_NUMBER))
    view.setCurrentLineNumberColor(color(EditorColorScheme.LINE_NUMBER_CURRENT))
    view.setGutterBackgroundColor(color(EditorColorScheme.LINE_NUMBER_BACKGROUND))
    view.setGutterDividerColor(color(EditorColorScheme.LINE_DIVIDER))
    view.setHandleColor(color(EditorColorScheme.SELECTION_HANDLE))
    view.setIndentGuideColors(color(EditorColorScheme.BLOCK_LINE), color(EditorColorScheme.BLOCK_LINE_CURRENT))
    view.setSearchMatchColor(color(EditorColorScheme.MATCHED_TEXT_BACKGROUND))
}

// Tipp auf den Rand: Haltepunkt umschalten, wenn der Debugger aktiv ist.
private class GutterTap(val enabled: State<Boolean>, val toggle: State<(Int) -> Unit>, val edit: State<(Int) -> Unit>)

// Vervollständigung und Randmarken an die View hängen.
private fun attachHelpers(
    view: CfXEditView,
    scope: kotlinx.coroutines.CoroutineScope,
    language: EditorLanguageType,
    templateColor: Int,
    tap: GutterTap,
): XEditCompletion {
    val auto = XEditCompletion(view, scope, language)
    auto.templateColor = templateColor
    view.onTyped = { text, caret -> auto.onTyped(text, caret) }
    val marks = XEditGutter(view.resources.displayMetrics.density)
    view.gutterDecoration = marks
    view.setGutterDecoration(marks)
    view.setOnGutterClickListener { line -> tap.enabled.value.also { enabled -> if (enabled) tap.toggle.value(line) } }
    view.setOnGutterLongClickListener { line -> tap.enabled.value.also { enabled -> if (enabled) tap.edit.value(line) } }
    return auto
}

// Aktuelle Rückrufe des Composables für die View.
private class XEditCallbacks(
    val onChange: State<(String) -> Unit>,
    val onCaret: State<(CaretSnapshot) -> Unit>,
    val onTap: State<(Int, Int) -> Unit>,
    val onInlay: State<(LspInlayHint) -> Unit>,
)

private fun createView(context: Context, content: String, controller: EditorController, callbacks: XEditCallbacks): CfXEditView {
    TextMateAssetLoader.ensureInitialized(context)
    val view = CfXEditView(context)
    view.setText(content)
    view.markSaved()
    val surface = XEditEditorSurface(view)
    var lastCaret: CaretSnapshot? = null
    fun reportCaret() {
        val (start, end) = surface.selection
        val caret = CaretSnapshot(end, start, end)
        if (caret != lastCaret) {
            lastCaret = caret
            callbacks.onCaret.value(caret)
        }
    }
    view.onTextChanged = { typed ->
        val text = view.getText()
        callbacks.onChange.value(text)
        controller.refreshUndoRedo()
        reportCaret()
        if (typed) view.onTyped?.invoke(text, surface.selection.second) else view.dismissCompletions()
    }
    view.onHistoryChanged = { controller.refreshUndoRedo() }
    view.onTapAt = { line, col -> callbacks.onTap.value(line, col) }
    view.onInlayTapped = { tag -> (tag as? LspInlayHint)?.let { callbacks.onInlay.value(it) } }
    view.viewTreeObserver.addOnPreDrawListener {
        reportCaret()
        true
    }
    controller.attach(surface)
    return view
}

// Farben je Schweregrad (ARGB).
private class SeverityColors(val error: Int, val warning: Int, val info: Int, val hint: Int) {
    fun colorOf(severity: DiagnosticSeverity): Int = when (severity) {
        DiagnosticSeverity.ERROR -> error
        DiagnosticSeverity.WARNING -> warning
        DiagnosticSeverity.INFORMATION -> info
        DiagnosticSeverity.HINT -> hint
    }
}

private const val INLAY_ALPHA = 0.12f
private const val SELECTED_ALPHA = 0.14f
private const val POPUP_ACCENT = 5

// UI3-Farben für Vorschlagsliste, Infokarte und schwebende Leiste des xedit-Editors.
private fun applyPopupPalette(colors: IntArray) {
    PopupPalette.surface = colors[0]
    PopupPalette.outline = colors[1]
    PopupPalette.text = colors[2]
    PopupPalette.detail = colors[3]
    PopupPalette.selected = colors[4]
    PopupPalette.accent = colors[POPUP_ACCENT]
}

private fun highlighterFor(path: String, language: EditorLanguageType): TextMateLineStyler? {
    val scope = if (language.hasGrammar) language.scopeName else BundledGrammars.scopeForPath(path)
    val model = ThemeRegistry.getInstance().currentThemeModel
    val grammar = scope?.let { runCatching { GrammarRegistry.getInstance().findGrammar(it) }.getOrNull() }
    if (model != null) runCatching { GrammarRegistry.getInstance().setTheme(model) }
    val theme = model?.theme
    // ohne Grammatik trotzdem ein Styler, damit Diagnosen unterstrichen werden
    return TextMateLineStyler(grammar.takeIf { theme != null }, theme)
}

private fun typefaceFor(context: Context, assetPath: String): Typeface = if (assetPath.isBlank()) {
    Typeface.MONOSPACE
} else {
    runCatching { Typeface.createFromAsset(context.assets, assetPath) }.getOrDefault(Typeface.MONOSPACE)
}

@Suppress("DEPRECATION")
private fun android.util.DisplayMetrics.scaledDensityCompat(): Float = scaledDensity
