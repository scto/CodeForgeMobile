# PDF-Viewer

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.1.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.pdf-viewer.code`

Nach dem Vorbild von vscode-pdf (tomoki1207.pdf): zeigt PDF-Dateien mit dem eingebauten PDF-Renderer von Android – Seiten untereinander, Zoom, Sprung zu Seite, Seitenzahl. Ohne Netz, ohne zusätzliche Bibliothek.

Kategorien: `viewers/documents`  
Schlagwörter: pdf, viewer, document

## Bedienung

* **Vollbild-Ansicht „PDF“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Im PDF-Viewer öffnen | Kontextmenü im Dateibaum, Editor-Kontextmenü, Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „PDF-Viewer“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:pdf-viewer:packagePlugin` → `plugins/code/out/pdf-viewer/`.
