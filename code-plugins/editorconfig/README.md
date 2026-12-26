# EditorConfig

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.editorconfig.code`

Nach dem Vorbild von EditorConfig for VS Code (EditorConfig.EditorConfig, MIT): liest die .editorconfig-Dateien des Projekts (Glob-Muster, root, unset). Beim Öffnen einer Datei stellt es Tabulatorbreite und echte Tabulatoren des Editors passend ein und danach wieder zurück; beim Speichern korrigiert es Zeilenenden (LF/CRLF), Leerraum am Zeilenende und die letzte Zeile. Statusleiste zeigt die wirksamen Regeln, Befehl legt eine Vorlage an.

Kategorien: `editors/formatting`, `tools/quality`  
Schlagwörter: editorconfig, indentation, whitespace, line-endings, formatting

## Bedienung


| Befehl | Wo | Tastenkürzel |
|---|---|---|
| EditorConfig auf aktuelle Datei anwenden | Befehlspalette | – |
| EditorConfig: wirksame Regeln anzeigen | Befehlspalette | – |
| EditorConfig: .editorconfig anlegen | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → EditorConfig**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `applyIndent` | Einrückung (indent_style, indent_size) in den Editor übernehmen | Ja/Nein | true |
| `fixOnSave` | Beim Speichern korrigieren (Zeilenenden, Leerraum, letzte Zeile) | Ja/Nein | true |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `settings.read` – App- und Editor-Einstellungen lesen
* `settings.write` – App- und Editor-Einstellungen ändern
* `commands` – Befehle in Befehlspalette und Menüs
* `file-events` – auf Öffnen, Speichern und Ändern von Dateien reagieren
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „EditorConfig“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:editorconfig:packagePlugin` → `code-plugins/out/editorconfig/`.
