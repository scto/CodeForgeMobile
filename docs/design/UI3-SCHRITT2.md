# UI3 – Schritt 2: Editor-Inhalt, Terminal, XML-Theme, App-Fenster

**Stand 2026-12-06:** Teil A, B und D umgesetzt. XML-Farben liegen in `libs/termux-app/src/main/res/values*/colors_ui3.xml`
(erzeugt aus `ThemeEngine.roles(ThemeSpec.CODEFORGE, isDark)`), Maße in `dimens_ui3.xml`, Sitzungs-Tabs in
`TerminalSessionTabsController`. A.4 über `UiColorsBridge` (App veröffentlicht das Schema, `TermuxActivity.applyCodeForgeColors()`). Teil C app-seitig: Vervollständigung und Textaktionen als erhöhte Fläche mit Haarlinie und Radius 8, Farben aus
dem Editor-Theme abgeleitet (`applyUi3PopupColors`, `CfTextActionWindow`); Hover/Signatur sind Compose-Sheets (UI3).
Der Sora-Fork bleibt unverändert.

Schritt 2 betrifft Teile, die **nicht** über `MaterialTheme` laufen. Erst nach Stufe 1–4 und eigener Freigabe.
Vorschau: `screenshots/ui3_terminal_dark.png`, `screenshots/ui3_workspace_editor_dark.png`.

---

## Teil A – XML-Theme der App (Voraussetzung für Teil B)

**Problem heute:** `Theme.CodeForge` (XML) erbt Material-3-Standardfarben (Lila). Termux-Activity, System-
Dialoge, Startbildschirm und Kontextmenüs aus Views zeigen daher nicht die CodeForge-Farben und nicht die
UI3-Formen.

Schritte:
1. `app/src/main/res/values/colors_ui3.xml` + `values-night/colors_ui3.xml` mit den Rollen des Standard-Schemas
   (aus `ThemeEngine.roles(ThemeSpec.CODEFORGE, isDark)` erzeugen – Skript `scripts/gen_xml_colors.py`,
   Entwurf im Archiv `xml/values/colors_ui3.xml`).
2. `themes.xml` (Entwurf `xml/values/themes.xml`): `colorPrimary`, `colorSurface*`, `colorOutlineVariant` auf diese
   Farben; `shapeAppearanceCornerSmall` 8 dp, `Medium` 12 dp, `Large` 16 dp; `textAppearance*` auf die
   UI3-Größen; Termux-Attribute auf UI3-Werte (siehe Datei).
3. `dimens_ui3.xml` (Entwurf `xml/values/dimens_ui3.xml`) für alle XML-Layouts.
4. Laufzeit-Angleichung an Nutzer-Themes (Dynamic Color, Extension-Theme): Activities, die Views zeigen,
   setzen beim Start Farben per Code: `UiColorsBridge.apply(activity, colorScheme)` (Compose-ColorScheme →
   `window.statusBarColor`, Hintergrund, Termux-Attribute über eigene Setter). Ohne das sieht das Terminal bei
   Nutzer-Themes „falsch“ aus.
5. Prüfen: Startbildschirm, Termux-Fenster, Datei-Auswahldialoge des Systems hell/dunkel.

## Teil B – Terminal (Termux, `libs/termux-app`)

| Teil | Heute | UI3 | Datei |
|---|---|---|---|
| Compose-Hülle | `TopAppBar` 64 dp | `SettingsTopBar` 48 dp + Haarlinie | `feature/terminal/TerminalScreen.kt` |
| Sitzungen | Drawer links (240 dp, ListView) | Sitzungs-Tabs oben 40 dp (Name, ✕ am aktiven, „+“), Drawer bleibt für viele Sitzungen | `activity_termux.xml`, `TermuxSessionsListViewController.java`, neu `view_terminal_session_tabs.xml` |
| Sitzungszeile im Drawer | Text-Zeile | 48 dp, Kachel 28 (Shell-Icon), Titel 13 sp, Untertitel Prozess 11 sp | `item_terminal_sessions_list.xml` |
| Drawer-Buttons | TextButtons GROSS | `MaterialButton` Tonal 36 dp Radius 8, normale Schreibweise | `activity_termux.xml` |
| Extra-Tasten | flach, transparent | Kacheln 36 dp, Radius 8, `elevated`, aktiv brand 14 %, Mono 13 sp, 4 dp Abstand | Theme-Attribute + `ExtraKeysView` Hintergrund-Drawable |
| Text-Eingabe | EditText | gefüllt 40 dp Radius 8 | `view_terminal_toolbar_text_input.xml` |
| Terminal-Text | Termux-Farben | **unverändert** | – |

Konkrete Schritte:
1. Teil A erledigt.
2. `drawable/cf_key_bg.xml` (Entwurf `xml/drawable/cf_key_bg.xml`): Selector mit Radius 8, Fläche
   `?attr/colorSurfaceContainerHigh`, gedrückt `?attr/colorSurfaceContainerHighest`.
3. `ExtraKeysView`: Button-Hintergrund auf `cf_key_bg`, Margin 2 dp, Höhe aus `@dimen/cf_key`; aktive
   Modifikatoren über bestehende Attribute `extraKeysButtonActiveTextColor=?attr/colorPrimary`,
   `extraKeysButtonActiveBackgroundColor` = primary 14 % (Farbe in `colors_ui3.xml`).
4. Sitzungs-Tabs: neue horizontale `RecyclerView` über dem `TerminalView`, Adapter nutzt die vorhandene
   Sitzungsliste des Services; Klick = `switchToSession`, ✕ = `removeFinishedSession`/Beenden-Dialog,
   „+“ = `addNewSession`. Bei > 6 Sitzungen scrollt die Leiste.
5. `TerminalScreen.kt`: `SettingsTopBar` statt `TopAppBar`; Aktionen „Neue Sitzung“, „Tastatur“, ⋮.
6. Prüfen: Hardware-Tastatur, Bildschirmtastatur, Extra-Tasten mit CTRL/ALT, Sitzungswechsel, Querformat,
   Schriftgröße per Pinch, Dunkel/Hell, Nutzer-Theme.

**Nicht tun:** `TerminalView`/`TerminalRenderer` ändern, Terminal nach Compose portieren, Terminal-Farben aus
`CfColors` ableiten, Animationen hinzufügen.

## Teil C – Editor-Inhalt (Sora-Fork)

Der Editor-Text bleibt beim TextMate-Theme. UI3 betrifft nur Elemente, die der Editor selbst zeichnet:

| Element | UI3 | Ort |
|---|---|---|
| Vervollständigungs-Popup | Panel-Fläche, Radius 8, Haarlinie, Zeilen 32 dp, Typ-Kachel 16 dp (Cyan/Indigo je Art), Detail rechts 11 sp | `EditorCompletionAdapter`/Layout im Sora-Fork bzw. App-Adapter |
| Signatur-/Hover-Popup | wie oben, Mono 12 sp, max. 6 Zeilen | `HoverSheet`/Sora `EditorDiagnosticTooltipWindow` |
| Textauswahl-Menü | Kacheln 32 dp in Leiste, Radius 8 | Sora `EditorTextActionWindow` |
| Zeilennummern/Faltung | Farben aus TextMate-Theme, Gutter-Trennlinie 1 dp `outlineVariant` | Sora-Farbschema-Mapping |
| Fehler-Unterstreichung | bleibt (Theme) | – |

Schritte: Sora-Fork (`scto/codeforgemobile-sora-editor`) – Popups erhalten Setter für Hintergrund, Rahmen,
Radius, Zeilenhöhe; App setzt sie aus `CfColors` beim Editor-Start (`SoraEditorStyle.applyUi3(editor, scheme)`).
Prüfen: Vervollständigung bei 200 Einträgen flüssig, Popup nicht außerhalb des Bildschirms, Querformat.

## Teil D – Startbildschirm, Launcher-Icon, Benachrichtigungen

Startbildschirm: Hintergrund canvas, Logo 96 dp; Benachrichtigungen (Build/Terminal-Service): kleines Icon
monochrom, Akzent `primary`. Launcher-Icon bleibt (Marke).

## Reihenfolge und Aufwand

A (S) → B (M) → C (M, im Sora-Fork) → D (S). Jeder Teil ein Commit + CI; B und C mit Gerätetest durch dich.
