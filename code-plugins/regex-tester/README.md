# Regex-Tester

<!-- Generiert von scripts/generate_plugin_readmes.py – Änderungen in plugin.json oder README.extra.md -->

**Code-Plugin** · Version 1.0.0 · API 5 · ab CodeForgeMobile 3.15.9

`com.codeforge.plugin.regex-tester.code`

Nach dem Vorbild von Regex Previewer und regex101: testet einen regulären Ausdruck live an Beispieltext (vorbelegt mit der Auswahl im Editor). Zeigt alle Treffer hervorgehoben, jede Gruppe mit Nummer, Name und Position, eine Vorschau für Ersetzen mit $1/${name} und den fertigen Code für Kotlin, Java, Dart und JavaScript zum Kopieren oder Einfügen. Optionen: Groß-/Kleinschreibung ignorieren, mehrzeilig (^/$ je Zeile), Punkt passt auf Zeilenumbruch, Kommentare.

Kategorien: `tools/text`  
Schlagwörter: regex, regexp, regular-expression, test, replace, kotlin

## Bedienung

* **Vollbild-Ansicht „Regex-Tester“** – erscheint nach dem Aktivieren des Plugins.

| Befehl | Wo | Tastenkürzel |
|---|---|---|
| Regex-Tester öffnen | Befehlspalette | – |

## Berechtigungen

* `ui` – eigene Oberflächen (Seitenleiste, Fenster, Bildschirme, Statusleiste)
* `editor` – geöffnete Dateien lesen und ändern, Markierungen und Hinweise im Editor
* `commands` – Befehle in Befehlspalette und Menüs

## Installation

* **Store:** in der App unter **Plugins → Store** nach „Regex-Tester“ suchen oder im [Web-Store](https://scto.github.io/codeforge-store/).
* Läuft im App-Prozess: im Store als Download, danach in der Plugin-Verwaltung mit „+“ installieren (Sideload).
* **Selbst bauen:** `./gradlew :code-plugins:regex-tester:packagePlugin` → `code-plugins/out/regex-tester/`.
