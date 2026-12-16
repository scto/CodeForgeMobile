package com.codeforge.feature.editor

import com.codeforge.libs.plugin_api.TextDecoration
import io.github.rosemoe.sora.lang.styling.HighlightTextContainer
import io.github.rosemoe.sora.lang.styling.HighlightTextProvider
import io.github.rosemoe.sora.lang.styling.color.ConstColor
import io.github.rosemoe.sora.widget.CodeEditor

/**
 * Textfärbungen aus Plugins (API 8) als hinterlegte Bereiche im Sora-Editor (HighlightTextContainer):
 * Offsets werden beim Bereitstellen in Zeile/Spalte des aktuellen Texts umgerechnet; Bereiche außerhalb entfallen.
 */
internal class SoraTextDecorationSource : HighlightTextProvider {
    @Volatile private var decorations: List<TextDecoration> = emptyList()
    private var editor: CodeEditor? = null

    fun attach(editor: CodeEditor) {
        this.editor = editor
        editor.registerHighlightTextProvider(this)
    }

    /** Neue Liste übernehmen; neu zeichnen nur bei Änderung. */
    fun update(editor: CodeEditor, list: List<TextDecoration>) {
        if (list == decorations) return
        decorations = list
        editor.invalidateHighlightTexts()
    }

    override fun provideHighlightTexts(container: HighlightTextContainer) {
        val content = editor?.text ?: return
        val length = content.length
        val indexer = content.indexer
        decorations.forEach { d ->
            if (d.start < 0 || d.end > length || d.start >= d.end) return@forEach
            val a = indexer.getCharPosition(d.start)
            val b = indexer.getCharPosition(d.end)
            container.add(
                HighlightTextContainer.HighlightText(
                    a.line, a.column, b.line, b.column,
                    ConstColor(d.background),
                    ConstColor(d.border),
                )
            )
        }
    }
}
