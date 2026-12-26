# Indent Rainbow

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.indent-rainbow.code`

Nach dem Vorbild von indent-rainbow (oderwat.indent-rainbow, MIT): jede Einrückungsstufe am Zeilenanfang erhält eine eigene, zarte Hintergrundfarbe – praktisch für Python, YAML, Dart und tief verschachtelten Kotlin-Code. Einrückungen, die nicht zur Breite passen oder Tabs und Leerzeichen mischen, werden rot markiert. Einrückungsbreite automatisch erkannt (2/4/8) oder fest; Farben und Deckkraft einstellbar. Benötigt CodeForge ab 3.15.0 (Plugin-API 8).

Kategorien: `editors/appearance`  
Schlagwörter: indent, indentation, rainbow, colors, python, yaml

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Indent Rainbow**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `enabled` | Einrückung färben | Ja/Nein | true |
| `tabSize` | Einrückungsbreite (leer = automatisch) | Text | – |
| `colors` | Farben je Stufe, durch Komma getrennt | Text | #FFFF40,#7FFF7F,#FF7FFF,#4FECEC |
| `opacity` | Deckkraft in Prozent (0–60) | Text | 10 |
| `showErrors` | Falsche Einrückung rot markieren | Ja/Nein | true |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Indent Rainbow“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:indent-rainbow:packagePlugin` → `code-plugins/out/indent-rainbow/`.
