/**
 * Modul: :libs:plugin-api
 * @author Thomas Schmid
 */
package com.codeforge.libs.plugin_api

import com.codeforge.core.domain.extension.PluginPermissions
import com.codeforge.core.domain.extension.registry.ExtensionPoint

/*
 * API 9 (Entwurf): Werkbank aus Beiträgen – Plan `docs/dev/plugin-basis-refactoring-plan.md`, Phase 0.
 *
 * Alles Sichtbare der App soll ein Beitrag an einer dieser Andockstellen werden: Befehle, Aktionen (Menüs,
 * Symbolleisten), Ansichten (Rail, unteres Panel), Editoren, Themes und Layouts. Die mitgelieferten Funktionen nutzen
 * später dieselben Schnittstellen wie Drittanbieter-Plugins. Dieser Entwurf ändert noch kein Verhalten: Die App liest
 * die Andockstellen erst ab Phase 1 (Befehle, Aktionen) bzw. 2–4 (Ansichten, Editor, Themes, Layout). Bis die API-Stufe
 * 9 freigegeben ist, können sich Namen und Felder noch ändern.
 */

/** Ort, an dem eine Aktion erscheint. */
enum class WorkbenchActionLocation {
    /** Symbolleiste über dem Editor. */
    EDITOR_TOOLBAR,

    /** Kontextmenü im Editor (langes Drücken). */
    EDITOR_CONTEXT,

    /** Kontextmenü einer Datei im Dateibaum. */
    FILE_CONTEXT,

    /** Kopfzeile eines Panels (max. drei Symbole, Rest im ⋮-Menü). */
    PANEL_HEADER,

    /** Statusleiste unten. */
    STATUS_BAR,

    /** Kopfzeile des unteren Panels (Ausgabe, Probleme, Logcat, Tests). */
    BOTTOM_PANEL,
}

/** Ort einer Ansicht in der Werkbank. */
enum class WorkbenchViewLocation {
    /** Seitenleiste links (Rail-Symbol öffnet das Panel daneben). */
    RAIL,

    /** Reiter im unteren Panel. */
    BOTTOM_PANEL,

    /** Vollbild-Bildschirm (über die Befehlspalette oder ein Menü erreichbar). */
    SCREEN,
}

/** Lage der Werkbank, gegen die Verfügbarkeiten geprüft werden (wie `when`-Klauseln in VS Code). */
data class WorkbenchContext(
    /** Wurzel des offenen Workspace; `null` = kein Projekt offen. */
    val workspaceRoot: String?,
    /** Pfad der aktiven Datei; `null` = keine. */
    val activeFile: String?,
    /** Sprache der aktiven Datei (z. B. `kotlin`); `null` = unbekannt. */
    val languageId: String?,
    /** Ob ein Build läuft. */
    val isBuilding: Boolean = false,
    /** IDs der aktiven Plugins (für Bedingungen wie „nur mit Git-Plugin“). */
    val activePlugins: Set<String> = emptySet(),
)

/**
 * Befehl als Beitrag. Ersetzt schrittweise die zentrale Registrierung in `IdeBuiltinCommands`: Die Befehlspalette
 * zeigt nur Befehle, deren [isAvailable] erfüllt ist.
 */
interface CommandContribution {
    /** Eindeutige Befehls-ID, z. B. `myplugin.formatJson`; Kernbefehle beginnen mit `cfm.`. */
    val id: String

    /** Titel in der Befehlspalette. */
    val title: String

    /** Gruppe in der Befehlspalette (z. B. „Git“, „Build“); leer = „Plugin“. */
    val category: String get() = ""

    /** Symbolname (siehe `contributes.settings.icon`), `null` = keins. */
    val icon: String? get() = null

    /** Ob der Befehl in der Lage [context] angeboten wird. */
    fun isAvailable(context: WorkbenchContext): Boolean = true

    /** Führt den Befehl aus. */
    suspend fun run(args: CommandArgs)
}

/** Menü- oder Symbolleisteneintrag, der einen Befehl auslöst. */
data class ActionContribution(
    /** ID des Befehls ([CommandContribution.id]), den die Aktion auslöst. */
    val commandId: String,
    /** Ort der Aktion. */
    val location: WorkbenchActionLocation,
    /** Gruppe innerhalb des Orts (Trennlinien zwischen Gruppen). */
    val group: String = "",
    /** Reihenfolge innerhalb der Gruppe, kleiner = weiter vorn. */
    val order: Int = 0,
    /** Symbolname; `null` = Titel des Befehls als Text. */
    val icon: String? = null,
)

/**
 * Ansicht als Beitrag (ersetzt später die feste `DrawerSection`). Der Inhalt ist ein Werkzeugfenster aus
 * `:libs:plugin-ui-api` mit der ID [contentId]; so bleibt diese API frei von Compose.
 */
data class ViewContribution(
    /** Eindeutige ID der Ansicht. */
    val id: String,
    /** Titel (Panel-Kopf, Tooltip des Rail-Symbols). */
    val title: String,
    /** Symbolname für Rail oder Reiter. */
    val icon: String,
    /** Ort der Ansicht. */
    val location: WorkbenchViewLocation,
    /** ID des Werkzeugfensters, das den Inhalt zeichnet. */
    val contentId: String,
    /** Vorgabe der Reihenfolge; das Layout ([LayoutContribution]) kann sie überschreiben. */
    val order: Int = 0,
)

/** Offene Datei in einem Editor eines [EditorProvider]. */
interface EditorSession {
    /** Absoluter Pfad der Datei. */
    val path: String

    /** Aktueller Text. */
    fun text(): String

    /** Auswahl als Zeichenbereich (leer = Cursorposition). */
    fun selection(): IntRange

    /** Wendet [edit] an (rückgängig machbar). */
    fun apply(edit: TextEdit)

    /** Speichert die Datei; `false` bei einem Fehler. */
    suspend fun save(): Boolean
}

/**
 * Editor als Beitrag (Phase 3). Der Sora-Editor wird die erste Implementierung; ein Community-Editor meldet sich hier
 * an und wird für die Dateien genutzt, für die [priority] am höchsten ist.
 */
interface EditorProvider {
    /** Eindeutige ID, z. B. `cfm.editor.sora`. */
    val id: String

    /** Anzeigename (Auswahl „Öffnen mit …“). */
    val displayName: String

    /**
     * API 9: ID der Editor-Ansicht (`PluginUiPoints.EDITOR_VIEW` aus dem Plugin-UI-SDK) desselben Plugins, die den
     * Editor zeichnet. `null` = eingebauter Editor der App. Ab Vorrang 2 öffnet die App passende Dateien direkt damit,
     * sonst über „Öffnen mit …“ im Dateibaum.
     */
    val contentId: String? get() = null

    /** Vorrang für [path]: `0` = nicht zuständig, höher = bevorzugt (Standard-Editor: `1`). */
    fun priority(path: String): Int

    /** Öffnet [path]; der Inhalt wird über die Editor-Ansicht [contentId] gezeichnet. */
    suspend fun open(path: String): EditorSession
}

/**
 * Farbschema als Beitrag (Phase 4). [colors] nutzt die Material-3-Rollen wie `contributes.colorThemes` (`primary`,
 * `surface`, `onSurface`, `outlineVariant` …) als ARGB-Werte; dazu die Aliasse des Designsystems `brand` (primary),
 * `blueprint` (tertiary), `text` (onSurface), `textSecondary` (onSurfaceVariant) und `border` (outlineVariant).
 * Das Schema erscheint in der Theme-Auswahl unter dem Schlüssel `ext:<pluginId>/<id>`.
 */
data class ThemeContribution(
    /** Eindeutige ID. */
    val id: String,
    /** Anzeigename in der Theme-Auswahl. */
    val label: String,
    /** Ob es ein dunkles Schema ist. */
    val isDark: Boolean,
    /** Farben je Rolle (ARGB). Fehlende Rollen kommen aus dem Standard-Schema. */
    val colors: Map<String, Int>,
    /** API 9: Schrift der Oberfläche; `null` = Vorgabe der App. */
    val typography: ThemeTypography? = null,
    /** API 9: Eckenradien; `null` = Vorgabe der App. */
    val shapes: ThemeShapes? = null,
)

/**
 * Schrift eines Farbschemas (API 9). Ungültige Werte werden ignoriert.
 *
 * @property fontScale Faktor für alle Schriftgrößen (0.8 bis 1.4)
 * @property fontFamily Systemschrift: default, sans-serif, serif oder monospace
 * @property headingWeight Strichstärke für Überschriften und Titel (100 bis 900)
 */
data class ThemeTypography(
    val fontScale: Float? = null,
    val fontFamily: String? = null,
    val headingWeight: Int? = null,
)

/**
 * Eckenradien eines Farbschemas in dp (API 9), je 0–32. `null` = Vorgabe (6/8/12/16/16).
 *
 * @property extraSmall Chips, Badges
 * @property small Buttons, Felder
 * @property medium Karten
 * @property large Sheets, Dialoge
 * @property extraLarge große Flächen
 */
data class ThemeShapes(
    val extraSmall: Int? = null,
    val small: Int? = null,
    val medium: Int? = null,
    val large: Int? = null,
    val extraLarge: Int? = null,
)

/** Anordnung der Werkbank (Phase 4): Reihenfolge und Sichtbarkeit der Ansichten. */
data class LayoutContribution(
    /** Eindeutige ID. */
    val id: String,
    /** Anzeigename. */
    val label: String,
    /** IDs der Rail-Ansichten in dieser Reihenfolge; nicht genannte folgen nach [ViewContribution.order]. */
    val rail: List<String> = emptyList(),
    /** IDs der Reiter im unteren Panel in dieser Reihenfolge. */
    val bottomPanel: List<String> = emptyList(),
    /** Ausgeblendete Ansichten. */
    val hidden: Set<String> = emptySet(),
)

/** Ereignisse der Werkbank (Phase 3); erweitert die Ereignisse der API 3 um Editor und Workspace. */
sealed interface WorkbenchEvent {
    /** Datei in einem Editor geöffnet. */
    data class FileOpened(val path: String) : WorkbenchEvent

    /** Datei gespeichert. */
    data class FileSaved(val path: String) : WorkbenchEvent

    /** Datei geschlossen. */
    data class FileClosed(val path: String) : WorkbenchEvent

    /** Aktiver Editor gewechselt; `null` = keiner. */
    data class ActiveEditorChanged(val path: String?) : WorkbenchEvent

    /** Workspace geöffnet. */
    data class WorkspaceOpened(val root: String) : WorkbenchEvent

    /** Workspace geschlossen. */
    data class WorkspaceClosed(val root: String) : WorkbenchEvent

    /** Build beendet. */
    data class BuildFinished(val task: String, val success: Boolean) : WorkbenchEvent
}

/** Empfänger von [WorkbenchEvent]s. */
fun interface WorkbenchEventListener {
    /** Wird auf einem Hintergrund-Thread aufgerufen; lange Arbeit selbst auslagern. */
    fun onEvent(event: WorkbenchEvent)
}

/** API 9 (Entwurf): Andockstellen der Werkbank (siehe [PluginContext.register]). */
object WorkbenchPoints {
    /** Befehle. Berechtigung `commands`. */
    val COMMAND: ExtensionPoint<CommandContribution> = ExtensionPoint("workbench.command", PluginPermissions.COMMANDS)

    /** Menü- und Symbolleisteneinträge. Berechtigung `menus`. */
    val ACTION: ExtensionPoint<ActionContribution> = ExtensionPoint("workbench.action", PluginPermissions.MENUS)

    /** Ansichten (Rail, unteres Panel, Bildschirme). Berechtigung `ui`. */
    val VIEW: ExtensionPoint<ViewContribution> = ExtensionPoint("workbench.view", PluginPermissions.UI)

    /** Editoren. Berechtigung `editor`. */
    val EDITOR: ExtensionPoint<EditorProvider> = ExtensionPoint("workbench.editor", PluginPermissions.EDITOR)

    /** Farbschemata. Keine Berechtigung. */
    val THEME: ExtensionPoint<ThemeContribution> = ExtensionPoint("workbench.theme")

    /** Layouts. Keine Berechtigung. */
    val LAYOUT: ExtensionPoint<LayoutContribution> = ExtensionPoint("workbench.layout")

    /** Ereignisse der Werkbank. Berechtigung `project-events`. */
    val EVENTS: ExtensionPoint<WorkbenchEventListener> = ExtensionPoint("workbench.events", PluginPermissions.PROJECT_EVENTS)
}
