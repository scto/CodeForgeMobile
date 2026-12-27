/**
 * Modul: :feature:editor
 * @author Thomas Schmid
 */
package com.codeforge.feature.editor.xedit

import android.content.Context
import com.codeforge.core.domain.extension.treeSitterGrammarForPath
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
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
import x.github.module.editor.input.AutoPair
import x.github.module.editor.structure.IndentationGuideProvider
import x.github.module.editor.structure.PlainBracketMatcher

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
    extras: XEditEditorExtras = XEditEditorExtras(),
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
    val currentExtras = rememberUpdatedState(extras)
    val context = androidx.compose.ui.platform.LocalContext.current
    val treeSitter = remember(path) { arrayOfNulls<XEditTreeSitter>(1) }
    val linked = remember(path) { arrayOfNulls<com.codeforge.feature.editor.overlay.LinkedEditMirror>(1) }
    val selection = remember(path) { mutableStateOf(false) }
    val pluginTreeSitterGrammars = com.codeforge.core.designsystem.LocalActiveTreeSitterGrammars.current
    val pluginTreeSitter = remember(path, pluginTreeSitterGrammars) {
        pluginTreeSitterGrammars.takeIf { it.isNotEmpty() }?.let {
            com.codeforge.core.domain.extension.ActiveContributions(treeSitterGrammars = it).treeSitterGrammarForPath(path)
        }
    }
    val popupColors = intArrayOf(
        CfColors.panel.toArgb(), CfColors.border.toArgb(), CfColors.text.toArgb(),
        CfColors.textSecondary.toArgb(), CfColors.brand.copy(alpha = SELECTED_ALPHA).toArgb(), CfColors.brand.toArgb(),
    )
    SideEffect { applyPopupPalette(popupColors) }

    Box(modifier) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            val callbacks = XEditCallbacks(currentOnChange, currentOnCaret, currentOnTap, currentOnInlay, currentExtras, selection)
            createView(context, content, controller, callbacks, linked).also {
                completion[0] = attachHelpers(it, scope, language, popupColors[POPUP_ACCENT], GutterTap(currentBreakpointsEnabled, currentToggle, currentEdit))
                gutter[0] = it.gutterDecoration
                styler[0] = highlighterFor(path, language)
                treeSitter[0] = treeSitterFor(context, path, settings.useTreeSitter, pluginTreeSitter, content) { styler[0]?.onTreeSitterStyles() }
                styler[0]?.treeSitter = treeSitter[0]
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
    if (selection.value) {
        XEditSelectionBar(
            actions = extras.textActions,
            controller = controller,
            onAction = extras.onTextAction,
            modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter),
        )
    }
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

    // Farbvorschau (Kästchen vor Farbliteralen) wie in Sora; kurz verzögert, damit Tippen flüssig bleibt.
    val colorMatches by androidx.compose.runtime.produceState(emptyList<com.codeforge.feature.editor.overlay.ColorMatch>(), content, settings.colorPreviewsEnabled) {
        kotlinx.coroutines.delay(COLOR_SCAN_DELAY_MS)
        value = if (settings.colorPreviewsEnabled) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.codeforge.feature.editor.overlay.ColorLiteralScanner.scanForPath(path, content)
            }
        } else {
            emptyList()
        }
    }
    DecorationEffects(
        XEditParts(viewHolder, styler, gutter), ready.value, controller, settings,
        XEditMarks(diagnostics, inlayHints, if (breakpointsEnabled) breakpoints else emptyList(), gitChanges, pausedLine, colorMatches),
        extras,
    )
    ExtraEffects(XEditParts(viewHolder, styler, gutter), ready.value, content, extras, linked, settings)

    LaunchedEffect(settings.textmateTheme, language) {
        viewHolder[0]?.let { view ->
            TextMateAssetLoader.setActiveTheme(settings.textmateTheme)
            view.setSyntaxHighlighter(null)
            val next = highlighterFor(path, language)
            next?.squiggles = styler[0]?.squiggles.orEmpty()
            next?.treeSitter = treeSitter[0]
            styler[0]?.let { old ->
                next?.semantic = old.semantic
                next?.backgrounds = old.backgrounds
                next?.links = old.links
                next?.rainbow = old.rainbow
            }
            styler[0] = next
            view.setSyntaxHighlighter(next)
            applyColors(view, settings)
        }
    }

    DisposableEffect(path) {
        onDispose {
            completion[0]?.cancel()
            treeSitter[0]?.destroy()
            treeSitter[0] = null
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
    val colors: List<com.codeforge.feature.editor.overlay.ColorMatch>,
)

// Diagnosen, Inlay-Hinweise und Randmarken in die View übernehmen, wenn sie sich ändern.
@Composable
private fun DecorationEffects(
    parts: XEditParts,
    ready: Boolean,
    controller: EditorController,
    settings: EditorDisplaySettings,
    marks: XEditMarks,
    extras: XEditEditorExtras,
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

    val lineEnd = XEditExtrasInput(
        extras.lspExtras.lenses, extras.pluginTests, extras.previewTargets, extras.updateAnnotations, extras.lineAnnotations,
    )
    LaunchedEffect(marks.inlayHints, settings.inlayHints, lineEnd, marks.colors, ready) {
        val view = parts.view[0] ?: return@LaunchedEffect
        view.setInlayColors(inlayColors.first, inlayColors.second, inlayColors.third)
        val hints = if (settings.inlayHints) XEditDecorations.inlays(marks.inlayHints) else emptyMap()
        val ends = XEditExtras.lineEndInlays(lineEnd) { view.getLineLength(it + 1) }
        val colors = XEditDecorations.colorSwatches(marks.colors)
        val lines = hints.keys + ends.keys + colors.keys
        view.setInlays(lines.associateWith { (colors[it].orEmpty() + hints[it].orEmpty()).sortedBy { i -> i.column } + ends[it].orEmpty() })
    }
}

private fun applySettings(view: CfXEditView, settings: EditorDisplaySettings) {
    view.setTabSize(settings.tabSize)
    view.setTextSize(settings.fontSizeSp * view.resources.displayMetrics.scaledDensityCompat())
    view.setLigatures(settings.fontLigatures)
    view.setTypeface(typefaceFor(view.context, settings.fontFamilyAssetPath))
    if (view.isWordwrap() != settings.wordWrap) view.setWordwrap(settings.wordWrap)
    view.setLineNumbersVisible(settings.showLineNumbers)
    // feste Randspalte (Haltepunkte, Git-Änderungen), wie die Zeilennummern in Sora
    view.setGutterEnabled(settings.showLineNumbers)
    view.setEditable(!settings.readOnlyDefault)
    applyStructure(view, settings)
    applyColors(view, settings)
}

// Klammerpaare, Einrückungslinien, Code-Folding, Auto-Paare und Einrückung wie in Sora (Einstellungen des Editors).
private fun applyStructure(view: CfXEditView, settings: EditorDisplaySettings) {
    view.setIndentUnit(if (settings.softTabs) " ".repeat(settings.tabSize.coerceAtLeast(1)) else "\t")
    view.setAutoPairs(if (settings.symbolPairAutocompleteEnabled) AutoPair.DEFAULTS else emptyList())
    view.setBracketMatcher(PlainBracketMatcher())
    view.setIndentGuideProvider(if (settings.indentGuides) IndentationGuideProvider(settings.tabSize.coerceAtLeast(1)) else null)
    view.setLineSpacing(settings.lineSpacingPercent.coerceIn(LINE_SPACING_MIN, LINE_SPACING_MAX) / PERCENT)
    view.sticky.enabled = settings.stickyScrollEnabled
    view.sticky.maxLines = settings.stickyScrollMaxLines
    view.minimap.enabled = settings.minimapEnabled
    view.isPinchZoomEnabled = settings.pinchToZoomEnabled
    view.isMagnifierEnabled = settings.magnifierEnabled
    val suggestions = if (settings.keyboardSuggestions) 0 else android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    val inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or suggestions
    if (view.getInputType() != inputType) view.setInputType(inputType)
}

private fun applyColors(view: CfXEditView, settings: EditorDisplaySettings) {
    val scheme = runCatching { TextMateColorScheme.create(ThemeRegistry.getInstance()) }.getOrNull() ?: return
    fun color(id: Int) = scheme.getColor(id)
    view.setBackgroundColor(color(EditorColorScheme.WHOLE_BACKGROUND))
    view.setTextColor(color(EditorColorScheme.TEXT_NORMAL))
    view.setCurrentLineColor(if (settings.highlightCurrentLine) color(EditorColorScheme.CURRENT_LINE) else android.graphics.Color.TRANSPARENT)
    view.setBracketMatchColor(color(EditorColorScheme.MATCHED_TEXT_BACKGROUND))
    view.setBracketUnderlineColor(color(EditorColorScheme.BLOCK_LINE_CURRENT))
    view.setFoldMarkerColor(color(EditorColorScheme.LINE_NUMBER))
    val overlay = OverlayColors(
        background = color(EditorColorScheme.WHOLE_BACKGROUND),
        text = color(EditorColorScheme.TEXT_NORMAL),
        lineNumber = color(EditorColorScheme.LINE_NUMBER),
        divider = color(EditorColorScheme.LINE_DIVIDER),
        viewport = color(EditorColorScheme.SELECTED_TEXT_BACKGROUND),
    )
    view.sticky.colors = overlay
    view.minimap.colors = overlay
    view.invalidate()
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
    val extras: State<XEditEditorExtras>,
    val selection: androidx.compose.runtime.MutableState<Boolean>,
)

private fun createView(
    context: Context,
    content: String,
    controller: EditorController,
    callbacks: XEditCallbacks,
    linked: Array<com.codeforge.feature.editor.overlay.LinkedEditMirror?>,
): CfXEditView {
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
            callbacks.selection.value = start != end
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
    view.onInlayTapped = { tag -> onInlayTag(tag, callbacks) }
    view.onChanges = { changes -> mirrorLinkedEdits(view, surface, changes, linked) }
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
private const val COLOR_SCAN_DELAY_MS = 150L
private const val LINE_SPACING_MIN = 80
private const val LINE_SPACING_MAX = 200
private const val PERCENT = 100f

// Regenbogen-Klammern: Gold, Orchidee, Himmelblau wie in VS Code.
private val RAINBOW = listOf(0xFFFFD700.toInt(), 0xFFDA70D6.toInt(), 0xFF179FFF.toInt())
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

// Tree-sitter-Analyse wie in Sora (Plugin-Grammatik vor eingebautem Parser); null ohne Parser oder wenn aus.
private fun treeSitterFor(
    context: Context,
    path: String,
    enabled: Boolean,
    plugin: com.codeforge.core.domain.extension.Resolved<com.codeforge.core.domain.extension.TreeSitterGrammarContribution>?,
    content: String,
    onStyles: () -> Unit,
): XEditTreeSitter? {
    if (!enabled) return null
    val support = com.codeforge.feature.editor.treesitter.TreeSitterLanguageSupport
    val lang = runCatching {
        plugin?.let { support.createPluginLanguage(it) }
            ?: com.codeforge.feature.editor.treesitter.TreeSitterGrammar.fromPath(path)?.let { support.createLanguage(context, it) }
    }.getOrNull() ?: return null
    return runCatching { XEditTreeSitter(lang, content, onStyles) }.getOrNull()
}

// Tipp auf ein Inlay: Hinweis des Sprachservers oder Hinweis am Zeilenende.
private fun onInlayTag(tag: Any?, callbacks: XEditCallbacks) {
    val extras = callbacks.extras.value
    when (tag) {
        is LspInlayHint -> callbacks.onInlay.value(tag)
        is XEditLineAction.Lens -> extras.onCodeLensClick(tag.lens)
        is XEditLineAction.Test -> extras.onTestTargetClick(tag.target)
        is XEditLineAction.Preview -> extras.onPreviewGutterClick(tag.functionName)
        is XEditLineAction.Update -> extras.onUpdateChipClick(tag.annotation.update)
        else -> Unit
    }
}

// Tippen in einem verknüpften Bereich (Start-/End-Tag): den neuen Text in die anderen Bereiche übernehmen.
private fun mirrorLinkedEdits(
    view: CfXEditView,
    surface: XEditEditorSurface,
    changes: List<x.github.module.editor.model.EditorDocument.AppliedChange>,
    linked: Array<com.codeforge.feature.editor.overlay.LinkedEditMirror?>,
) {
    val session = linked[0] ?: return
    val text = view.getText()
    val edits = changes.flatMap { c ->
        session.onChange(c.rangeOffset, c.deletedTextLength, c.insertedTextLength) { a, b -> text.substring(a, b) }
    }
    if (!session.active) linked[0] = null
    if (edits.isEmpty()) return
    view.post {
        view.programmatic { edits.sortedByDescending { it.start }.forEach { e -> surface.replace(e.start, e.end, e.text) } }
    }
}

private fun highlighterFor(path: String, language: EditorLanguageType): TextMateLineStyler? {
    val scope = if (language.hasGrammar) language.scopeName else BundledGrammars.scopeForPath(path)
    val model = ThemeRegistry.getInstance().currentThemeModel
    val grammar = scope?.let { runCatching { GrammarRegistry.getInstance().findGrammar(it) }.getOrNull() }
    if (model != null) runCatching { GrammarRegistry.getInstance().setTheme(model) }
    val theme = model?.theme
    // Farben der Tree-sitter-/Semantic-Gruppen aus dem aktiven Theme (wie in Sora).
    val scheme = EditorColorScheme().also { com.codeforge.feature.editor.treesitter.TreeSitterColors.apply(it) }
    // ohne Grammatik trotzdem ein Styler, damit Diagnosen unterstrichen werden
    return TextMateLineStyler(grammar.takeIf { theme != null }, theme) { id -> scheme.getColor(id) }
}

private fun typefaceFor(context: Context, assetPath: String): Typeface = if (assetPath.isBlank()) {
    Typeface.MONOSPACE
} else {
    runCatching { Typeface.createFromAsset(context.assets, assetPath) }.getOrDefault(Typeface.MONOSPACE)
}

@Suppress("DEPRECATION")
private fun android.util.DisplayMetrics.scaledDensityCompat(): Float = scaledDensity

// Vorkommen, Plugin-Färbungen, Konflikte, Links, Semantic Tokens und verknüpfte Bereiche in die View übernehmen.
@Composable
private fun ExtraEffects(
    parts: XEditParts,
    ready: Boolean,
    content: String,
    extras: XEditEditorExtras,
    linked: Array<com.codeforge.feature.editor.overlay.LinkedEditMirror?>,
    settings: EditorDisplaySettings,
) {
    val colors = XEditExtraColors(
        highlightRead = CfColors.blueprint.copy(alpha = HIGHLIGHT_ALPHA).toArgb(),
        highlightWrite = CfColors.rating.copy(alpha = HIGHLIGHT_ALPHA).toArgb(),
        conflictOurs = CfColors.success.copy(alpha = CONFLICT_ALPHA).toArgb(),
        conflictTheirs = CfColors.blueprint.copy(alpha = CONFLICT_ALPHA).toArgb(),
        conflictMarker = CfColors.textSecondary.copy(alpha = CONFLICT_ALPHA).toArgb(),
    )
    LaunchedEffect(extras.semanticTokens, ready) {
        parts.styler[0]?.semantic = com.codeforge.feature.editor.semantic.SemanticTokenLines(extras.semanticTokens)
    }
    LaunchedEffect(extras.lspExtras.highlights, extras.textDecorations, extras.conflicts, content, ready) {
        parts.styler[0]?.backgrounds = XEditExtras.backgrounds(
            content, extras.lspExtras.highlights, extras.textDecorations, extras.conflicts, colors,
        )
    }
    LaunchedEffect(settings.rainbowBracketsEnabled, settings.textmateTheme, ready) {
        parts.styler[0]?.rainbow = if (settings.rainbowBracketsEnabled) RAINBOW else emptyList()
    }
    // Faltungsbereiche des Sprachservers (sonst nach Einrückung) für Folding und Sticky Scroll.
    LaunchedEffect(extras.foldingRanges, settings.codeFoldingEnabled, settings.tabSize, ready) {
        val view = parts.view[0] ?: return@LaunchedEffect
        val ranges = extras.foldingRanges.filter { it.endLine > it.startLine }.map { (it.startLine + 1)..(it.endLine + 1) }
        view.sticky.ranges = ranges
        view.setFoldingRangeProvider(
            if (settings.codeFoldingEnabled) XEditFolding.provider(ranges, settings.tabSize.coerceAtLeast(1)) else null,
        )
        view.invalidateStructure()
    }
    LaunchedEffect(extras.lspExtras.links, ready) {
        parts.styler[0]?.links = XEditExtras.links(extras.lspExtras.links)
    }
    // Neue verknüpfte Bereiche nur übernehmen, wenn alle im aktuellen Text gleich lauten (sonst veraltet).
    LaunchedEffect(extras.lspExtras.linked, ready) {
        val view = parts.view[0] ?: return@LaunchedEffect
        val text = view.getText()
        linked[0] = extras.lspExtras.linked?.let { l ->
            val ranges = l.ranges.map { r ->
                val a = com.codeforge.feature.editor.overlay.LspExtrasRules.offsetOf(text, r.start)
                val b = com.codeforge.feature.editor.overlay.LspExtrasRules.offsetOf(text, r.end)
                a until b
            }
            val words = ranges.map { text.substring(it.first, (it.last + 1).coerceAtLeast(it.first)) }.distinct()
            if (words.size == 1) com.codeforge.feature.editor.overlay.LinkedEditMirror(ranges) else null
        }
    }
}

private const val HIGHLIGHT_ALPHA = 0.22f
private const val CONFLICT_ALPHA = 0.14f
