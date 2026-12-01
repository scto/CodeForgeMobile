// Modul: :libs:plugin-impl
package com.codeforge.libs.plugin_impl.ide

import com.codeforge.core.datastore.SettingsRepository
import com.codeforge.core.datastore.proto.EditorConfig
import com.codeforge.core.domain.config.IdeConfigRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Überträgt den Abschnitt `editor` aus settings.json/workspace.json in die Editor-Einstellungen der App, sobald er sich
 * ändert (Speichern der Datei). Bekannt: fontSize, tabSize, fontFamily, wordWrap, lineNumbers, minimap, stickyScroll,
 * formatOnSave (alle Sprachen). Die Datei hat Vorrang: beim App-Start und nach jedem Speichern gelten ihre Werte.
 */
@Singleton
class IdeConfigEditorSync @Inject constructor(
    private val config: IdeConfigRepository,
    private val settings: SettingsRepository,
) {
    /** Beobachtet die Konfiguration in [scope]; jede neue Fassung des Abschnitts `editor` wird übernommen. */
    fun start(scope: CoroutineScope) {
        scope.launch {
            config.config.map { it.editor }
                .filter { it.isNotEmpty() }
                .distinctUntilChanged()
                .collect { values -> runCatching { settings.updateEditor { apply(it, values) } } }
        }
    }

    /** Wendet [values] auf [current] an; unbekannte oder ungültige Werte bleiben unberücksichtigt. */
    internal fun apply(current: EditorConfig, values: Map<String, String>): EditorConfig = current.toBuilder().apply {
        values["fontSize"]?.toIntOrNull()?.takeIf { it in FONT_RANGE }?.let { fontSize = it }
        values["tabSize"]?.toIntOrNull()?.takeIf { it in TAB_RANGE }?.let { tabSize = it }
        values["fontFamily"]?.takeIf { it.isNotBlank() }?.let { fontFamily = it }
        values["wordWrap"]?.toBooleanStrictOrNull()?.let { wordWrap = it }
        values["lineNumbers"]?.toBooleanStrictOrNull()?.let { lineNumbersHidden = !it }
        values["minimap"]?.toBooleanStrictOrNull()?.let { minimapEnabled = it }
        values["stickyScroll"]?.toBooleanStrictOrNull()?.let { stickyScrollEnabled = it }
        values["formatOnSave"]?.toBooleanStrictOrNull()?.let {
            formatOnSaveKotlin = it
            formatOnSaveJava = it
            formatOnSaveXml = it
            formatOnSaveJson = it
        }
    }.build()

    private companion object {
        val FONT_RANGE = 6..48
        val TAB_RANGE = 1..16
    }
}
