// Modul: :feature:themebuilder
package com.codeforge.feature.themebuilder

import androidx.compose.runtime.Immutable
import com.codeforge.libs.theme_kit.ColorRoles
import com.codeforge.libs.theme_kit.ThemeContrast
import com.codeforge.libs.theme_kit.ThemeEngine
import com.codeforge.libs.theme_kit.ThemeInsights
import com.codeforge.libs.theme_kit.ThemeSpec
import com.codeforge.libs.theme_kit.ThemeSpecVersion
import com.codeforge.libs.theme_kit.ThemeStyle

/** Vorschau: hell, dunkel oder geteilt (links hell, rechts dunkel). */
enum class PreviewMode { LIGHT, DARK, SPLIT }

/** Reiter über der Vorschau (wie im MaterialKolor-Builder). */
enum class BuilderTab { APP, COMPONENTS, ROLES, PALETTES, CONTRAST, TYPOGRAPHY, SHAPES, GRADIENTS, EXTENSIONS }

/** Was beim Mischen erhalten bleibt: der Stil und die eigenen Paletten (sonst werden sie zurückgesetzt). */
enum class ShuffleLock { STYLE, OVERRIDES }

/** Export-Format. */
enum class ExportFormat { THEME_KT, MATERIAL_KOLOR, COMPOSE, XML, JSON }

/** Optional überschreibbare Paletten. */
enum class OverrideSlot { SECONDARY, TERTIARY, NEUTRAL, NEUTRAL_VARIANT, ERROR }

/** Ein Ziel im Projekt, in das das Theme übernommen werden kann. */
@Immutable
data class TargetItem(val id: String, val isCompose: Boolean, val module: String, val detail: String, val selected: Boolean)

/** Eine geplante Dateiänderung für die Anzeige. */
@Immutable
data class ChangeItem(val path: String, val isNew: Boolean, val added: Int, val removed: Int, val preview: String)

/** Hinweis zur Übernahme (Text wird in der UI aufgelöst). */
@Immutable
sealed interface NoteItem {
    /** `Theme.kt` ohne erkennbare Schemata. */
    data class SchemesNotFound(val path: String) : NoteItem

    /** `dynamicColor` ausgeschaltet. */
    data class DynamicColorOff(val path: String) : NoteItem

    /** App-Style nicht gefunden. */
    data class StyleMissing(val style: String) : NoteItem

    /** Kein Material3-Parent. */
    data class LimitedFamily(val style: String) : NoteItem
}

/** Vorschau der Übernahme. */
@Immutable
data class PlanUi(val changes: List<ChangeItem>, val notes: List<NoteItem>, val computing: Boolean = false)

/**
 * Zustand des Theme-Builders.
 *
 * @property projectRoot Projektordner; `null` = ohne Projekt geöffnet (nur „Als App-Farbschema“).
 * @property projectName Ordnername des Projekts für die Titelzeile.
 * @property spec aktuell gestaltetes Theme.
 * @property seedText Inhalt des Hex-Feldes (kann beim Tippen ungültig sein).
 * @property light hell erzeugte Rollen (für Vorschau und Rollenliste).
 * @property dark dunkel erzeugte Rollen.
 * @property previewMode Vorschau hell, dunkel oder geteilt.
 * @property tab Reiter über der Vorschau.
 * @property hct HCT-Werte der Grundfarbe.
 * @property primaryCalmer Primärfarbe deutlich ruhiger als die Grundfarbe (Hinweis anzeigen).
 * @property styleSwatches Musterfarben je Stil für die Stil-Auswahl.
 * @property palettes Tonalpaletten des Schemas.
 * @property locks beim Mischen beibehaltene Einstellungen.
 * @property canUndo es gibt einen vorherigen Stand.
 * @property export geöffnetes Export-Format (`null` = geschlossen).
 * @property imageSeeds Grundfarben-Vorschläge aus einem gewählten Bild.
 * @property targets gefundene Übernahme-Ziele im Projekt.
 * @property scanning Projekt wird durchsucht.
 * @property plan Vorschau der Übernahme; `null` = geschlossen.
 * @property busy Übernahme oder Installation läuft.
 */
@Immutable
data class ThemeBuilderUiState(
    val projectRoot: String? = null,
    val projectName: String = "",
    val spec: ThemeSpec = ThemeSpec.CODEFORGE,
    val seedText: String = ThemeSpec.CODEFORGE_SEED,
    val light: ColorRoles = ThemeEngine.roles(ThemeSpec.CODEFORGE, isDark = false),
    val dark: ColorRoles = ThemeEngine.roles(ThemeSpec.CODEFORGE, isDark = true),
    val previewMode: PreviewMode = PreviewMode.LIGHT,
    val tab: BuilderTab = BuilderTab.APP,
    val hct: ThemeInsights.HctValues? = ThemeInsights.hct(ThemeSpec.CODEFORGE_SEED),
    val primaryCalmer: Boolean = false,
    val styleSwatches: Map<ThemeStyle, List<Int>> = emptyMap(),
    val palettes: List<ThemeInsights.Palette> = emptyList(),
    val locks: Set<ShuffleLock> = emptySet(),
    val canUndo: Boolean = false,
    val export: ExportFormat? = null,
    val imageSeeds: List<Int> = emptyList(),
    val targets: List<TargetItem> = emptyList(),
    val scanning: Boolean = false,
    val plan: PlanUi? = null,
    val busy: Boolean = false,
) {
    /** Vorschau dunkel (nur im Modus „Dunkel“; „Geteilt“ zeigt beide). */
    val previewDark: Boolean get() = previewMode == PreviewMode.DARK

    /** Rollen der aktuell angezeigten Helligkeit. */
    val shown: ColorRoles get() = if (previewDark) dark else light
}

/** Aktionen des Nutzers. */
sealed interface ThemeBuilderUiEvent {
    /** Text im Hex-Feld der Grundfarbe geändert. */
    data class SeedTextChanged(val text: String) : ThemeBuilderUiEvent

    /** Typografie, Formen, Verläufe, eigene Farben oder Code-Optionen geändert (ganze Spezifikation). */
    data class DesignEdited(val spec: ThemeSpec) : ThemeBuilderUiEvent

    /** Grundfarbe gewählt (Farbwähler, Schnellauswahl, Bild). */
    data class SeedPicked(val hex: String) : ThemeBuilderUiEvent

    /** Palettenstil gewählt. */
    data class StyleSelected(val style: ThemeStyle) : ThemeBuilderUiEvent

    /** Kontrast gewählt. */
    data class ContrastSelected(val contrast: ThemeContrast) : ThemeBuilderUiEvent

    /** Eigene Palette gesetzt (`null` = wieder ableiten). */
    data class OverrideChanged(val slot: OverrideSlot, val hex: String?) : ThemeBuilderUiEvent

    /** Vorschau hell/dunkel umgeschaltet. */
    data class PreviewModeChanged(val dark: Boolean) : ThemeBuilderUiEvent

    /** Vorschau-Modus gewählt. */
    data class PreviewModeSelected(val mode: PreviewMode) : ThemeBuilderUiEvent

    /** Reiter gewählt. */
    data class TabSelected(val tab: BuilderTab) : ThemeBuilderUiEvent

    /** Spezifikation gewählt. */
    data class SpecVersionSelected(val version: ThemeSpecVersion) : ThemeBuilderUiEvent

    /** Reines Schwarz im dunklen Schema ein/aus. */
    data class AmoledToggled(val enabled: Boolean) : ThemeBuilderUiEvent

    /** Zufällige Grundfarbe (und Stil/Kontrast, wenn nicht gesperrt). */
    data object Shuffle : ThemeBuilderUiEvent

    /** Sperre beim Mischen an/aus. */
    data class LockToggled(val lock: ShuffleLock) : ThemeBuilderUiEvent

    /** Letzte Änderung zurücknehmen. */
    data object Undo : ThemeBuilderUiEvent

    /** Export öffnen (`null` = schließen). */
    data class ShowExport(val format: ExportFormat?) : ThemeBuilderUiEvent

    /** Theme-Beschreibung (JSON) oder Farbe aus der Zwischenablage einfügen. */
    data class Paste(val text: String) : ThemeBuilderUiEvent

    /** Pixel eines gewählten Bildes (verkleinert), für Grundfarben-Vorschläge. */
    class ImagePixels(val pixels: IntArray) : ThemeBuilderUiEvent

    /** Zurück auf den CodeForge-Standard bzw. das gespeicherte Projekt-Theme. */
    data object Reset : ThemeBuilderUiEvent

    /** „Ins Projekt übernehmen“: Ziele suchen und Änderungen berechnen. */
    data object OpenPlan : ThemeBuilderUiEvent

    /** Ziel an/aus. */
    data class TargetToggled(val id: String) : ThemeBuilderUiEvent

    /** Änderungen schreiben. */
    data object ConfirmApply : ThemeBuilderUiEvent

    /** Vorschau der Übernahme schließen. */
    data object DismissPlan : ThemeBuilderUiEvent

    /** Als App-Farbschema installieren und aktivieren. */
    data class InstallAsAppTheme(val name: String) : ThemeBuilderUiEvent
}

/** Einmalige Rückmeldungen. */
sealed interface ThemeBuilderEffect {
    /** Theme übernommen. */
    data class Applied(val files: Int, val backup: String?) : ThemeBuilderEffect

    /** Projekt nutzt das Theme bereits. */
    data object NothingToApply : ThemeBuilderEffect

    /** Gespeichertes Projekt-Theme geladen. */
    data object LoadedFromProject : ThemeBuilderEffect

    /** Als App-Farbschema installiert. */
    data class Installed(val name: String) : ThemeBuilderEffect

    /** Fehler mit Meldung. */
    data class Failed(val message: String) : ThemeBuilderEffect
}
