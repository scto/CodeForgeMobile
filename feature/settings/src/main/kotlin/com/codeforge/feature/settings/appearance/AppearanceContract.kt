// Modul: :feature:settings
package com.codeforge.feature.settings.appearance

import androidx.compose.runtime.Immutable
import com.codeforge.core.datastore.proto.ThemeMode
import com.codeforge.core.domain.extension.ExtensionIconTheme
import com.codeforge.core.domain.extension.ExtensionLanguagePack

/**
 * Ein Farbschema zur Auswahl: CodeForge-Standard (`pluginId` leer) oder eine Plugin-Familie mit ihren
 * Hell-/Dunkel-Varianten.
 *
 * @property id Plugin und Familienname (`""` = CodeForge-Standard).
 * @property pluginId Plugin des Farbschemas (leer = CodeForge).
 * @property label Anzeigename der Familie ohne Hell/Dunkel-Zusatz.
 * @property key Schlüssel, der beim Auswählen gespeichert wird.
 * @property swatches Primär, Tertiär und Fläche zur Anzeige (ARGB).
 * @property hasLight Familie hat eine helle Variante.
 * @property hasDark Familie hat eine dunkle Variante.
 */
@Immutable
data class SchemeOption(
    val id: String,
    val pluginId: String,
    val label: String,
    val key: String,
    val swatches: List<Int>,
    val hasLight: Boolean,
    val hasDark: Boolean,
)

/** Zustand der Seite Erscheinungsbild. */
@Immutable
data class AppearanceUiState(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val dynamicSupported: Boolean = false,
    /** [SchemeOption.id] der aktuellen Auswahl; leer = CodeForge-Standard. */
    val selectedSchemeId: String = "",
    val schemes: List<SchemeOption> = emptyList(),
    val iconThemes: List<ExtensionIconTheme> = emptyList(),
    val iconThemeId: String = "",
    /** Darstellungsdichte: "" = kompakt (UI3), "standard" = größer. */
    val uiDensity: String = "",
    val languagePacks: List<ExtensionLanguagePack> = emptyList(),
    val languagePackId: String = "",
    /** Ausgabefenster an (global, auch für Gradle). */
    val outputWindowEnabled: Boolean = true,
    /** Position des Ausgabefensters: 0 oben, 1 Mitte, 2 unten. */
    val outputWindowPosition: Int = 0,
    /** Anzahl Zeilen im Ausgabefenster und im Build-Panel (200–50000). */
    val outputHistoryLines: Int = 2_000,
    val loading: Boolean = true,
)

/** Aktionen der Seite Erscheinungsbild. */
sealed interface AppearanceUiEvent {
    /** Hell/Dunkel/System. */
    data class ModeSelected(val mode: ThemeMode) : AppearanceUiEvent

    /** Ausgabefenster an/aus. */
    data object OutputWindowToggled : AppearanceUiEvent

    /** Position des Ausgabefensters (0 oben, 1 Mitte, 2 unten). */
    data class OutputWindowPositionSelected(val position: Int) : AppearanceUiEvent

    /** Zeilen im Ausgabefenster. */
    data class OutputHistorySelected(val lines: Int) : AppearanceUiEvent

    /** Dynamische Farben an/aus. */
    data object DynamicToggled : AppearanceUiEvent

    /** Farbschema gewählt (leerer Schlüssel = CodeForge-Standard). */
    data class SchemeSelected(val key: String) : AppearanceUiEvent

    /** Icon-Paket (leer = Standard). */
    data class IconThemeSelected(val key: String) : AppearanceUiEvent

    /** Dichte gewählt ("" oder "standard"). */
    data class DensitySelected(val value: String) : AppearanceUiEvent

    /** Sprachpaket (leer = App-Sprache). */
    data class LanguagePackSelected(val key: String) : AppearanceUiEvent
}
