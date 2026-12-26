# Blockman

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.blockman.code`

Nach dem Vorbild von Blockman (leodevbro.blockman, MIT): mehrzeilige Code-Blöcke werden als zart hinterlegte Kästen ab der Einrückung der öffnenden Zeile dargestellt. Verschachtelte Blöcke überlagern sich und werden zur Tiefe hin kräftiger, der Block um den Cursor samt Eltern ist hervorgehoben. Standardmäßig geschweifte Klammern, wahlweise auch runde und eckige; Klammern in Zeichenketten und Kommentaren zählen nicht. Bei sehr großen Dateien werden die Blöcke nahe am Cursor bevorzugt. Rahmen je Kasten sind in dieser Version nicht möglich. Benötigt CodeForge ab 3.15.0 (Plugin-API 8).

Kategorien: `editors/appearance`  
Schlagwörter: blocks, scope, nesting, highlight, colors

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Blockman**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `enabled` | Blöcke hinterlegen | Ja/Nein | true |
| `parentheses` | Auch runde Klammern ( … ) | Ja/Nein | false |
| `squareBrackets` | Auch eckige Klammern [ … ] | Ja/Nein | false |
| `colors` | Farben je Tiefe, durch Komma getrennt | Text | #4FC3F7,#81C784,#FFB74D,#BA68C8 |
| `opacity` | Deckkraft je Ebene in Prozent (1–30) | Text | 6 |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Blockman“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:blockman:packagePlugin` → `code-plugins/out/blockman/`.
