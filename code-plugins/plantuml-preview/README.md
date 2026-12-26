# PlantUML-Vorschau

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.plantuml-preview.code`

Nach dem Vorbild von PlantUML (jebbs.plantuml): Vorschau von .puml/.plantuml/.pu und von @startuml-Blöcken in Markdown – gerendert als SVG über einen PlantUML-Server (Standard: plantuml.com, eigener Server einstellbar). Nur der Diagrammtext wird gesendet; mehrere Diagramme je Datei.

Kategorien: `languages/diagrams`, `viewers/diagrams`  
Schlagwörter: plantuml, uml, diagram, preview, sequence

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → PlantUML**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `server` | PlantUML-Server | Text | https://www.plantuml.com/plantuml |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `network` – Netzwerkzugriff

## Installation

* **Store:** in der App unter **Plugins → Store** nach „PlantUML-Vorschau“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:plantuml-preview:packagePlugin` → `code-plugins/out/plantuml-preview/`.
