---
name: codeforge-sidebar-tools
description: UI3-Vorgaben für alle Werkzeuge der Seitenleiste von CodeForgeMobile – Dateien, Suche, Agent, Git, Module (Module Maker), Layouts (Layout-Designer), Asset Studio, Plugins/Store sowie Theme, Projekt-Info und Abhängigkeiten. Laden, wenn eines dieser Werkzeuge gebaut oder umgestellt wird.
---

# Seitenleisten-Werkzeuge

Gemeinsames Gerüst (siehe `codeforge-workspace-shell`):
`CfPanelHeader` → optional `CfToolbar` (Aktionen) → optional `CfTabs` → Inhalt (`LazyColumn`, Zeilen `CfListRow`,
Gruppen `CfGroup`). Details je Werkzeug: `docs/design/screens/<werkzeug>.md`, Vorschau in `screenshots/`.

| Werkzeug | Modul | Kopf-Aktionen | Inhalt im UI3-Stil |
|---|---|---|---|
| Dateien | `:feature:filetree` | Neu, Aktualisieren, ⋮ | Baum mit 28-dp-Zeilen, Einrückung 12 dp, Datei-Icons aus Icon-Theme, Git-Status als Buchstabe rechts (M/A/U in rating/success/brand) |
| Suche | `:feature:search` | Optionen (Aa, .*, Wort) als Toggle-Kacheln | `CfSearchField` + Ersetzen-Feld, Treffer gruppiert je Datei (Abschnittskopf + Zeilen mit hervorgehobenem Treffer, Mono 12 sp) |
| Agent | `:feature:agent` | Neu, Verlauf | Chat-Karten (Radius 12), Eingabe unten 40 dp gefüllt, Tool-Aufrufe als zusammenklappbare `CfCard` |
| Git | `:feature:git` | Fetch, Pull, Push | Branch-Zeile (Branch-Badge, Upstream ↑↓ Zähler) → `CfTabs` Änderungen n · Graph · Branches · Stash n → Änderungen gruppiert (Staged/Unstaged) mit Status-Badge, Commit-Feld + `CfPrimaryButton` „Commit“ unten fixiert |
| Module | `:feature:modulemaker` | – | Formular: `CfGroup` „Typ“ (`CfSegmentedControl` Android-Library · Kotlin/JVM), `CfField` Gradle-Pfad / Package / Name, Vorschau der Dateien als Mono-Liste, Button unten |
| Layouts | `:feature:layoutdesigner` | Vorschau-Gerät, Hell/Dunkel, ⋮ | Dateiliste, dann Werkzeug-Tabs Palette · Baum · Eigenschaften · XML · Probleme; Eigenschaften als `CfField`-Raster (Label 11 sp links, Wert rechts) |
| Asset Studio | `:feature:assetstudio` | Generieren | `CfSegmentedControl` Icon · Drawable, Vorschau-Karte (Schachbrett, 48–192 dp Stufen m/h/xh/xxh/xxxh), Einstellungen als `CfGroup` (Name, Farbe als Farbkachel + Hex, Skalierung Slider), Icon-Suche als Raster 48 dp |
| Plugins | `:feature:settings/store` | Sortieren, +, Store | bereits UI3-nah (`StoreSidebarPanel`): Abschnitte Entdecken/Installiert, Zeilen Kachel 32 |
| Theme, Projekt-Info, Abhängigkeiten, Terminal, Einstellungen | eigene Screens | – | Vollbild mit `SettingsScaffold` (UI3) bzw. eigener Skill |

## Regeln

- Zahlen/Status immer als `CfBadge` (Farbe + Text), nie nur Farbe.
- Destruktive Aktionen (Branch löschen, Stash verwerfen, Datei löschen) über `CfDialog(destructive = true)`.
- Lange Ausgaben (Git-Log, Diff) in Monospace 12 sp auf `canvas`; Diff-Zeilen: + `success` 12 %, − `error` 12 %.
- Leere Zustände: `CfEmptyState` (z. B. „Kein Git-Repository“ + Button „Initialisieren“/„Klonen“).
- Kein eigenes Scaffold in Panels; Panels sind Teil des Drawers.
