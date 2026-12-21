// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.datastore.proto.EditorConfig
import com.codeforge.core.domain.config.EditorConfigKey
import com.codeforge.core.domain.config.EditorConfigKeys
import com.codeforge.core.domain.config.EditorKeyType

/**
 * Verbindet die Schlüssel aus [EditorConfigKeys] mit den Feldern von [EditorConfig]. Genutzt von settings.json /
 * workspace.json (`editor`, [IdeConfigEditorSync]) und der Plugin-API (`editor.<key>`, [IdeSettingsAccessImpl]).
 * „…_disabled“-Felder werden positiv gelesen und geschrieben.
 */
internal object EditorBindings {
    /** Lesen und Schreiben eines Felds. */
    class Binding(val read: EditorConfig.() -> String, val write: EditorConfig.Builder.(String) -> Unit)

    @Suppress("LongMethod")
    private val BINDINGS: Map<String, Binding> = mapOf(
        "fontSize" to number("fontSize", { fontSize }) { setFontSize(it) },
        "fontFamily" to Binding({ fontFamily }) { setFontFamily(it) },
        "ligatures" to inverted({ fontLigaturesDisabled }) { setFontLigaturesDisabled(it) },
        "lineSpacingPercent" to number("lineSpacingPercent", { lineSpacingPercent }) { setLineSpacingPercent(it) },
        "lineNumbers" to inverted({ lineNumbersHidden }) { setLineNumbersHidden(it) },
        "pinLineNumbers" to flag({ pinLineNumbers }) { setPinLineNumbers(it) },
        "lineNumberClickSelectsLine" to flag({ lineNumberClickSelectsLine }) { setLineNumberClickSelectsLine(it) },
        "currentLineHighlight" to inverted({ currentLineHighlightDisabled }) { setCurrentLineHighlightDisabled(it) },
        "indentGuides" to inverted({ indentGuidesDisabled }) { setIndentGuidesDisabled(it) },
        "rainbowBrackets" to flag({ rainbowBracketsEnabled }) { setRainbowBracketsEnabled(it) },
        "showNonPrintable" to flag({ showNonPrintableChars }) { setShowNonPrintableChars(it) },
        "colorPreviews" to inverted({ colorPreviewsDisabled }) { setColorPreviewsDisabled(it) },
        "rulerColumn" to Binding({ rulerColumn.toString() }) { setRulerColumn(it.toInt()) },
        "minimap" to flag({ minimapEnabled }) { setMinimapEnabled(it) },
        "scrollbars" to inverted({ scrollbarsHidden }) { setScrollbarsHidden(it) },
        "stickyScroll" to flag({ stickyScrollEnabled }) { setStickyScrollEnabled(it) },
        "stickyScrollMaxLines" to number("stickyScrollMaxLines", { stickyScrollMaxLines }) { setStickyScrollMaxLines(it) },
        "wordWrap" to flag({ wordWrap }) { setWordWrap(it) },
        "wordWrapText" to flag({ txtWordWrap }) { setTxtWordWrap(it) },
        "tabSize" to number("tabSize", { tabSize }) { setTabSize(it) },
        "hardTabs" to flag({ hardTabs }) { setHardTabs(it) },
        "autoClosePairs" to flag({ symbolPairAutocompleteEnabled }) { setSymbolPairAutocompleteEnabled(it) },
        "backspaceDeletesTab" to inverted({ backspaceDeletesTabDisabled }) { setBackspaceDeletesTabDisabled(it) },
        "deleteEmptyLineFast" to inverted({ deleteEmptyLineFastDisabled }) { setDeleteEmptyLineFastDisabled(it) },
        "icuWordSelection" to inverted({ icuWordSelectionDisabled }) { setIcuWordSelectionDisabled(it) },
        "keyboardSuggestions" to flag({ keyboardSuggestions }) { setKeyboardSuggestions(it) },
        "hideSoftKeyboardWithHardwareKeyboard" to flag({ disableSoftKeyboardWithHardwareKeyboard }) {
            setDisableSoftKeyboardWithHardwareKeyboard(it)
        },
        "desktopShortcuts" to flag({ desktopShortcutsEnabled }) { setDesktopShortcutsEnabled(it) },
        "doubleShiftPalette" to flag({ doubleShiftPalette }) { setDoubleShiftPalette(it) },
        "symbolBar" to inverted({ symbolBarHidden }) { setSymbolBarHidden(it) },
        "cursorAnimation" to inverted({ cursorAnimationDisabled }) { setCursorAnimationDisabled(it) },
        "cursorBlink" to inverted({ cursorBlinkDisabled }) { setCursorBlinkDisabled(it) },
        "magnifier" to flag({ magnifierEnabled }) { setMagnifierEnabled(it) },
        "pinchZoom" to flag({ pinchToZoomEnabled }) { setPinchToZoomEnabled(it) },
        "hoverOnTap" to inverted({ hoverOnTapDisabled }) { setHoverOnTapDisabled(it) },
        "codeFolding" to inverted({ codeFoldingDisabled }) { setCodeFoldingDisabled(it) },
        "foldMarksAsLines" to flag({ foldMarksAsLines }) { setFoldMarksAsLines(it) },
        "inlayHints" to inverted({ inlayHintsDisabled }) { setInlayHintsDisabled(it) },
        "treeSitter" to flag({ useTreeSitter }) { setUseTreeSitter(it) },
        "projectIndexing" to inverted({ projectIndexingDisabled }) { setProjectIndexingDisabled(it) },
        "lspMaxSessions" to number("lspMaxSessions", { lspMaxConcurrentSessions }) { setLspMaxConcurrentSessions(it) },
        "lspIdleTimeoutMinutes" to number("lspIdleTimeoutMinutes", { lspIdleTimeoutMinutes }) { setLspIdleTimeoutMinutes(it) },
        "javaToKotlin" to inverted({ j2KDisabled }) { setJ2KDisabled(it) },
        "xmlToCompose" to inverted({ x2CDisabled }) { setX2CDisabled(it) },
        EditorConfigKeys.FORMAT_ON_SAVE to Binding({
            (formatOnSaveKotlin && formatOnSaveJava && formatOnSaveXml && formatOnSaveJson).toString()
        }) { v ->
            val on = v.toBooleanStrict()
            setFormatOnSaveKotlin(on).setFormatOnSaveJava(on).setFormatOnSaveXml(on).setFormatOnSaveJson(on)
        },
        "formatOnSave.kotlin" to flag({ formatOnSaveKotlin }) { setFormatOnSaveKotlin(it) },
        "formatOnSave.java" to flag({ formatOnSaveJava }) { setFormatOnSaveJava(it) },
        "formatOnSave.xml" to flag({ formatOnSaveXml }) { setFormatOnSaveXml(it) },
        "formatOnSave.json" to flag({ formatOnSaveJson }) { setFormatOnSaveJson(it) },
        "formatOnPaste" to flag({ formatOnPaste }) { setFormatOnPaste(it) },
        "readOnlyDefault" to flag({ readOnlyDefault }) { setReadOnlyDefault(it) },
        "engine" to Binding({ engine.ifEmpty { "sora" } }) { setEngine(it) },
    )

    /** Schlüssel ohne Bindung (für den Test, der beide Tabellen vergleicht). */
    fun unbound(): List<String> = EditorConfigKeys.ALL.map { it.key }.filterNot(BINDINGS::containsKey)

    /** Aktueller Wert von [key] als Text oder `null`, wenn unbekannt. */
    fun read(config: EditorConfig, key: String): String? = BINDINGS[key]?.read?.invoke(config)

    /**
     * Setzt [key] auf [raw], wenn der Wert zum Typ passt (Zahlenbereich, Auswahl, Wahrheitswert).
     * @return `false` bei unbekanntem Schlüssel oder ungültigem Wert (dann bleibt [builder] unverändert)
     */
    fun write(builder: EditorConfig.Builder, key: String, raw: String): Boolean {
        val entry = EditorConfigKeys.BY_KEY[key] ?: return false
        val binding = BINDINGS[key] ?: return false
        val value = normalize(entry, raw.trim()) ?: return false
        binding.write(builder, value)
        return true
    }

    private fun normalize(entry: EditorConfigKey, raw: String): String? {
        val text = raw.removeSurrounding("\"")
        return when (entry.type) {
            EditorKeyType.BOOLEAN -> text.lowercase().toBooleanStrictOrNull()?.toString()
            EditorKeyType.NUMBER -> text.toIntOrNull()?.takeIf { n -> entry.range?.let { n in it } ?: true }?.toString()
            EditorKeyType.CHOICE -> text.lowercase().takeIf { it in entry.options }
            EditorKeyType.TEXT -> text
        }
    }
}

private fun flag(read: EditorConfig.() -> Boolean, write: EditorConfig.Builder.(Boolean) -> Unit) =
    EditorBindings.Binding({ read().toString() }) { write(it.toBooleanStrict()) }

private fun inverted(read: EditorConfig.() -> Boolean, write: EditorConfig.Builder.(Boolean) -> Unit) =
    EditorBindings.Binding({ (!read()).toString() }) { write(!it.toBooleanStrict()) }

// 0 im Proto = Vorgabe der App; gelesen wird dann die Vorgabe aus der Schlüsseltabelle.
private fun number(key: String, read: EditorConfig.() -> Int, write: EditorConfig.Builder.(Int) -> Unit) =
    EditorBindings.Binding({ read().takeIf { it > 0 }?.toString() ?: EditorConfigKeys.BY_KEY.getValue(key).default }) { write(it.toInt()) }
