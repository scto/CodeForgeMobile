# Medien-Viewer

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.1 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.media-viewer.code`

Nach dem Vorbild von omni-viewer: spielt Audio (MP3, WAV, OGG, M4A, AAC, FLAC, OPUS) und Video (MP4, WEBM, MKV, 3GP, MOV) direkt in der App ab und zeigt Dauer, Auflösung, Bitrate, Codec und Titel.

Kategorien: `viewers/media`  
Schlagwörter: audio, video, mp3, mp4, player, media

## Bedienung

* **Vollbild-Ansicht „Medien“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Im Medien-Viewer öffnen | Kontextmenü im Dateibaum, Editor-Kontextmenü, Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Medien-Viewer“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:media-viewer:packagePlugin` → `plugins/code/out/media-viewer/`.
