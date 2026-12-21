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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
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
 * Einstellungen wie Sora; Toolbar-Aktionen laufen über [EditorController]. Sprachfunktionen (Diagnosen, Hover,
 * Inlay-Hinweise, Vervollständigung) folgen in den nächsten Schritten – bis dahin ist Sora der volle Editor.
 */
@Composable
fun XEditCodeEditor(
    path: String,
    content: String,
    language: EditorLanguageType,
    settings: EditorDisplaySettings,
    onContentChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
    onCaretChanged: (CaretSnapshot) -> Unit = {},
    onControllerReady: (EditorController) -> Unit = {},
) {
    val controller = remember(path) { EditorController() }
    val currentOnChange = rememberUpdatedState(onContentChanged)
    val currentOnCaret = rememberUpdatedState(onCaretChanged)
    val viewHolder = remember(path) { arrayOfNulls<CfXEditView>(1) }
    val applied = remember(path) { arrayOfNulls<EditorDisplaySettings>(1) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextMateAssetLoader.ensureInitialized(context)
            CfXEditView(context).apply {
                setText(content)
                markSaved()
                val surface = XEditEditorSurface(this)
                var lastCaret: CaretSnapshot? = null
                fun reportCaret() {
                    val (start, end) = surface.selection
                    val caret = CaretSnapshot(end, start, end)
                    if (caret != lastCaret) {
                        lastCaret = caret
                        currentOnCaret.value(caret)
                    }
                }
                onTextChanged = {
                    currentOnChange.value(getText())
                    controller.refreshUndoRedo()
                    reportCaret()
                }
                onHistoryChanged = { controller.refreshUndoRedo() }
                viewTreeObserver.addOnPreDrawListener { reportCaret(); true }
                setSyntaxHighlighter(highlighterFor(path, language))
                controller.attach(surface)
                viewHolder[0] = this
                onControllerReady(controller)
            }
        },
        update = { view ->
            if (applied[0] != settings) {
                applied[0] = settings
                applySettings(view, settings)
            }
            if (view.getText() != content) controller.applyTextChange(content)
        },
    )

    LaunchedEffect(settings.textmateTheme, language) {
        viewHolder[0]?.let { view ->
            TextMateAssetLoader.setActiveTheme(settings.textmateTheme)
            view.setSyntaxHighlighter(null)
            view.setSyntaxHighlighter(highlighterFor(path, language))
            applyColors(view)
        }
    }

    DisposableEffect(path) {
        onDispose {
            controller.detach()
            viewHolder[0] = null
        }
    }
}

private fun applySettings(view: CfXEditView, settings: EditorDisplaySettings) {
    view.setTabSize(settings.tabSize)
    view.setTextSize(settings.fontSizeSp * view.resources.displayMetrics.scaledDensityCompat())
    view.setTypeface(typefaceFor(view.context, settings.fontFamilyAssetPath))
    if (view.isWordwrap() != settings.wordWrap) view.setWordwrap(settings.wordWrap)
    view.setLineNumbersVisible(settings.showLineNumbers)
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
}

private fun highlighterFor(path: String, language: EditorLanguageType): TextMateLineStyler? {
    val scope = if (language.hasGrammar) language.scopeName else BundledGrammars.scopeForPath(path)
    val model = ThemeRegistry.getInstance().currentThemeModel
    val grammar = scope?.let { runCatching { GrammarRegistry.getInstance().findGrammar(it) }.getOrNull() }
    if (model != null) runCatching { GrammarRegistry.getInstance().setTheme(model) }
    val theme = model?.theme
    return if (grammar != null && theme != null) TextMateLineStyler(grammar, theme) else null
}

private fun typefaceFor(context: Context, assetPath: String): Typeface = if (assetPath.isBlank()) {
    Typeface.MONOSPACE
} else {
    runCatching { Typeface.createFromAsset(context.assets, assetPath) }.getOrDefault(Typeface.MONOSPACE)
}

@Suppress("DEPRECATION")
private fun android.util.DisplayMetrics.scaledDensityCompat(): Float = scaledDensity
