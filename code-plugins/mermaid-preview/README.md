# Mermaid-Vorschau

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.mermaid-preview.code`

Nach dem Vorbild von Markdown Preview Mermaid Support (bierner.markdown-mermaid, MIT): zeigt Mermaid-Diagramme (Flussdiagramm, Sequenz, Klassen, Zustand, ER, Gantt, Mindmap …) aus ```mermaid-Blöcken in Markdown und aus .mmd-Dateien live in der Vorschau, im Farbschema der App. Mermaid 12.4.1 (MIT) wird beim ersten Öffnen einmalig geladen (5,7 MB, SHA-256 geprüft); danach ohne Netz.

Kategorien: `previews/diagrams`, `previews/markdown`  
Schlagwörter: mermaid, diagram, flowchart, sequence, markdown, preview

## Bedienung


Aktiv bei: `onLanguage:markdown`, `onFileOpen:*.{mmd,mermaid}`.

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `network` – Netzwerkzugriff

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Mermaid-Vorschau“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:mermaid-preview:packagePlugin` → `code-plugins/out/mermaid-preview/`.
