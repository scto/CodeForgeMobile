# IDE-Werkzeugkasten (API 5)

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.5.3

`com.codeforge.plugin.ide-showcase.code`

Referenz-Plugin für die komplette Plugin-API 5: Projektbaum mit Git-Status als Werkzeugfenster, Übersicht als eigener Bildschirm (Editor, Git, Befehle, Ereignisse, App-Einstellungen, Navigation), eigene Einstellungsseite, Statusleiste, Befehle mit Menüs, Tastenkürzeln und when-Bedingungen. Läuft im App-Prozess (nur Sideload).

Kategorien: `samples/api`, `tools/project`  
Schlagwörter: api, sample, tree, git, commands, events, settings, statusbar, keybindings

## Bedienung

* **Werkzeugfenster (unteres Panel) „Projektbaum“** – erscheint nach dem Aktivieren des Plugins.
* **Vollbild-Ansicht „IDE-Werkzeugkasten“** – erscheint nach dem Aktivieren des Plugins.
* **eigene Einstellungsseite „IDE-Werkzeugkasten“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Werkzeugkasten öffnen | Editor-Kontextmenü | `ctrl+alt+d` |
| Projektbaum öffnen | Befehlspalette | `ctrl+alt+t` |
| Auswahl in Großbuchstaben | Editor-Kontextmenü | `ctrl+alt+u` |
| TODO einfügen | Editor-Kontextmenü | – |
| Im Editor öffnen | Kontextmenü im Dateibaum | – |
| Git-Zustand | Kontextmenü im Dateibaum, Befehlspalette | – |
| Notiz in NOTES.md | Befehlspalette | – |
| Minimap umschalten | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → IDE-Werkzeugkasten**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `author` | Name für TODOs | Text | ich |
| `statusBar` | Git-Zustand in der Statusleiste | Ja/Nein | true |
| `eventFilter` | Ereignisprotokoll | Auswahl: `all` (Alle Ereignisse), `file` (Nur Dateien), `git` (Nur Git) | all |
| `treeLimit` | Max. Zeilen im Projektbaum | Zahl 100–5000 | 1000 |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `commands.execute` – Befehle der App und anderer Plugins ausführen
* `events` – allgemeine IDE-Ereignisse empfangen
* `settings.read` – App- und Editor-Einstellungen lesen
* `settings.write` – App- und Editor-Einstellungen ändern
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `git.read` – Git-Repository lesen
* `git.write` – Git-Befehle mit Änderungen ausführen
* `notifications` – Benachrichtigungen anzeigen

## Installation

* **Store:** in der App unter **Plugins → Store** nach „IDE-Werkzeugkasten (API 5)“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:ide-showcase:packagePlugin` → `code-plugins/out/ide-showcase/`.
