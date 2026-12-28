# UI3-Migrationsplan – CodeForgeMobile vollständig auf das neue Design

Ziel: **jede** Oberfläche (App, alle Feature-Module, Seitenleisten-Werkzeuge, Plugins, Terminal, XML, Web-Store)
im Figma-UI3-Stil mit CodeForge-Farben. Jede Stufe ist einzeln lieferbar, baut grün und ist rückrollbar.
Fortschritt: `UI3-INVENTAR.md`. Ablauf je Screen: Skill `codeforge-ui3-migration`.

---

## Stufe 0 – Grundlagen (1 Commit, ohne sichtbare Änderung)

1. `CLAUDE.md` + `.claude/skills/*` + `docs/design/*` + `docs/plugins/*` ins Repo.
2. Neues Modul `:libs:ui3-kit` (Code im Archiv unter `code/libs/ui3-kit/`), in `settings.gradle.kts` eintragen.
3. `api(project(":libs:ui3-kit"))` in `:core:designsystem`, `:core:ui`, `:libs:plugin-ui-api`.
4. Plugin-SDK unverändert (enthält keine UI-Klassen); UI-Plugins im Repo erhalten `ui3-kit` über
   `plugin-ui-api`. SDK-Erweiterung um `plugin-ui-api` + `ui3-kit` und API-Level +1 → Stufe 5.
5. Prüfen: `:app:compileDebugKotlin`, Detekt, Plugin-SDK-Check, CI.

## Stufe 1 – Theme und zentrale Bausteine (1–2 Commits, sofort überall sichtbar)

1. `Typography.kt` (Kompakt + Standard), `Shapes.kt`, `CodeForgeTheme.kt` (Dichte, Formen, Statusfarben).
2. Proto `ThemeConfig.ui_density = 7` + Darstellung → „Darstellungsdichte“ (Kompakt/Standard).
3. `:core:ui` umstellen (Signaturen bleiben): `SettingsScaffold` (48-dp-Kopf + Haarlinie, canvas),
   `SettingsSectionLabel`, `SettingsGroup` (Karte Radius 12 + Rahmen), `SettingsDivider`, `SettingsLinkRow`,
   `SettingsSwitchRow` (Kachel 32, Zeile 56), `SettingsChipsRow` (CfChip), `SettingsTopBar` (48 dp).
4. Ergebnis: ~30 Einstellungsseiten, deklarative Plugin-Einstellungen, alle Dialoge/Sheets/Buttons/Felder
   (Formen + Typo) sind UI3. Prüfen: Sichtprüfung Einstellungs-Hub, Editor-Einstellungen, Terminal-Einstellungen,
   Darstellung, Über, Plugin-Einstellungen; hell/dunkel; Dichte beide; Schrift 130 %.

## Stufe 2 – Seitenleiste und Werkzeuge (je Werkzeug 1 Commit)

Reihenfolge nach Nutzung: **Git → Dateien → Suche → Plugins/Store → Asset Studio → Module → Layouts → Agent.**
Je Werkzeug: Spezifikation `screens/<name>.md`, Vorschau `screenshots/ui3_<name>_*.png`.

| Werkzeug | Konkrete Schritte |
|---|---|
| Rail + Panel-Rahmen (`app/WorkspaceDrawer.kt`) | Rail 56 dp canvas + Haarlinie; Items als 40-dp-Kacheln Radius 8, aktiv brand 14 % + Indikator 3 dp; Panel-Hintergrund `CfColors.panel` |
| Git (`GitPanel`, `ChangesTab`, `GraphTab`, `BranchesTab`, `StashTab`, `GitDialogs`, `DiffViewer`) | Kopf `CfPanelHeader`(Fetch/Pull/Push als `CfIconButton`) → Branch-Zeile (Badge + ↑↓) → `CfTabs` (Änderungen n · Graph · Branches · Stash n) → Änderungen in Abschnitten Staged/Unstaged, Zeile = Status-Badge (M/A/D/U) + Dateiname + Pfad 11 sp; Commit-Bereich unten: Feld 48 dp + `CfPrimaryButton`; Dialoge → `CfDialog`; Diff Mono 12 sp, ± Zeilen getönt |
| Dateien (`FileTreeRoute`) | Kopf mit Neu/Aktualisieren; Baumzeilen 32 dp, Einrückung 12 dp, Auswahl `hover` + 3-dp-Akzent; Git-Buchstabe rechts |
| Suche (`SearchScreen`) | `CfSearchField` + Ersetzen; Optionen als `CfIconButton(active)`; Treffer je Datei: `CfSectionHeader(datei, count)` + Zeilen Mono 12 sp mit hervorgehobenem Treffer (brand 20 %) |
| Plugins/Store | `StoreSidebarPanel` auf Kit-Bausteine (`CfPanelHeader`, `CfSearchField`, `CfListRow`, `CfBadge`) ; `StoreScreen` Karten laut `docs/design/Skills-Store.md` |
| Asset Studio (`AssetStudioPanel/Screen`) | `CfSegmentedControl` Icon/Drawable; Vorschau-Karte mit Schachbrett und Dichte-Stufen; `CfGroup` Einstellungen; Icon-Suche als Raster |
| Module (`ModuleMakerScreen`) | Formular: Typ als Segment, `CfField` Gradle-Pfad/Package, Datei-Vorschau Mono, Button unten fixiert; Ergebnis als `CfCard` mit Häkchen-Liste |
| Layouts (`LayoutDesigner*`) | `CfTabs` für Palette/Baum/Eigenschaften/XML/Probleme; Eigenschaften-Raster; Leinwand-Hintergrund canvas, Auswahl-Rahmen brand |
| Agent (`AgentScreen`) | Nachrichten als Karten, Tool-Aufrufe einklappbar, Eingabe unten 40 dp gefüllt |

## Stufe 3 – Vollbild-Screens

Willkommen (Projektkarten 2-spaltig ab 600 dp, Aktionen als `CfListRow`-Gruppe), Onboarding (Seiten mit 18-sp-
Titel, Fortschritt als Segmentpunkte), Projekt-Assistent (Gruppen bleiben, Felder in `CfField`), Projekt-Info,
Abhängigkeiten, SDK-Manager (`CfTabs` statt ScrollableTabRow, Zeilen mit Versions-Badge), Signieren,
Theme-Builder (nur Rahmen; Farbvorschauen bleiben), Hardcoded Strings, J2K/X2C-Dialoge, Compose-Vorschau
(nur Rahmen), Dependency-Updates, Store-Vollansicht.

## Stufe 4 – Arbeitsbereich und Editor-Chrome

`ProjectWorkspaceRoute` **ohne Signaturänderung** (Detekt-Baseline): Kopfzeile 48 dp; Editor-Tabs als `CfTabs`-Stil
mit Schließen-✕ am aktiven Tab; Brotkrumen; `EditorSymbolBar` Tasten als 32-dp-Kacheln; `WorkspaceBottomBar`/
`BuildPanel`/`DebugBottomSheet` mit `CfBottomPanelHeader` + `CfTabs` (Ausgabe · Probleme n · Logcat · Tests);
alle Editor-Sheets (Befehlspalette, Quick-Fix, Referenzen, Outline, Hover, KI) mit `CfPanelHeader` im Sheet,
Zeilen `CfListRow`, Suche `CfSearchField`.

## Stufe 5 – Plugins

Plugin-SDK um `plugin-ui-api` + `ui3-kit` erweitern (`build_plugin_sdk.py`, API 6, `make_plugin_templates.py`);
`plugins/templates/code-plugin` und alle `plugins/code/*` auf Kit-Bausteine (eigene Farben raus), Plugin-Fenster in der App
(`PluginFullScreen`, `PluginToolWindowSheet`) mit `CfPanelHeader`. Leitfaden veröffentlichen
(`docs/plugins/oberflaechen-ui3.md` → Doku-Seite), Store-Review-Prüfliste aktivieren.

Stand 2026-12-28: erledigt – `plugins/code/*` und Plugin-Fenster sind UI3; neue Vorlage „Plugin · Code mit Oberfläche
(UI3)“ mit `codeforge-plugin-ui-sdk.jar` (`plugin-ui-api` + `ui3-kit`, `build_plugin_sdk.py --ui`). Frühere Begründung
der Zurückstellung (bleibt für die übrigen Vorlagen gültig): SDK-Erweiterung um
`plugin-ui-api` + `ui3-kit` (API 6). Grund: Die SDK-Vorlagen sind schlanke Kotlin/JVM-Projekte; Oberflächen brauchen
Android-Bibliothek + Compose (schwerer, langsamer Build im Terminal). Umsetzung als zusätzliche Vorlage „Plugin · Code
mit Oberfläche“, sobald externe UI-Plugins anstehen; die bestehenden Vorlagen bleiben.

## Schritt 2 – Editor-Inhalt, Terminal, XML (eigene Freigabe)

Siehe `UI3-SCHRITT2.md`.

## Stufe 6 – Web

`store-site/` und Doku-Seite: CSS-Variablen aus `Skills-Store.md` §9 mit CodeForge-Farben (Indigo/Cyan statt Figma-
Blau/Lila), Karten/Chips/Kopf wie App.

---

## Definition of Done (gesamt)

- Inventar: alle Zeilen „UI3“ (Ausnahmen begründet).
- Kein `TopAppBar(`/`LargeTopAppBar(` außerhalb von `:core:ui`; kein `ListItem(`; `Color(0x` nur in Editor/
  Terminal/Theme-Builder/Vorschau/Kategorie-Kacheln.
- Detekt-Regel (optional, Stufe 6): eigene Regel/`ForbiddenImport` für `LargeTopAppBar`, `ListItem`.
- Sichtprüfung: 360 dp Telefon hell/dunkel, Dichte Standard, Schrift 200 %, Tablet 840 dp.
- CHANGELOG je Stufe (Geändert / Changed), Release erst nach Stufe 2 oder 3 (Nutzer-Rückmeldung).

## Grober Aufwand

Stufe 0+1: 1 Durchgang · Stufe 2: 3–4 Durchgänge · Stufe 3: 3 Durchgänge · Stufe 4: 2–3 · Stufe 5: 1–2 ·
Schritt 2: 2–3 · Stufe 6: 1.
