# Lokale Historie

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.local-history.code`

Nach dem Vorbild von Local History (xyz.local-history, MIT): legt bei jedem Speichern automatisch einen Stand der Datei an – außerhalb des Projekts, ohne Git – und zeigt die Stände der aktiven Datei in der Seitenleiste „Historie“: Zeit, Größe, Änderungen bis jetzt, Diff mit Zeilennummern und Wiederherstellen (der jetzige Inhalt bleibt dabei als Stand erhalten). Anzahl, Alter, Dateigröße und ausgeschlossene Ordner einstellbar.

Kategorien: `tools/vcs`, `editors/history`  
Schlagwörter: history, local-history, backup, diff, restore, undo

## Bedienung

* **Seitenleiste „Historie“** – erscheint nach dem Aktivieren des Plugins.
* **Vollbild-Ansicht „Lokale Historie“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Lokale Historie: Stand jetzt sichern | Befehlspalette | – |
| Lokale Historie öffnen | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Lokale Historie**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `enabled` | Beim Speichern Stände anlegen | Ja/Nein | true |
| `maxEntries` | Stände je Datei (höchstens) | Zahl 5–500 | 50 |
| `maxAgeDays` | Stände aufbewahren (Tage) | Zahl 1–365 | 30 |
| `maxFileKb` | Größte gesicherte Datei (KB) | Zahl 16–8192 | 1024 |
| `exclude` | Ausgeschlossene Ordner | Text | build,.git,.gradle,node_modules,.idea,.kotlin,.cxx,target |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `commands` – Befehle in Befehlspalette und Menüs
* `file-events` – auf Öffnen, Speichern und Ändern von Dateien reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Lokale Historie“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:local-history:packagePlugin` → `code-plugins/out/local-history/`.
