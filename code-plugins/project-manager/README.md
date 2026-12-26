# Project Manager

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 8 · ab CodeForgeMobile 3.15.0

`com.codeforge.plugin.project-manager.code`

Nach dem Vorbild von Project Manager (alefragnani.project-manager, MIT): Seitenleiste und Bildschirm „Projekte“ mit angehefteten Favoriten, zuletzt geöffneten Projekten und automatisch gefundenen Projekten in den Suchordnern (Gradle/Android, Flutter, Rust, Go, Node, Python, CMake, Maven, Elixir, Git). Filterfeld, Projekttyp und Pfad je Eintrag; Antippen wechselt direkt ins Projekt. Suchordner (Standard: Elternordner bekannter Projekte) und Suchtiefe einstellbar. Benötigt CodeForge ab 3.15.0 (Plugin-API 8: Projekt öffnen).

Kategorien: `tools/project`  
Schlagwörter: projects, favorites, recent, workspace, switch

## Bedienung

* **Ansicht „Projekte“** als Kachel im Panel „Werkzeuge“ (lange drücken heftet an die Seitenleiste an).
* **Vollbild-Ansicht „Projekte“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Projekte anzeigen | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Project Manager**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `roots` | Suchordner, durch Komma getrennt (leer = Elternordner bekannter Projekte) | Text | – |
| `depth` | Suchtiefe (1–4) | Text | 2 |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `files.read` – Dateien des Projekts lesen
* `commands` – Befehle in Befehlspalette und Menüs
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Project Manager“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:project-manager:packagePlugin` → `code-plugins/out/project-manager/`.
