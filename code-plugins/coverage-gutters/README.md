# Coverage Gutters

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.coverage-gutters.code`

Nach dem Vorbild von Coverage Gutters (ryanluker.vscode-coverage-gutters): färbt nach einem Testlauf jede Zeile nach ihrer Testabdeckung – grün getestet, gelb teilweise (nicht alle Zweige), rot nicht getestet. Liest Kover- und JaCoCo-Berichte (XML unter build/reports, z. B. koverXmlReport, jacocoTestReport) sowie LCOV (lcov.info von flutter test --coverage, Jest, cargo-llvm-cov). An der Cursorzeile steht die Abdeckung der Datei in Prozent. Lädt nach jedem Build neu; ein-/ausblenden per Befehl. Benötigt CodeForge ab 3.15.0 (Plugin-API 8).

Kategorien: `tools/testing`, `editors/annotations`  
Schlagwörter: coverage, kover, jacoco, lcov, tests, gutter

## Bedienung


| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Abdeckung ein-/ausblenden | Befehlspalette | – |
| Abdeckung neu laden | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Coverage Gutters**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `visible` | Beim Start anzeigen | Ja/Nein | true |
| `showCovered` | Getestete Zeilen grün färben | Ja/Nein | true |
| `opacity` | Deckkraft in Prozent (4–50) | Text | 14 |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `commands` – Befehle in Befehlspalette und Menüs
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Coverage Gutters“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:coverage-gutters:packagePlugin` → `code-plugins/out/coverage-gutters/`.
