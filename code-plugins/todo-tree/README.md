# Todo Tree

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.todo-tree.code`

Nach dem Vorbild von Todo Tree (Gruntfuggly.todo-tree, MIT): sammelt TODO, FIXME, HACK, BUG, XXX und NOTE aus allen Kommentaren des Projekts in einer Seitenleiste – nach Datei gruppiert, mit Filter je Markierung, Suche und Sprung an die Zeile. Markierungen und ausgeschlossene Ordner einstellbar.

Kategorien: `tools/navigation`, `editors/annotations`  
Schlagwörter: todo, fixme, hack, tasks, comments, todo tree

## Bedienung

* **Seitenleiste „TODOs“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| TODOs neu einlesen | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Todo Tree**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `tags` | Markierungen (durch Komma getrennt) | Text | TODO,FIXME,HACK,BUG,XXX,NOTE |
| `exclude` | Ausgeschlossene Ordner | Text | build,.git,.gradle,node_modules,.idea,.kotlin,.cxx,target |
| `maxFileKb` | Größte durchsuchte Datei (KB) | Zahl 16–8192 | 512 |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `commands` – Befehle in Befehlspalette und Menüs
* `file-events` – auf Öffnen, Speichern und Ändern von Dateien reagieren
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Todo Tree“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:todo-tree:packagePlugin` → `code-plugins/out/todo-tree/`.
