# Projektfarben

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.project-colors.code`

Nach dem Vorbild von Peacock: jedes Projekt bekommt eine eigene Farbe, damit man mehrere offene Projekte nicht verwechselt. Die Statusleiste zeigt Farbmarke und Projektnamen (Antippen wählt die Farbe neu); auf Wunsch merkt sich das Plugin je Projekt ein Farbschema der App und schaltet beim Öffnen des Projekts darauf um. Die Zuordnung liegt in .codeforge/project-color.json im Projekt und lässt sich mit Git teilen.

Kategorien: `themes/workbench`  
Schlagwörter: peacock, color, project, workspace, theme, status-bar

## Bedienung


| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Projektfarbe wählen … | Befehlspalette | – |
| Aktuelles Farbschema für dieses Projekt merken | Befehlspalette | – |
| Projektfarbe entfernen | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Projektfarben**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `switchScheme` | Gemerktes Farbschema beim Öffnen eines Projekts setzen | Ja/Nein | true |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `settings.read` – App- und Editor-Einstellungen lesen
* `settings.write` – App- und Editor-Einstellungen ändern
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Projektfarben“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:project-colors:packagePlugin` → `code-plugins/out/project-colors/`.
