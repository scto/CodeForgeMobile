# SVG-Werkzeuge

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.svg-tools.code`

Nach dem Vorbild von SVG (jock.svg): Vorschau der aktiven SVG-Datei (auch ungespeichert, mit Schachbrett und Zoom), Verkleinern (Kommentare, Metadaten, Editor-Attribute von Inkscape/Sodipodi/Illustrator entfernen, Zahlen runden, Leerraum kürzen) und Formatieren (sauber eingerückt).

Kategorien: `languages/svg`, `tools/assets`  
Schlagwörter: svg, minify, pretty, preview, vector

## Bedienung


| Befehl | Wo | Tastenkürzel |
|---|---|---|
| SVG verkleinern | Editor-Kontextmenü, Befehlspalette | – |
| SVG formatieren | Editor-Kontextmenü, Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → SVG-Werkzeuge**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `precision` | Nachkommastellen beim Verkleinern | Zahl 0–8 | 3 |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs

## Installation

* **Store:** in der App unter **Plugins → Store** nach „SVG-Werkzeuge“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:svg-tools:packagePlugin` → `code-plugins/out/svg-tools/`.
