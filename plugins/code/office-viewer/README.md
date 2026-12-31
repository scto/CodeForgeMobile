# Office-Viewer

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.1 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.office-viewer.code`

Nach dem Vorbild von Office Viewer (cweijan.vscode-office): DOCX (Absätze, Überschriften, Listen, Tabellen als Text), XLSX (Tabellenblätter als Raster mit gemeinsamen Zeichenketten, Zahlen und Formeln als Werte) und PPTX (Texte je Folie) lesen – ohne Netz und ohne Office-App.

Kategorien: `viewers/documents`  
Schlagwörter: docx, xlsx, pptx, office, word, excel, viewer

## Bedienung

* **Vollbild-Ansicht „Office“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Im Office-Viewer öffnen | Kontextmenü im Dateibaum, Editor-Kontextmenü, Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Office-Viewer“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:office-viewer:packagePlugin` → `plugins/code/out/office-viewer/`.
