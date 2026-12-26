// Modul: :feature:editor
package com.codeforge.feature.editor

/**
 * Editor-Darstellung je Ordner (Vorbild VS Code): Schlüssel des Abschnitts `editor` aus
 * `<ordner>/.codeforge/workspace.json` gelten für Dateien in diesem Ordner, ohne die App-Einstellungen zu ändern.
 * Namen wie in settings.json (`fontSize`, `tabSize`, `wordWrap`, `hardTabs`, `minimap` …); ungültige Werte zählen nicht.
 */
internal object FolderEditorOverrides {
    private const val MAX_TAB = 8
    private const val MIN_FONT = 6
    private const val MAX_FONT = 48
    private const val MIN_SPACING = 80
    private const val MAX_SPACING = 300
    private const val MAX_STICKY = 20

    private val BOOLEANS: Map<String, (EditorDisplaySettings, Boolean) -> EditorDisplaySettings> = mapOf(
        "wordWrap" to { s, v -> s.copy(wordWrap = v) },
        "wordWrapText" to { s, v -> s.copy(txtWordWrap = v) },
        "hardTabs" to { s, v -> s.copy(softTabs = !v) },
        "minimap" to { s, v -> s.copy(minimapEnabled = v) },
        "stickyScroll" to { s, v -> s.copy(stickyScrollEnabled = v) },
        "showNonPrintable" to { s, v -> s.copy(showNonPrintableChars = v) },
        "ligatures" to { s, v -> s.copy(fontLigatures = v) },
        "codeFolding" to { s, v -> s.copy(codeFoldingEnabled = v) },
        "rainbowBrackets" to { s, v -> s.copy(rainbowBracketsEnabled = v) },
        "autoClosePairs" to { s, v -> s.copy(symbolPairAutocompleteEnabled = v) },
        "lineNumbers" to { s, v -> s.copy(showLineNumbers = v) },
        "indentGuides" to { s, v -> s.copy(indentGuides = v) },
        "currentLineHighlight" to { s, v -> s.copy(highlightCurrentLine = v) },
        "inlayHints" to { s, v -> s.copy(inlayHints = v) },
        "colorPreviews" to { s, v -> s.copy(colorPreviewsEnabled = v) },
    )

    private val NUMBERS: Map<String, (EditorDisplaySettings, Int) -> EditorDisplaySettings> = mapOf(
        "tabSize" to { s, v -> if (v in 1..MAX_TAB) s.copy(tabSize = v) else s },
        "fontSize" to { s, v -> if (v in MIN_FONT..MAX_FONT) s.copy(fontSizeSp = v.toFloat()) else s },
        "lineSpacingPercent" to { s, v -> if (v in MIN_SPACING..MAX_SPACING) s.copy(lineSpacingPercent = v) else s },
        "stickyScrollMaxLines" to { s, v -> if (v in 1..MAX_STICKY) s.copy(stickyScrollMaxLines = v) else s },
    )

    /** [base] mit den Werten aus [values]. */
    fun apply(base: EditorDisplaySettings, values: Map<String, String>): EditorDisplaySettings =
        values.entries.fold(base) { acc, (key, raw) ->
            val value = raw.trim()
            BOOLEANS[key]?.let { f -> value.toBooleanStrictOrNull()?.let { f(acc, it) } }
                ?: NUMBERS[key]?.let { f -> value.toFloatOrNull()?.toInt()?.let { f(acc, it) } }
                ?: acc
        }
}
