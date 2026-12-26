# Bild einfügen

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.15.9

`com.codeforge.plugin.paste-image.code`

Nach dem Vorbild von Paste Image: speichert ein Bild aus der Zwischenablage oder aus der Galerie/Dateiauswahl im Projekt (Standard: docs/images bzw. assets/images neben der Datei) und fügt an der Cursorposition den passenden Verweis ein – Markdown ![alt](pfad), HTML <img>, AsciiDoc image:: oder reStructuredText .. image::, je nach Dateityp. Dateiname aus Vorlage mit Datum und Uhrzeit, relativer Pfad zur aktuellen Datei.

Kategorien: `languages/markdown`, `editors/productivity`  
Schlagwörter: image, paste, clipboard, markdown, screenshot, assets

## Bedienung

* **Vollbild-Ansicht „Bild einfügen“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Bild einfügen … | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Bild einfügen**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `folder` | Zielordner relativ zur Projektwurzel (leer = docs/images) | Text | docs/images |
| `nameTemplate` | Dateiname ({date}, {time}, {file}) | Text | {file}-{date}-{time} |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `commands` – Befehle in Befehlspalette und Menüs

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Bild einfügen“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:paste-image:packagePlugin` → `code-plugins/out/paste-image/`.
