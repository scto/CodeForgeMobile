# Error Lens

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.2.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.error-lens.code`

Nach dem Vorbild von Error Lens (usernamehw.errorlens, MIT): zeigt Fehler, Warnungen und Hinweise der Sprachserver direkt am Ende der betroffenen Zeile und hinterlegt die Zeile (oder nur den Bereich) in der Farbe des Schweregrads. Statusleiste mit Zählern und der Meldung am Cursor (Tippen springt zum nächsten Problem); Befehle zum Umschalten (gesamt und je Schweregrad), nächstes/vorheriges Problem, Meldung anzeigen und Problem per Kommentar ignorieren (ESLint, Ruff/Flake8, Pylint, mypy, ShellCheck, TypeScript, Dart, Clippy, ktlint, Detekt/Kotlin, Stylelint, markdownlint). Anzeige für alle Zeilen, alle außer der Cursorzeile, die Cursorzeile, Zeilen um den Cursor oder nur das nächste Problem; eigene Vorlage, mehrzeilige Meldungen, Ausschlussfilter für Meldungen, Quellen und Dateien.

Kategorien: `editors/diagnostics`, `tools/quality`  
Schlagwörter: diagnostics, error lens, errors, ignore, inline, lint, problems, statusbar, warnings

## Bedienung


| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Error Lens ein/aus | Befehlspalette | – |
| Error Lens: Fehler ein/aus | Befehlspalette | – |
| Error Lens: Warnungen ein/aus | Befehlspalette | – |
| Error Lens: Informationen ein/aus | Befehlspalette | – |
| Error Lens: Hinweise ein/aus | Befehlspalette | – |
| Error Lens: nächstes Problem | Editor-Kontextmenü, Befehlspalette | `f8` |
| Error Lens: vorheriges Problem | Befehlspalette | `shift+f8` |
| Error Lens: Meldung anzeigen | Editor-Kontextmenü, Befehlspalette | – |
| Error Lens: Problem in dieser Zeile ignorieren | Editor-Kontextmenü, Befehlspalette | – |

## Gegenüber VS Code

| Error Lens (VS Code) | Hier |
|---|---|
| Meldung am Zeilenende, Zeilen-/Bereichs-Hinterlegung | ✅ |
| `followCursor` (allLines, allLinesExceptActive, activeLine, closestProblem) + `followCursorMore` | ✅ (`nearbyLines`) |
| Statusleiste (Meldung + Zähler, Klick = nächstes Problem) | ✅ |
| `toggle`, `toggleError/Warning/Info/Hint` | ✅ (bleibt gespeichert) |
| Nächstes/vorheriges Problem | ✅ (F8 / Umschalt+F8) |
| `disableLine` (Ignorier-Kommentar je Linter) | ✅ 12 Vorlagen |
| `messageTemplate`, `messageMaxChars`, mehrzeilige Meldungen | ✅ |
| `excludeBySource`, `exclude` (Meldungen), `excludePatterns` (Dateien) | ✅ |
| Schrift, Rahmen, Gutter-Symbole, Verzögerung beim Tippen | ❌ zeichnet die App |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Error Lens**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `enabled` | Error Lens aktiv | Ja/Nein | true |
| `minSeverity` | Ab Schweregrad | Auswahl: `error` (Nur Fehler), `warning` (Fehler und Warnungen), `info` (Auch Informationen), `hint` (Alles (auch Hinweise)) | warning |
| `showSource` | Quelle anzeigen (z. B. kotlin, ktlint) | Ja/Nein | true |
| `showCount` | Weitere Meldungen der Zeile zählen (+2) | Ja/Nein | true |
| `maxLength` | Höchstlänge der Meldung | Zahl 20–160 | 100 |
| `followCursor` | Anzeigen für | Auswahl: `all` (Alle Zeilen), `allLinesExceptActive` (Alle außer der Cursorzeile), `activeLine` (Nur die Cursorzeile), `nearbyLines` (Zeilen um den Cursor), `closestProblem` (Nur das nächste Problem) | all |
| `background` | Hinterlegung | Auswahl: `line` (Ganze Zeile), `range` (Nur betroffener Bereich), `none` (Keine) | line |
| `messageTemplate` | Vorlage (leer = Standard) | Text | – |
| `excludeMessages` | Meldungen ausblenden (reguläre Ausdrücke, mit ; getrennt) | Text | – |
| `excludeSources` | Quellen ausblenden (mit Komma getrennt, z. B. typos, cspell) | Text | – |
| `followCursorMore` | Zeilen um den Cursor (bei „Zeilen um den Cursor“) | Zahl 0–50 | 2 |
| `messageEnabled` | Meldung am Zeilenende | Ja/Nein | true |
| `replaceLinebreaks` | Mehrzeilige Meldungen in einer Zeile | Ja/Nein | false |
| `statusBar` | Statusleiste | Auswahl: `off` (Aus), `counts` (Nur Zähler), `closestProblem` (Zähler und nächstes Problem), `activeLine` (Zähler und Problem der Cursorzeile) | closestProblem |
| `disabledLevels` | Ausgeblendete Schweregrade | Text | – |
| `excludeFiles` | Dateien ausnehmen (Glob) | Text | – |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs
* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Error Lens“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:error-lens:packagePlugin` → `plugins/code/out/error-lens/`.
