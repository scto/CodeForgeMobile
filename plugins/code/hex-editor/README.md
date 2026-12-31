# Hex-Editor

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.1.1 · API 9 · ab CodeForgeMobile 3.15.19

`com.codeforge.plugin.hex-editor.code`

Hex-Editor nach dem Vorbild von VS Code Hex Editor: Binärdateien als Hex und Text ansehen und bearbeiten (Ersetzen, Einfügen, Löschen, Rückgängig), Daten-Inspektor (Ganzzahlen, Gleitkomma, UTF-8/16, Little/Big Endian), Suche nach Text oder Byte-Mustern mit ??-Platzhaltern und Sprung zu Offset. Öffnen über das Kontextmenü des Dateibaums, das Editor-Menü oder die Befehlspalette.

Kategorien: `editors/binary`, `tools/files`  
Schlagwörter: hex, binary, bytes, inspector, editor

## Bedienung

* **Vollbild-Ansicht** – erscheint nach dem Aktivieren des Plugins.
* **Editor-Ansicht (Tab)** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Im Hex-Editor öffnen | Kontextmenü im Dateibaum | – |
| Aktive Datei im Hex-Editor öffnen | Editor-Kontextmenü, Befehlspalette | `ctrl+alt+h` |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Hex-Editor**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `bytesPerRow` | Bytes pro Zeile | Auswahl: `4` (4), `8` (8), `16` (16) | 8 |
| `uppercase` | Hex in Großbuchstaben | Ja/Nein | true |
| `littleEndian` | Little Endian im Daten-Inspektor | Ja/Nein | true |
| `maxFileMb` | Max. Dateigröße zum Bearbeiten (MB) | Zahl 1–256 | 32 |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `commands` – Befehle in Befehlspalette und Menüs
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `commands.execute` – Befehle der App und anderer Plugins ausführen

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Hex-Editor“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :plugins:code:hex-editor:packagePlugin` → `plugins/code/out/hex-editor/`.
