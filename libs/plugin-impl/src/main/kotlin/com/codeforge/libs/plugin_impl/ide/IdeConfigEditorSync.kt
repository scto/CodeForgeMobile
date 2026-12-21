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
 * ändert (Speichern der Datei). Bekannt sind alle Schlüssel aus [com.codeforge.core.domain.config.EditorConfigKeys].
 * Die Datei hat Vorrang: beim App-Start und nach jedem Speichern gelten ihre Werte.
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

    /** Wendet [values] auf [current] an; unbekannte oder ungültige Werte bleiben unberücksichtigt ([EditorBindings]). */
    internal fun apply(current: EditorConfig, values: Map<String, String>): EditorConfig = current.toBuilder().apply {
        values.forEach { (key, value) -> EditorBindings.write(this, key, value) }
    }.build()
}
