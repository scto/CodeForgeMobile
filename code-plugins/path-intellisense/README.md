# Path Intellisense

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.path-intellisense.code`

Nach dem Vorbild von Path Intellisense (christian-kohler.path-intellisense, MIT): ergänzt Datei- und Ordnernamen beim Tippen in Strings – relativ zur Datei (./, ../), ab der Projektwurzel (/) oder ab beidem (src/main/assets/…). Ordner zuerst, mit Größe; Hover über einem vorhandenen Pfad zeigt Typ und Größe. Versteckte Dateien und abgeschnittene Endungen (z. B. js,ts für Imports) einstellbar.

Kategorien: `editors/completion`, `tools/navigation`  
Schlagwörter: path, completion, autocomplete, files, imports, intellisense

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → Path Intellisense**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `showHidden` | Versteckte Dateien (.name) vorschlagen | Ja/Nein | false |
| `stripExtensions` | Endungen weglassen (z. B. js,ts,tsx für Imports) | Text | – |

## Berechtigungen

* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `files.read` – Dateien des Projekts lesen

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Path Intellisense“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:path-intellisense:packagePlugin` → `code-plugins/out/path-intellisense/`.
