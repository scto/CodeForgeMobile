# Lint-Berichte

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.1 · API 7 · ab CodeForgeMobile 3.14.0

`com.codeforge.plugin.lint-reports.code`

Nach dem Vorbild des SARIF Viewer: liest die Berichte von Android Lint (lint-results*.xml), Detekt und ktlint (Checkstyle-XML) sowie SARIF-Dateien aus build/reports aller Module. Funde erscheinen als Hinweis an der betroffenen Zeile (Fehler rot, Warnung gelb) und gesammelt in der Seitenleiste „Berichte“ – nach Werkzeug filterbar, nach Datei gruppiert, Antippen springt an die Stelle. Lädt nach jedem Build automatisch neu.

Kategorien: `tools/quality`, `editors/annotations`  
Schlagwörter: lint, detekt, ktlint, sarif, checkstyle, problems, code-quality

## Bedienung

* **Ansicht „Berichte“** als Kachel im Panel „Werkzeuge“ (lange drücken heftet an die Seitenleiste an) – nur bei `gradleProject`.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Berichte neu laden | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Lint-Berichte**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `inline` | Funde in der Zeile anzeigen | Ja/Nein | true |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `commands` – Befehle in Befehlspalette und Menüs
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Lint-Berichte“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:lint-reports:packagePlugin` → `code-plugins/out/lint-reports/`.
