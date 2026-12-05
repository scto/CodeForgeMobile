---
name: codeforge-workspace-shell
description: Aufbau des Projekt-Arbeitsbereichs von CodeForgeMobile im UI3-Stil – Icon-Leiste (Rail), Seitenpanels, Editor-Tabs, Symbolleiste, unteres Panel (Build/Logcat/Probleme/Debug), Statuszeile und Plugin-Fenster. Laden bei Arbeit an ProjectWorkspaceRoute, WorkspaceDrawer, Editor-Chrome oder Bottom-Panels.
---

# Arbeitsbereich (App-Shell)

Dateien: `app/…/ProjectWorkspaceRoute.kt` (Signatur/Annotationen NICHT ändern – Detekt-Baseline),
`WorkspaceDrawer.kt` (`DrawerSection`), `WorkspaceBottomBar`, `feature/editor/…` (Tabs, `EditorSymbolBar`,
Sheets), `feature/build/…` (`BuildPanel`, `BuildBottomSheet`, Tabs), `feature/debug/…`.
Spezifikation und Vorschau: `docs/design/screens/workspace-shell.md`, `screenshots/ui3_workspace_editor_dark.png`.

## Ebenen (Telefon, hochkant)

```
Statusleiste
Kopfzeile 48 dp  [☰ Rail] Projektname ▾ · Branch-Badge          [▶ Run] [⋮]
Editor-Tabs 40 dp (CfTabs-Stil: Dateiname, Punkt = ungespeichert, ✕ nur am aktiven Tab)
Brotkrumen 28 dp (labelSmall, textSecondary)                      optional
Editor (canvas)                                                   Sora, eigene TextMate-Farben
Symbolleiste 40 dp (EditorSymbolBar: Tasten als 32-dp-Kacheln, Radius 8)
Unteres Panel (WorkspaceBottomBar → CfBottomPanelHeader + CfTabs: Ausgabe · Probleme 3 · Logcat · Tests)
```

- Rail (Seitenleiste links): 56 dp breit, Hintergrund `canvas`, rechte Haarlinie; Icons 22 dp in 40-dp-Kacheln
  (Radius 8); aktiv = `brand` 14 % Fläche + Icon `brand` + 3-dp-Indikator links. Reihenfolge = `DrawerSection`.
  Unten: Plugins-Fenster-Icons, Einstellungen, Konto.
- Panel neben der Rail: max. 420 dp (Telefon: Breite − 56), Hintergrund `panel`; Inhalt beginnt IMMER mit
  `CfPanelHeader` (Titel 15 sp + max. 3 `CfIconButton`), optional `CfSearchField` + Chips, dann Liste.
- Abschnitte in Panels: aufklappbarer Kopf (▸/▾, GROSSBUCHSTABEN 11 sp, Zähler-Pill, Problem-Badge rechts).
- Zeilen in Panels: `CfListRow` (Kachel 32, Titel 13 sp SemiBold, Untertitel 11 sp), Aktion rechts 28-dp-Button
  oder ⋮-Menü. Kein `ListItem`, keine 72-dp-Zeilen.
- Unteres Panel: Ziehgriff 32×4, Kopf 40 dp, Inhalt `canvas`, Log-Text Monospace 12 sp; Fehler `error`,
  Warnung `rating`, Erfolg `success`.
- Statusmeldungen: Snackbar über dem unteren Panel, nicht darüber hinweg.

## Meldungsleiste (App-Meldungen)

Flashbar für **App-Meldungen** – Installationen, Deinstallationen, Updates (Pakete, SDK, Plugins, Store) und
Sprachserver. **Keine** Build-Ausgaben eines Projekts (die stehen im Build-Panel) und keine Indexierung.

- Ort: im Projekt **fest zwischen Symbolleiste und Editor** (`AppMessageBarInline()` in `ProjectWorkspaceRoute`);
  auf allen anderen Bildschirmen schwebend unten (`AppMessageBarHost` in `MainActivity`). Nicht verschiebbar.
- Zugeklappt: Titelleiste (Zustand, Titel, Prozent, „x von y“, ▾, ✕) mit Fortschrittsbalken und laufendem Text der
  letzten zwei Zeilen. Tipp auf die Titelleiste klappt auf/zu.
- Aufgeklappt: Aktionen (Alles anzeigen, Kopieren, Teilen, Leeren) und je Vorgang eine Gruppe (▸, Zustand, Titel,
  Zeilen/Prozent, Kopieren); laufende und fehlerhafte Gruppen sind offen. Vollansicht `AppMessageViewer` (Dialog).
- Farben: `OutputLevel` + Präfixe (`AppMessageStyle.kt`): Fehler `error`, Warnung `rating`, Erfolg `success`,
  Kopf/Befehl `brand`, Schritte (Setting up/Unpacking) `blueprint`, Download/Get `textSecondary`, Prozent fett.
- Einblenden: Kopfzeile einer Installation/eines Plugins, Sprachserver nur bei Fehler/Warnung; ohne Probleme blendet
  sie sich 6 s nach Abschluss aus.

Melden: `val id = IdeProgressRegistry.begin(kind, titel)` → je Zeile `log(id, zeile)` (Fortschritt:
`update(id, text, prozent)`) → `end(id, failed = …)`; kurz `track(kind, titel) { id -> … }`. Dauerhafte Quellen ohne
Anfang/Ende (Sprachserver): `IdeProgressRegistry.note(IdeProgressKind.LSP, name, text, level)`. Gruppen bildet
`OutputSections.group` (core:domain). Nur `IdeProgressKind.isAppMessage` (INSTALL, PLUGIN, LSP) wird protokolliert.
Einstellungen: Darstellung → App-Meldungen (an/aus, Verlauf 200–50 000 Zeilen). Datei/Zeile in Ausgaben erkennt
`OutputLinks` (Sprung über `AppMessageEntryPoint.open`).

## Breite ≥ 600 dp

Rail dauerhaft sichtbar, Panel angedockt (320–420 dp), Editor rechts; unteres Panel als feste Leiste (resizable).

## Nicht tun

Kein Scaffold-TopAppBar mit 64 dp im Arbeitsbereich · keine Schatten zwischen Rail/Panel/Editor (Haarlinien) ·
Editor-Farben nicht aus `CfColors` ableiten (TextMate-Theme bleibt maßgeblich) · Signatur von
`ProjectWorkspaceRoute` nicht ändern.
