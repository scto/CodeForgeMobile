# JSON → Code

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.6.1

`com.codeforge.plugin.json-to-code.code`

Nach dem Vorbild von „Paste JSON as Code“ (quicktype): macht aus JSON fertige Datenklassen – Kotlin mit kotlinx.serialization, Moshi, Gson oder ohne Bibliothek, Dart mit fromJson/toJson oder json_serializable, TypeScript-Interfaces. Verschachtelte Objekte werden eigene Klassen, Listen-Elemente zusammengeführt, fehlende oder null-Felder nullbar, Schlüssel wie first_name zu firstName mit @SerialName/@Json/@SerializedName/@JsonKey. Als Bildschirm mit Vorschau (Einfügen an der Cursorposition oder Kopieren) und als Aktion für markiertes JSON im Editor.

Kategorien: `tools/generators`, `languages/kotlin`  
Schlagwörter: json, kotlin, dart, typescript, data-class, serialization, moshi, gson, quicktype

## Bedienung

* **Vollbild-Ansicht „JSON → Code“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| JSON in Code umwandeln … | Befehlspalette | – |

## Einstellungen

Einstellbar unter **Einstellungen → Plugins → JSON → Code**, in `~/.codeforge/settings.json` (`plugins.<id>`) oder je Projekt in `.codeforge/workspace.json`.

| Schlüssel | Bedeutung | Typ | Standard |
|---|---|---|---|
| `target` | Standard für Kotlin-Dateien | Auswahl: `KOTLINX` (kotlinx.serialization), `MOSHI` (Moshi), `GSON` (Gson), `KOTLIN_PLAIN` (Ohne Bibliothek) | KOTLINX |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs

## Installation

* **Store:** in der App unter **Plugins → Store** nach „JSON → Code“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:json-to-code:packagePlugin` → `code-plugins/out/json-to-code/`.
