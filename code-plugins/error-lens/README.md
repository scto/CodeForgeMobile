# Error Lens

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.1.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.error-lens.code`

Nach dem Vorbild von Error Lens (usernamehw.errorlens, MIT): zeigt Fehler, Warnungen und Hinweise der Sprachserver direkt am Ende der betroffenen Zeile und hinterlegt die Zeile (oder nur den Bereich) in der Farbe des Schweregrads. Wahlweise alle Zeilen, nur die Cursorzeile oder nur das nächste Problem; eigene Vorlage ($message, $source, $code, $severity, $count) und Ausschlussfilter für Meldungen und Quellen.

Kategorien: `editors/diagnostics`, `tools/quality`  
Schlagwörter: diagnostics, errors, warnings, inline, lint, error lens

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Error Lens**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `minSeverity` | Ab Schweregrad | Auswahl: `error` (Nur Fehler), `warning` (Fehler und Warnungen), `info` (Auch Informationen), `hint` (Alles (auch Hinweise)) | warning |
| `showSource` | Quelle anzeigen (z. B. kotlin, ktlint) | Ja/Nein | true |
| `showCount` | Weitere Meldungen der Zeile zählen (+2) | Ja/Nein | true |
| `maxLength` | Höchstlänge der Meldung | Zahl 20–160 | 100 |
| `followCursor` | Anzeigen für | Auswahl: `all` (Alle Zeilen), `activeLine` (Nur die Cursorzeile), `closestProblem` (Nur das Problem am Cursor) | all |
| `background` | Hinterlegung | Auswahl: `line` (Ganze Zeile), `range` (Nur betroffener Bereich), `none` (Keine) | line |
| `messageTemplate` | Vorlage (leer = Standard) | Text | – |
| `excludeMessages` | Meldungen ausblenden (reguläre Ausdrücke, mit ; getrennt) | Text | – |
| `excludeSources` | Quellen ausblenden (mit Komma getrennt, z. B. typos, cspell) | Text | – |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Error Lens“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:error-lens:packagePlugin` → `code-plugins/out/error-lens/`.
