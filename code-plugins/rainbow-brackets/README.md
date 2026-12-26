# Rainbow Brackets

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.rainbow-brackets.code`

Nach dem Vorbild von Bracket Pair Colorizer / Rainbow Brackets: runde, eckige und geschweifte Klammern werden je Verschachtelungstiefe in einer eigenen Farbe hinterlegt und umrahmt (Gold, Orchidee, Blau – einstellbar), Klammern ohne Partner rot. Klammern in Zeichenketten und Kommentaren werden übersprungen. Gefärbt werden Hintergrund und Rahmen, die Schriftfarbe bleibt die des Themes. Benötigt CodeForge ab 3.15.0 (Plugin-API 8).

Kategorien: `editors/appearance`  
Schlagwörter: brackets, rainbow, colors, pairs, nesting

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Rainbow Brackets**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `enabled` | Klammern färben | Ja/Nein | true |
| `colors` | Farben je Tiefe, durch Komma getrennt | Text | #FFD700,#DA70D6,#179FFF |
| `opacity` | Deckkraft des Hintergrunds in Prozent (0–80) | Text | 25 |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Rainbow Brackets“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:rainbow-brackets:packagePlugin` → `code-plugins/out/rainbow-brackets/`.
