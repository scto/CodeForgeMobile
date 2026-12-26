# Daten-Betrachter (CSV, TSV, JSON)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 4

`com.codeforge.plugin.data-viewer.code`

Zeigt CSV/TSV als sortierbare Tabelle und JSON als aufklappbaren Baum – direkt aus dem Editor-Inhalt.

Kategorien: `previews/data`, `languages/data`  
Schlagwörter: csv, tsv, json, table, viewer

## Bedienung


Aktiv bei: `onFileOpen:*.{csv,tsv,json,geojson}`.

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Daten-Betrachter (CSV, TSV, JSON)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:data-viewer:packagePlugin` → `code-plugins/out/data-viewer/`.
