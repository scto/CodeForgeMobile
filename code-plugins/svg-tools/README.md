# SVG-Studio

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 2.1.0 · API 11 · ab CodeForgeMobile 3.15.34

`com.codeforge.plugin.svg-tools.code`

SVG ansehen, bearbeiten und anlegen – mit KI-Auftrag („Erzeuge ein SVG …“) und grafischem Editor (Auswahl, Verschieben, Größe, Rechteck, Ellipse, Linie, Stift, Text, Füllung, Kontur, Dicke, Deckkraft, Verläufe, Reihenfolge, Gruppen): Vorschau mit Zoom, Hintergrund (Schachbrett/hell/dunkel), Vollbild und Infozeile; Code mit XML-Farben, Live-Vorschau und Formen zum Einfügen; alle Farben auflisten und überall ersetzen; Elementbaum mit Attribut-Editor; Export als Android Vector Drawable (res/drawable), Compose-ImageVector (.kt), PNG in freier Größe oder je Dichte (mdpi–xxxhdpi) und Data-URI; Verkleinern und Formatieren; neue Dateien aus Vorlagen. .svg-Dateien öffnen direkt im Studio (abschaltbar), Rückgängig/Wiederholen und Speichern inklusive.

Kategorien: `languages/svg`, `tools/assets`, `editors/visual`  
Schlagwörter: ai, drawing, editor, imagevector, minify, png, preview, svg, vector, vector-drawable

## Bedienung

* **Vollbild-Ansicht „SVG-Studio“** – erscheint nach dem Aktivieren des Plugins.
* **Vollbild-Ansicht „Neue SVG-Datei“** – erscheint nach dem Aktivieren des Plugins.
* **Editor-Ansicht (Tab)** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Im SVG-Studio öffnen | Kontextmenü im Dateibaum, Editor-Kontextmenü, Befehlspalette | – |
| Neue SVG-Datei | Kontextmenü im Dateibaum, Befehlspalette | – |
| SVG verkleinern | Editor-Kontextmenü, Befehlspalette | – |
| SVG formatieren | Editor-Kontextmenü, Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → SVG-Studio**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `openDirectly` | .svg-Dateien direkt im SVG-Studio öffnen | Ja/Nein | true |
| `precision` | Nachkommastellen beim Verkleinern | Zahl 0–8 | 3 |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `ai` – die in der App eingestellte KI nutzen (zählt aufs Tageslimit)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „SVG-Studio“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:svg-tools:packagePlugin` → `code-plugins/out/svg-tools/`.
