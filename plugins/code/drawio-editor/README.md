# draw.io-Editor

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.1.1 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.drawio-editor.code`

Nach dem Vorbild von Draw.io Integration (hediet.vscode-drawio): .drawio/.dio sowie bearbeitbare Bilder .drawio.svg und .drawio.png im eingebetteten draw.io-Editor (embed.diagrams.net) bearbeiten – Formen, Bibliotheken (General, UML, Flowchart, Entity Relation …), Seiten, Ebenen. Speichern schreibt XML bzw. das Bild mit eingebettetem Diagramm zurück, auf Wunsch automatisch. Themen (Kennedy, Minimal, Atlas, Dunkel, Einfach, Skizze), Skizzen-Stil, Raster, LaTeX-Formeln und eigene Bibliotheken (URLs) einstellbar; Export als SVG, PNG oder bearbeitbares Bild neben die Datei; neue Diagramme in allen drei Formaten. Braucht eine Internetverbindung; die Ansicht lässt nur diagrams.net zu, Diagramme verlassen das Gerät nicht.

Kategorien: `tools/diagrams`, `editors/visual`  
Schlagwörter: architecture, bpmn, diagram, diagrams.net, drawio, erd, flowchart, png, svg, uml

## Bedienung

* **Vollbild-Ansicht „draw.io“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Im draw.io-Editor öffnen | Kontextmenü im Dateibaum, Editor-Kontextmenü, Befehlspalette | – |
| Neues draw.io-Diagramm | Kontextmenü im Dateibaum, Befehlspalette | – |
| Neues draw.io-Diagramm als bearbeitbares SVG | Kontextmenü im Dateibaum, Befehlspalette | – |
| Neues draw.io-Diagramm als bearbeitbares PNG | Kontextmenü im Dateibaum, Befehlspalette | – |

## Formate

| Datei | Inhalt | Speichern |
|---|---|---|
| `.drawio`, `.dio` | Diagramm-XML | XML direkt |
| `.drawio.svg` | SVG mit Diagramm im `content`-Attribut – überall als Bild sichtbar (GitHub, Markdown) | draw.io erzeugt das SVG neu |
| `.drawio.png` | PNG mit Diagramm im Textblock `mxfile` | draw.io erzeugt das PNG neu |

Export (Symbol oben rechts): SVG, PNG, bearbeitbares SVG oder PNG – als neue Datei neben dem Diagramm.

## Einstellungen

Thema (folgt sonst hell/dunkel der App), Skizzen-Stil, Raster, LaTeX-Formeln und eigene Bibliotheken
(HTTPS-URLs, erscheinen in draw.io unter „Bibliotheken“). Änderungen gelten beim nächsten Öffnen.

Nicht enthalten (gegenüber der VS-Code-Erweiterung): Offline-Modus mit gebündeltem draw.io, Live Share und
Code-Links (`#Symbol` im Label).

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → draw.io**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `autosave` | Automatisch speichern | Ja/Nein | false |
| `theme` | Thema | Auswahl: `auto` (Automatisch (App)), `kennedy` (Kennedy), `min` (Minimal), `atlas` (Atlas), `dark` (Dunkel), `simple` (Einfach), `sketch` (Skizze) | auto |
| `sketch` | Skizzen-Stil (handgezeichnet) | Ja/Nein | false |
| `grid` | Raster anzeigen | Ja/Nein | true |
| `math` | LaTeX-Formeln | Ja/Nein | false |
| `libraries` | Eigene Bibliotheken | Text | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `network` – Netzwerkzugriff
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `commands` – Befehle in Befehlspalette und Menüs
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor

## Installation

* **Store:** in der App unter **Plugins → Store** nach „draw.io-Editor“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:drawio-editor:packagePlugin` → `plugins/code/out/drawio-editor/`.
