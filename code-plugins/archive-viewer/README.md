# Archiv-Browser

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.archive-viewer.code`

Nach dem Vorbild von ZipFS und VSCode Archive: ZIP, JAR, APK, AAR, AAB, VSIX, WAR, TAR, TAR.GZ/TGZ und GZ durchsuchen – Einträge mit Größe und Datum, Suche, Textdateien direkt ansehen, einzelne Einträge oder alles entpacken (neben das Archiv).

Kategorien: `viewers/archives`, `tools/files`  
Schlagwörter: zip, jar, apk, aar, tar, archive, extract

## Bedienung

* **Vollbild-Ansicht „Archiv“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Im Archiv-Browser öffnen | Kontextmenü im Dateibaum, Editor-Kontextmenü, Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Archiv-Browser“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:archive-viewer:packagePlugin` → `code-plugins/out/archive-viewer/`.
