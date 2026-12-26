# SQLite-Betrachter

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 4

`com.codeforge.plugin.sqlite-viewer.code`

Findet SQLite-Datenbanken im Projekt (.db, .sqlite, .sqlite3), zeigt Tabellen, Schema und Zeilen und führt lesende Abfragen aus (SELECT, PRAGMA, EXPLAIN, WITH).

Kategorien: `tools/database`, `previews/data`  
Schlagwörter: sqlite, database, sql, room, viewer

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „SQLite-Betrachter“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:sqlite-viewer:packagePlugin` → `code-plugins/out/sqlite-viewer/`.
