# Bilder-Galerie

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.1.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.image-gallery.code`

Nach dem Vorbild von Image Asset Manager (svg-icon-manager) und Flutter Asset Viewer: zeigt alle Bilder des Projekts (PNG, JPG, WebP, GIF, BMP, ICO, SVG und Vector-Drawables) als Raster in der Seitenleiste „Bilder“ – mit Suche, Format-Filter und großer Vorschau samt Abmessungen und Größe. Pfad kopieren oder die passende Referenz (R.drawable.x, @drawable/x, Asset- oder Projektpfad) an der Cursorposition einfügen. Build-, Git- und Abhängigkeitsordner werden übersprungen.

Kategorien: `tools/assets`, `viewers/images`  
Schlagwörter: images, gallery, assets, drawable, svg, png, viewer

## Bedienung

* **Ansicht „Bilder“** als Reiter im Panel „Dateien“.
* **Vollbild-Ansicht „Bild“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Bilder-Galerie öffnen | Befehlspalette | – |
| Bilder-Galerie: neu durchsuchen | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Bilder-Galerie**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `searchEverywhere` | Überall suchen | Ja/Nein | false |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `commands` – Befehle in Befehlspalette und Menüs
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Bilder-Galerie“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:image-gallery:packagePlugin` → `plugins/code/out/image-gallery/`.
