# draw.io-Editor

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.drawio-editor.code`

Nach dem Vorbild von Draw.io Integration (hediet.vscode-drawio): .drawio- und .dio-Dateien im eingebetteten draw.io-Editor (embed.diagrams.net) bearbeiten – Formen, Bibliotheken, Seiten, Ebenen und Export wie in draw.io. Speichern schreibt das Diagramm-XML zurück in die Datei, auf Wunsch automatisch. Neue Diagramme per Befehl, Öffnen aus dem Dateibaum. Braucht eine Internetverbindung; die Ansicht lässt nur diagrams.net zu, Diagramme verlassen das Gerät nicht.

Kategorien: `tools/diagrams`, `editors/visual`  
Schlagwörter: drawio, diagrams.net, diagram, flowchart, uml, architecture

## Bedienung

* **Vollbild-Ansicht „draw.io“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Im draw.io-Editor öffnen | Kontextmenü im Dateibaum, Editor-Kontextmenü, Befehlspalette | – |
| Neues draw.io-Diagramm | Kontextmenü im Dateibaum, Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → draw.io**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `autosave` | Automatisch speichern | Ja/Nein | false |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `network` – Netzwerkzugriff
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `commands` – Befehle in Befehlspalette und Menüs

## Installation

* **Store:** in der App unter **Plugins → Store** nach „draw.io-Editor“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:drawio-editor:packagePlugin` → `code-plugins/out/drawio-editor/`.
