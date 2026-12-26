# String-Editor

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.1 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.string-editor.code`

Visueller Editor für strings.xml: alle String-Dateien des Projekts in der Seitenleiste (nach Modul und Sprache), Bearbeiten in Listenansicht oder als XML, Suchen, Sortieren, Verschieben, Kopieren als @string/R.string, nicht übersetzbar markieren und fehlende Übersetzungen ergänzen. Kommentare, Arrays und Plurals bleiben unverändert. Portiert aus StringEditor (raredeveloperofc, GPL-3.0) nach Kotlin/Compose.

Kategorien: `tools/android`, `languages/data/xml`  
Schlagwörter: strings, resources, translation, i18n, android, xml, editor

## Bedienung

* **Ansicht „Strings“** als Reiter im Panel „Dateien“ – nur bei `gradleProject`.
* **Vollbild-Ansicht „String-Editor“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Im String-Editor öffnen | Kontextmenü im Dateibaum, Editor-Kontextmenü, Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → String-Editor**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `sortOnSave` | Beim Speichern alphabetisch sortieren | Ja/Nein | false |
| `showDefault` | Bei Übersetzungen den Standardtext anzeigen | Ja/Nein | true |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `files.read` – Dateien des Projekts lesen
* `files.write` – Dateien des Projekts schreiben
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs
* `events` – allgemeine IDE-Ereignisse empfangen

## Installation

* **Store:** in der App unter **Plugins → Store** nach „String-Editor“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:string-editor:packagePlugin` → `code-plugins/out/string-editor/`.
