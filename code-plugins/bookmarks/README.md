# Lesezeichen

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 7 · ab CodeForgeMobile 3.14.0

`com.codeforge.plugin.bookmarks.code`

Nach dem Vorbild von Bookmarks (alefragnani.Bookmarks): Zeilen markieren und zwischen den Markierungen springen – auch über Dateien hinweg. Markierte Zeilen zeigen am Ende ein 🔖, die Seitenleiste „Lesezeichen“ listet alle nach Datei mit Zeilentext. Verschobene Zeilen werden über ihren Inhalt nachgeführt; gespeichert je Projekt außerhalb des Projektordners.

Kategorien: `tools/navigation`, `editors/annotations`  
Schlagwörter: bookmarks, navigation, marks, jump, lines

## Bedienung

* **Seitenleiste „Lesezeichen“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Lesezeichen setzen/entfernen | Befehlspalette | – |
| Nächstes Lesezeichen | Befehlspalette | – |
| Vorheriges Lesezeichen | Befehlspalette | – |
| Lesezeichen der Datei entfernen | Befehlspalette | – |
| Alle Lesezeichen entfernen | Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs
* `project-events` – auf Öffnen und Schließen von Projekten reagieren

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Lesezeichen“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:bookmarks:packagePlugin` → `code-plugins/out/bookmarks/`.
